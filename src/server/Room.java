package server;

import common.Protocol;
import common.Song;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Satu room permainan. Semua data bersama (pemain, skor, status ronde)
 * dilindungi SATU lock agar skor dan status jawaban diperbarui bersama.
 * Satu thread (gameLoop) menjalankan alur ronde; thread ClientHandler
 * memanggil answer()/markReady() dari luar -> butuh sinkronisasi.
 */
public class Room {
    private enum State { LOBBY, PREPARING, PLAYING, BETWEEN }

    private final String code;
    private final String category;
    private final int totalRounds;
    private final SongLibrary library;
    private final GameServer server;
    private final Random rnd = new Random();

    private final List<ClientHandler> players = new ArrayList<>();
    private ClientHandler host;

    private final ReentrantLock lock = new ReentrantLock();
    private final Condition readyCond = lock.newCondition(); // menunggu semua READY
    private final Condition roundCond = lock.newCondition(); // menunggu ronde selesai

    // ---- status (dijaga lock) ----
    private State state = State.LOBBY;
    private int currentRound;
    private int correctIndex;
    private long roundStartNs;
    private boolean roundOver;
    private ClientHandler winner;
    private volatile boolean closed;

    public Room(String code, String category, int totalRounds, SongLibrary library, GameServer server) {
        this.code = code;
        this.category = category;
        this.totalRounds = totalRounds;
        this.library = library;
        this.server = server;
    }

    public String getCode() { return code; }

    // =================== kelola pemain ===================

    public boolean hasName(String name) {
        lock.lock();
        try {
            for (ClientHandler p : players) if (p.name.equalsIgnoreCase(name)) return true;
            return false;
        } finally { lock.unlock(); }
    }

    /** @return false kalau game sudah berjalan. */
    public boolean addPlayer(ClientHandler h) {
        lock.lock();
        try {
            if (state != State.LOBBY) return false;
            players.add(h);
            if (host == null) host = h;
            broadcastPlayers();
            return true;
        } finally { lock.unlock(); }
    }

    public void removePlayer(ClientHandler h) {
        lock.lock();
        try {
            if (!players.remove(h)) return;
            if (players.isEmpty()) {
                closed = true;
                roundCond.signalAll();
                readyCond.signalAll();
                server.removeRoom(code);
                return;
            }
            if (host == h) host = players.get(0);
            broadcastPlayers();
            // pemain keluar bisa membuat "semua sudah menjawab / siap" jadi terpenuhi
            if (state == State.PLAYING && allAnswered()) { roundOver = true; roundCond.signalAll(); }
            if (state == State.PREPARING) readyCond.signalAll();
        } finally { lock.unlock(); }
    }

    // =================== perintah dari client ===================

    public void startGame(ClientHandler h) {
        lock.lock();
        try {
            if (h != host) { h.send("ERROR|Hanya host yang bisa memulai"); return; }
            if (state != State.LOBBY) return;
            for (ClientHandler p : players) p.score = 0;
            state = State.PREPARING;
            Thread t = new Thread(this::gameLoop, "room-" + code);
            t.setDaemon(true);
            t.start();
        } finally { lock.unlock(); }
    }

    public void markReady(ClientHandler h) {
        lock.lock();
        try {
            if (state == State.PREPARING) {
                h.ready = true;
                readyCond.signalAll();
            }
        } finally { lock.unlock(); }
    }

    /** Dipanggil thread ClientHandler. Setiap pemain boleh menjawab sekali selama ronde berlangsung. */
    public void answer(ClientHandler p, int round, int idx) {
        lock.lock();
        try {
            if (state != State.PLAYING || round != currentRound || roundOver || p.answered) return;
            long totalMs = Protocol.ROUND_SECONDS * 1000L;
            long elapsedMs = (System.nanoTime() - roundStartNs) / 1_000_000L;
            if (elapsedMs >= totalMs) return;
            p.answered = true;
            if (idx == correctIndex) {
                int bonus = (int) Math.max(0, Protocol.MAX_BONUS * (totalMs - elapsedMs) / totalMs);
                int points = Protocol.BASE_POINTS + bonus;
                p.score += points;
                if (winner == null) winner = p;
                p.send(Protocol.join("RESULT", "benar", points));
            } else {
                p.send("RESULT|salah|0"); // terkunci untuk ronde ini
            }
            if (allAnswered()) {
                roundOver = true;
                roundCond.signalAll();
            }
        } finally { lock.unlock(); }
    }

    // =================== alur permainan (thread room) ===================

