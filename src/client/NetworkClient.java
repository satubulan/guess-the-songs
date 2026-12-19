package client;

import common.Protocol;

import javax.swing.SwingUtilities;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;

/**
 * Koneksi ke server: TCP (perintah & hasil) + UDP (tick timer).
 * Thread pembaca TCP dan UDP berjalan di background; hasilnya dikirim ke
 * listener lewat SwingUtilities.invokeLater supaya aman dipakai untuk mengubah GUI.
 */
public class NetworkClient {
    public interface Listener {
        void onMessage(String[] parts);
        void onTick(int round, int sec, String status);
        void onDisconnected();
    }

    private Socket socket;
    private PrintWriter out;
    private DatagramSocket udp;
    private volatile boolean running;

    public void connect(String host, int port, Listener l) throws IOException {
        close();
        Socket s = new Socket();
        s.connect(new InetSocketAddress(host, port), 3000);
        socket = s;
        out = new PrintWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8), true);
        udp = new DatagramSocket(0); // port bebas -> banyak client di 1 laptop tidak bentrok
        running = true;

        final BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
        final DatagramSocket u = udp;

        Thread tcp = new Thread(() -> {
            try {
                String line;
                while ((line = in.readLine()) != null) {
                    final String[] parts = Protocol.split(line);
                    SwingUtilities.invokeLater(() -> l.onMessage(parts));
                }
            } catch (IOException ignored) {
            } finally {
                if (running) { running = false; SwingUtilities.invokeLater(l::onDisconnected); }
            }
        }, "tcp-reader");
        tcp.setDaemon(true);
        tcp.start();

        Thread udpT = new Thread(() -> {
            byte[] buf = new byte[512];
            while (running) {
                try {
                    DatagramPacket pkt = new DatagramPacket(buf, buf.length);
                    u.receive(pkt);
                    String[] p = Protocol.split(new String(pkt.getData(), 0, pkt.getLength(), StandardCharsets.UTF_8));
                    // TICK|kode|ronde|sisaDetik|status
                    if (p.length >= 5 && p[0].equals("TICK")) {
                        final int round = Integer.parseInt(p[2]);
                        final int sec = Integer.parseInt(p[3]);
                        final String status = p[4];
                        SwingUtilities.invokeLater(() -> l.onTick(round, sec, status));
                    }
                } catch (IOException e) {
                    break; // socket ditutup
                } catch (RuntimeException ignored) { }
            }
        }, "udp-reader");
        udpT.setDaemon(true);
        udpT.start();
    }

    public int udpPort() { return udp.getLocalPort(); }

    public synchronized void send(String msg) {
        if (out != null) out.println(msg);
    }

    public void close() {
        running = false;
        try { if (socket != null) socket.close(); } catch (IOException ignored) {}
        if (udp != null) udp.close();
        socket = null; udp = null; out = null;
    }
}
