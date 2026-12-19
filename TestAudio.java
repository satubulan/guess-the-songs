import javazoom.jl.player.advanced.AdvancedPlayer;
import java.io.*;

public class TestAudio {
    public static void main(String[] a) throws Exception {
        File f = new File(a[0]);
        int start = a.length > 1 ? Integer.parseInt(a[1]) : 0;
        System.out.println("Ukuran file: " + f.length() + " byte");
        try (InputStream in = new BufferedInputStream(new FileInputStream(f))) {
            AdvancedPlayer p = new AdvancedPlayer(in);
            System.out.println("Memutar dari detik " + start + " selama 5 detik...");
            long t0 = System.currentTimeMillis();
            p.play((int) (start * 1000 / 26.0), (int) ((start + 5) * 1000 / 26.0));
            System.out.println("Selesai setelah " + (System.currentTimeMillis() - t0) + " ms");
        }
    }
}