    private void gameLoop() {
        try {
            List<Song> pool = library.songsIn(category);
            List<Song> deck = new ArrayList<>();
            for (int r = 1; r <= totalRounds && !closed; r++) {
                if (deck.isEmpty()) { deck.addAll(pool); Collections.shuffle(deck, rnd); }
                Song song = deck.remove(deck.size() - 1);
                SongLibrary.Question q = library.buildQuestion(song, pool, rnd.nextBoolean());
                int maxOffset = Math.max(0, song.durationSec - Protocol.CLIP_SECONDS);
                int offset = maxOffset == 0 ? 0 : rnd.nextInt(maxOffset + 1);

                prepareRound(r, song, q, offset);
                waitAllReady();
                runTimer();
                endRound(song, q);
                Thread.sleep(Protocol.BETWEEN_ROUNDS_MS);
            }
            finishGame();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void prepareRound(int round, Song song, SongLibrary.Question q, int offset) {
        lock.lock();
        try {
            state = State.PREPARING;
            currentRound = round;
            correctIndex = q.correctIndex;
            roundOver = false;
            winner = null;
            String file = URLEncoder.encode(song.file, StandardCharsets.UTF_8).replace("+", "%20");
            String type = q.askTitle ? "TITLE" : "ARTIST";
            for (ClientHandler p : players) {
                p.answered = false;
                p.ready = false;
                // pakai IP server yang dilihat client itu sendiri (aman di WiFi)
                String url = "http://" + p.localIp() + ":" + Protocol.HTTP_PORT + "/songs/" + file;
                p.send(Protocol.join("PREPARE", round, totalRounds, type, url, offset,
                        Protocol.CLIP_SECONDS, String.join(Protocol.SEP, q.options)));
            }
        } finally { lock.unlock(); }
    }

    private void waitAllReady() throws InterruptedException {
        lock.lock();
        try {
            long nanos = Protocol.READY_TIMEOUT_MS * 1_000_000L;
            while (!allReady() && nanos > 0 && !closed) nanos = readyCond.awaitNanos(nanos);
            state = State.PLAYING;
            roundStartNs = System.nanoTime();
            broadcast("GO");
        } finally { lock.unlock(); }
    }

    /** Hitung mundur 1 detik sekali; kirim TICK lewat UDP. Berhenti kalau ronde selesai. */
    private void runTimer() throws InterruptedException {
        lock.lock();
        try {
            long end = roundStartNs + Protocol.ROUND_SECONDS * 1_000_000_000L;
            int lastSent = -1;
            while (!roundOver && !closed) {
                long remaining = end - System.nanoTime();
                if (remaining <= 0) break;
                int sec = (int) Math.ceil(remaining / 1e9);
                if (sec != lastSent) { sendTick(sec); lastSent = sec; }
                roundCond.awaitNanos(Math.min(remaining, 200_000_000L));
            }
            roundOver = true;
        } finally { lock.unlock(); }
    }

    private void endRound(Song song, SongLibrary.Question q) {
        lock.lock();
        try {
            state = State.BETWEEN;
            sendTickStatus(0, "BETWEEN");
            String w = winner == null ? "-" : winner.name;
            String info = song.artist.isEmpty() ? song.title : song.title + " - " + song.artist;
            broadcast(Protocol.join("ROUND_END", q.correctIndex, w,
                    info, scoreString(false)));
        } finally { lock.unlock(); }
    }

    private void finishGame() {
        lock.lock();
        try {
            state = State.LOBBY;
            broadcast(Protocol.join("GAME_END", scoreString(true)));
        } finally { lock.unlock(); }
    }

    // =================== helper (panggil hanya saat memegang lock) ===================

    private boolean allAnswered() {
        for (ClientHandler p : players) if (!p.answered) return false;
        return true;
    }

    private boolean allReady() {
        for (ClientHandler p : players) if (!p.ready) return false;
        return true;
    }

    private void broadcast(String msg) {
        for (ClientHandler p : players) p.send(msg);
    }

    private void broadcastPlayers() {
        StringBuilder sb = new StringBuilder();
        for (ClientHandler p : players) {
            if (sb.length() > 0) sb.append(',');
            sb.append(p.name);
        }
        broadcast(Protocol.join("PLAYERS", host == null ? "" : host.name, sb));
    }

    /** "nama:skor,nama:skor" (opsional diurutkan dari skor tertinggi) */
    private String scoreString(boolean sorted) {
        List<ClientHandler> list = new ArrayList<>(players);
        if (sorted) list.sort((a, b) -> Integer.compare(b.score, a.score));
        StringBuilder sb = new StringBuilder();
        for (ClientHandler p : list) {
            if (sb.length() > 0) sb.append(',');
            sb.append(p.name).append(':').append(p.score);
        }
        return sb.toString();
    }

    private void sendTick(int sec) { sendTickStatus(sec, "PLAYING"); }

    private void sendTickStatus(int sec, String status) {
        byte[] data = Protocol.join("TICK", code, currentRound, sec, status).getBytes(StandardCharsets.UTF_8);
        for (ClientHandler p : players) server.sendUdp(data, p.remoteAddress(), p.udpPort);
    }
}
