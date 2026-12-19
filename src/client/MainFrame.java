package client;

import common.Protocol;

import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.util.Arrays;

/** Jendela utama + pengatur alur pesan dari server. Jalankan: java -cp "out;lib\jlayer.jar" client.MainFrame */
public class MainFrame extends JFrame implements NetworkClient.Listener {
    private final CardLayout cards = new CardLayout();
    private final JPanel root = new JPanel(cards);
    private final NetworkClient net = new NetworkClient();
    private final AudioPlayer audio = new AudioPlayer();
    private final LobbyPanel lobby = new LobbyPanel(this);
    private final GamePanel game = new GamePanel(this);
    private final ResultPanel result = new ResultPanel(this);

    private String myName = "";
    private String hostName = "";
    private int currentRound;
    private int pendingOffset, pendingDuration;

    public MainFrame() {
        super("SongGuess");
        root.add(lobby, "lobby");
        root.add(game, "game");
        root.add(result, "result");
        add(root);
        setSize(960, 660);
        setMinimumSize(new Dimension(900, 640));
        setLocationRelativeTo(null);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { audio.stop(); net.close(); }
        });
    }

    boolean isHost() { return !myName.isEmpty() && myName.equalsIgnoreCase(hostName); }

    void error(String msg) { JOptionPane.showMessageDialog(this, msg, "SongGuess", JOptionPane.WARNING_MESSAGE); }

    // ================= aksi dari GUI =================

    void connect(String ip, String name) {
        myName = Protocol.clean(name);
        if (myName.isEmpty()) { error("Isi nama dulu."); return; }
        lobby.setBusy(true);
        new Thread(() -> {
            try {
                net.connect(ip.trim(), Protocol.TCP_PORT, this);
                net.send("CATEGORIES");
                SwingUtilities.invokeLater(lobby::showMenu);
            } catch (IOException e) {
                SwingUtilities.invokeLater(() -> {
                    lobby.setBusy(false);
                    error("Gagal terhubung ke " + ip + "\n" + e.getMessage());
                });
            }
        }, "connect").start();
    }

    void createRoom(String category, int rounds) {
        if (category == null) { error("Belum ada kategori."); return; }
        net.send(Protocol.join("CREATE", myName, category, rounds, net.udpPort()));
    }

    void joinRoom(String code) {
        if (code.trim().length() != 4) { error("Kode room terdiri dari 4 huruf."); return; }
        net.send(Protocol.join("JOIN", code.trim().toUpperCase(), myName, net.udpPort()));
    }

    void startGame() { net.send("START"); }

    void sendAnswer(int index) { net.send(Protocol.join("ANSWER", currentRound, index)); }

    void leaveRoom() {
        net.send("LEAVE");
        audio.stop();
        hostName = "";
        lobby.showMenu();
        cards.show(root, "lobby");
    }

    // ================= pesan dari server (sudah di thread Swing) =================

    @Override
    public void onMessage(String[] p) {
        try {
            switch (p[0]) {
                case "CATEGORIES":
                    lobby.setCategories(p.length > 1 && !p[1].isEmpty() ? p[1].split(",") : new String[0]);
                    break;
                case "ROOM":
                    lobby.showRoom(p[1]);
                    cards.show(root, "lobby");
                    break;
                case "PLAYERS": // PLAYERS|host|nama1,nama2
                    hostName = p[1];
                    lobby.setPlayers(p[2].split(","), hostName, isHost());
                    result.setHost(isHost());
                    break;
                case "PREPARE":
                    onPrepare(p);
                    break;
                case "GO":
                    game.go();
                    audio.play(pendingOffset, pendingDuration);
                    break;
                case "RESULT": // RESULT|benar/salah|poin
                    game.showResult("benar".equals(p[1]), Integer.parseInt(p[2]));
                    break;
                case "ROUND_END": // ROUND_END|idx|pemenang|judul - penyanyi|skor
                    audio.stop();
                    game.roundEnd(Integer.parseInt(p[1]), p[2], p[3], p[4]);
                    break;
                case "GAME_END":
                    audio.stop();
                    result.show(p[1], isHost());
                    cards.show(root, "result");
                    break;
                case "ERROR":
                    lobby.setBusy(false);
                    error(p[1]);
                    break;
                default:
            }
        } catch (RuntimeException e) {
            System.err.println("Pesan tidak dikenali: " + Arrays.toString(p));
        }
    }

    // PREPARE|ronde|total|TITLE/ARTIST|url|offset|durasi|opsi1|opsi2|...
    private void onPrepare(String[] p) {
        currentRound = Integer.parseInt(p[1]);
        int total = Integer.parseInt(p[2]);
        boolean askTitle = "TITLE".equals(p[3]);
        final String url = p[4];
        pendingOffset = Integer.parseInt(p[5]);
        pendingDuration = Integer.parseInt(p[6]);
        String[] options = Arrays.copyOfRange(p, 7, p.length);

        game.prepare(currentRound, total, askTitle, options);
        cards.show(root, "game");

        // unduh lagu di thread lain supaya GUI tidak macet, lalu lapor READY
        new Thread(() -> {
            try {
                audio.prepare(url);
            } catch (Exception e) {
                SwingUtilities.invokeLater(() -> game.setStatus("Gagal memuat lagu (kamu tetap bisa menjawab)"));
            }
            net.send("READY");
        }, "download").start();
    }

    @Override
    public void onTick(int round, int sec, String status) {
        if ("PLAYING".equals(status) && round == currentRound) game.setTimer(sec);
    }

    @Override
    public void onDisconnected() {
        audio.stop();
        lobby.showConnect();
        cards.show(root, "lobby");
        error("Koneksi ke server terputus.");
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try { UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName()); } catch (Exception ignored) {}
            Color dark = new Color(0x2A1B4A);
            UIManager.put("OptionPane.background", dark);
            UIManager.put("Panel.background", dark);
            UIManager.put("OptionPane.messageForeground", new Color(0xFFF4DC));
            new MainFrame().setVisible(true);
        });
    }
}
