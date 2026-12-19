package server;

import common.Protocol;

import java.io.*;
import java.net.InetAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/** Satu thread per client: membaca perintah TCP dan meneruskannya ke Room. */
public class ClientHandler implements Runnable {
    private final Socket socket;
    private final GameServer server;
    private PrintWriter out;

    String name = "?";
    int udpPort;
    private Room room;

    // Status permainan - hanya diakses saat memegang lock Room
    int score;
    boolean answered;
    boolean ready;

    public ClientHandler(Socket socket, GameServer server) {
        this.socket = socket;
        this.server = server;
    }

    public String localIp() { return socket.getLocalAddress().getHostAddress(); }
    public InetAddress remoteAddress() { return socket.getInetAddress(); }

    /** synchronized: beberapa thread (room, handler lain) bisa mengirim ke client yang sama. */
    public synchronized void send(String msg) {
        if (out != null) out.println(msg);
    }

    @Override
    public void run() {
        try (BufferedReader in = new BufferedReader(
                new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))) {
            out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
            System.out.println("[TCP] Client terhubung: " + socket.getRemoteSocketAddress());
            String line;
            while ((line = in.readLine()) != null) handle(line);
        } catch (IOException ignored) {
        } finally {
            leaveRoom();
            try { socket.close(); } catch (IOException ignored) {}
            System.out.println("[TCP] Client terputus: " + name);
        }
    }

    private void handle(String line) {
        String[] p = Protocol.split(line);
        try {
            switch (p[0]) {
                case "CATEGORIES":
                    send("CATEGORIES|" + String.join(",", server.getLibrary().categories()));
                    break;
                case "CREATE": { // CREATE|nama|kategori|jumlahRonde|portUDP
                    if (room != null) { send("ERROR|Kamu sudah ada di room"); return; }
                    String category = p[2];
                    int rounds = Integer.parseInt(p[3]);
                    if (rounds < 1 || rounds > 50) { send("ERROR|Jumlah ronde 1-50"); return; }
                    if (server.getLibrary().songsIn(category).size() < 4) {
                        send("ERROR|Kategori minimal punya 4 lagu"); return;
                    }
                    name = Protocol.clean(p[1]);
                    udpPort = Integer.parseInt(p[4]);
                    room = server.createRoom(category, rounds);
                    send("ROOM|" + room.getCode());
                    room.addPlayer(this);
                    break;
                }
                case "JOIN": { // JOIN|kode|nama|portUDP
                    if (room != null) { send("ERROR|Kamu sudah ada di room"); return; }
                    Room r = server.getRoom(p[1]);
                    if (r == null) { send("ERROR|Room tidak ditemukan"); return; }
                    name = Protocol.clean(p[2]);
                    if (name.isEmpty() || r.hasName(name)) { send("ERROR|Nama kosong atau sudah dipakai"); return; }
                    udpPort = Integer.parseInt(p[3]);
                    if (!r.addPlayer(this)) { send("ERROR|Game sudah berjalan"); return; }
                    room = r;
                    send("ROOM|" + r.getCode());
                    break;
                }
                case "START":
                case "PLAY_AGAIN":
                    if (room != null) room.startGame(this);
                    break;
                case "READY":
                    if (room != null) room.markReady(this);
                    break;
                case "ANSWER": // ANSWER|noRonde|indeks
                    if (room != null) room.answer(this, Integer.parseInt(p[1]), Integer.parseInt(p[2]));
                    break;
                case "LEAVE":
                    leaveRoom();
                    break;
                default:
                    send("ERROR|Perintah tidak dikenal");
            }
        } catch (RuntimeException e) { // format pesan salah / angka tidak valid
            send("ERROR|Pesan tidak valid");
        }
    }

    private void leaveRoom() {
        Room r = room;
        room = null;
        if (r != null) r.removePlayer(this);
    }
}
