package common;

/** Konstanta dan helper protokol yang dipakai server DAN client. */
public final class Protocol {
    private Protocol() {}

    public static final String SEP = "|";
    public static final int TCP_PORT = 5000;
    public static final int HTTP_PORT = 8080;

    public static final int ROUND_SECONDS = 15;       // durasi tiap ronde
    public static final int CLIP_SECONDS = 15;        // panjang potongan lagu
    public static final int READY_TIMEOUT_MS = 5000;  // tunggu semua client selesai download
    public static final int BETWEEN_ROUNDS_MS = 4000; // jeda antar ronde
    public static final int BASE_POINTS = 100;
    public static final int MAX_BONUS = 100;

    /** Gabungkan bagian pesan menjadi satu baris: a|b|c */
    public static String join(Object... parts) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) sb.append(SEP);
            sb.append(parts[i]);
        }
        return sb.toString();
    }

    /** Pecah satu baris pesan. limit -1 supaya field kosong tetap ada. */
    public static String[] split(String line) {
        return line.split("\\|", -1);
    }

    /** Buang karakter yang merusak format pesan (| , : dan newline). */
    public static String clean(String s) {
        if (s == null) return "";
        return s.replaceAll("[|,:\\r\\n]", " ").trim();
    }
}
