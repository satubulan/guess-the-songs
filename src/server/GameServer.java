package server;

import common.Protocol;

import java.io.File;
import java.io.IOException;
import java.net.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Titik masuk server: TCP (perintah game), UDP (tick timer), HTTP (file lagu).
 * Jalankan: java -cp out server.GameServer [folderSongs]
 */
public class GameServer {
    private final SongLibrary library;
    private final Map<String, Room> rooms = new ConcurrentHashMap<>();
    private final DatagramSocket udpSocket;
    private final ExecutorService pool = Executors.newCachedThreadPool();
    private final Random rnd = new Random();

    public GameServer(SongLibrary library) throws IOException {
        this.library = library;
        this.udpSocket = new DatagramSocket(); // port bebas; cukup untuk MENGIRIM
    }

    public SongLibrary getLibrary() { return library; }
    public Room getRoom(String code) { return code == null ? null : rooms.get(code.toUpperCase()); }
    public void removeRoom(String code) { rooms.remove(code); System.out.println("[ROOM] " + code + " ditutup"); }

    /** Buat kode 4 huruf unik. synchronized supaya dua CREATE bersamaan tidak bentrok. */
    public synchronized Room createRoom(String category, int rounds) {
        String code;
        do {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 4; i++) sb.append((char) ('A' + rnd.nextInt(26)));
            code = sb.toString();
        } while (rooms.containsKey(code));
        Room r = new Room(code, category, rounds, library, this);
        rooms.put(code, r);
        System.out.println("[ROOM] " + code + " dibuat (" + category + ", " + rounds + " ronde)");
        return r;
    }

    public void sendUdp(byte[] data, InetAddress addr, int port) {
        if (port <= 0) return;
        try {
            udpSocket.send(new DatagramPacket(data, data.length, addr, port));
        } catch (IOException ignored) { /* UDP: kalau gagal ya sudah */ }
    }

    public void run() throws IOException {
        try (ServerSocket ss = new ServerSocket(Protocol.TCP_PORT)) {
            System.out.println("Server siap. TCP port " + Protocol.TCP_PORT + ", HTTP port " + Protocol.HTTP_PORT);
            System.out.println("Alamat IP server (isi di client):");
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback()) continue;
                for (InetAddress a : Collections.list(ni.getInetAddresses()))
                    if (a instanceof Inet4Address) System.out.println("  " + a.getHostAddress() + "  (" + ni.getDisplayName() + ")");
            }
            while (true) {
                Socket s = ss.accept();
                pool.execute(new ClientHandler(s, this)); // satu thread per client
            }
        }
    }

    public static void main(String[] args) throws IOException {
        File dir = new File(args.length > 0 ? args[0] : "songs");
        SongLibrary lib = new SongLibrary(dir);
        System.out.println("Lagu dimuat: " + lib.size() + ", kategori: " + lib.categories());
        if (lib.categories().isEmpty()) {
            System.out.println("Belum ada kategori dengan >= 4 lagu. Tambahkan minimal 4 lagu yang bisa diputar ke folder songs.");
            return;
        }
        new SongHttpServer(lib, Protocol.HTTP_PORT).start();
        new GameServer(lib).run();
    }
}
