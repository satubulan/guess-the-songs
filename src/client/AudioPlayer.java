package client;

import javazoom.jl.player.advanced.AdvancedPlayer;

import java.io.*;
import java.net.URLConnection;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

/**
 * 1) prepare(): unduh mp3 dari server lewat URL + URLConnection (Stream I/O), simpan di cache.
 * 2) play(): putar HANYA potongan [offset, offset+durasi] memakai JLayer di thread sendiri.
 */
public class AudioPlayer {
    private static final double FRAME_MS = 26.0; // 1 frame mp3 ~ 26 ms
    private volatile AdvancedPlayer player;
    private volatile File cached;

    public File prepare(String urlStr) throws IOException {
        File dir = new File(System.getProperty("java.io.tmpdir"), "songguess_cache");
        dir.mkdirs();
        String id = java.net.URI.create(urlStr).getPath().replaceFirst("^.*/", "");
        String key = id.matches("(mp3|converted-v1)-[0-9a-f]{64}\\.mp3")
                ? id : Integer.toHexString(urlStr.hashCode()) + ".mp3";
        File f = new File(dir, key);
        if (!(f.isFile() && f.length() > 0)) {
            URLConnection con = java.net.URI.create(urlStr).toURL().openConnection();
            con.setConnectTimeout(3000);
            con.setReadTimeout(10000);
            File tmp = File.createTempFile("song_", ".part", dir);
            try (InputStream in = new BufferedInputStream(con.getInputStream());
                 OutputStream out = new BufferedOutputStream(new FileOutputStream(tmp))) {
                in.transferTo(out);
            }
            try {
                Files.move(tmp.toPath(), f.toPath(), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException e) {
                tmp.delete();
                if (!(f.isFile() && f.length() > 0)) throw e; // file cache sedang dipakai client lain: aman
            }
        }
        cached = f;
        return f;
    }

    public void play(int offsetSec, int durationSec) {
        stop();
        final File f = cached;
        if (f == null) return;
        Thread t = new Thread(() -> {
            int start = (int) (offsetSec * 1000 / FRAME_MS);
            int len = (int) (durationSec * 1000 / FRAME_MS);
            for (int attempt = 0; attempt < 2; attempt++) {
                long t0 = System.currentTimeMillis();
                try (InputStream in = new BufferedInputStream(new FileInputStream(f))) {
                    AdvancedPlayer p = new AdvancedPlayer(in);
                    player = p;
                    p.play(start, start + len);
                } catch (Exception e) {
                    System.err.println("Gagal memutar audio: " + e);
                    return;
                }
                // selesai normal atau di-stop -> berhenti
                if (System.currentTimeMillis() - t0 > 1500 || player == null) return;
                start = 0; // selesai terlalu cepat: offset melewati akhir lagu, ulang dari awal
            }
        }, "audio-player");
        t.setDaemon(true);
        t.start();
    }

    public void stop() {
        AdvancedPlayer p = player;
        player = null;
        if (p != null) p.close();
    }
}
