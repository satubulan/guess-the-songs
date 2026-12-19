package server;

import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Set;

/** Menyiapkan audio lokal dalam format yang bisa diputar semua client. */
final class LocalAudio {
    private static final Set<String> EXTENSIONS = Set.of("mp3", "mp4", "m4a", "aac", "wav", "ogg", "flac");
    private final Path cache;

    LocalAudio(File songDir) {
        cache = songDir.toPath().resolve(".songguess-cache");
    }

    static boolean supported(File file) {
        String name = file.getName();
        int dot = name.lastIndexOf('.');
        return dot > 0 && file.isFile() && EXTENSIONS.contains(name.substring(dot + 1).toLowerCase(Locale.ROOT));
    }

    private static String contentId(Path path) throws IOException {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (InputStream in = Files.newInputStream(path)) {
                byte[] buffer = new byte[65536];
                int count;
                while ((count = in.read(buffer)) != -1) digest.update(buffer, 0, count);
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    record Track(String id, File file, boolean originalMp3) {}

    Track prepare(File source, boolean convert) throws IOException {
        String id = contentId(source.toPath());
        if (!convert) return new Track("mp3-" + id + ".mp3", source, true);
        String name = "converted-v1-" + id + ".mp3";
        Path target = cache.resolve(name);
        if (!Files.isRegularFile(target) || Files.size(target) == 0) {
            Files.createDirectories(cache);
            Path partial = Files.createTempFile(cache, "audio-", ".mp3");
            try {
                convert(source, partial);
                if (Files.size(partial) == 0) throw new IOException("Hasil konversi kosong.");
                Files.move(partial, target, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(partial);
            }
        }
        return new Track(name, target.toFile(), false);
    }

    private static void convert(File source, Path output) throws IOException {
        boolean windows = System.getProperty("os.name").startsWith("Windows");
        if (windows) {
            // Windows dapat memeriksa ekstensi saat memilih decoder untuk file M4A.
            Path alias = null;
            try {
                File input = source;
                if (source.getName().toLowerCase(Locale.ROOT).endsWith(".mp3")
                        && SongLibrary.isMp4Container(source)) {
                    alias = Files.createTempFile(output.getParent(), "input-", ".m4a");
                    Files.copy(source.toPath(), alias, StandardCopyOption.REPLACE_EXISTING);
                    input = alias.toFile();
                }
                if (finished(WindowsAudio.start(input, output))) return;
            } finally {
                if (alias != null) Files.deleteIfExists(alias);
            }
        }

        // Di luar Windows, atau jika codec Windows tidak mendukung file itu,
        // versi lama tetap dapat memakai FFmpeg yang sudah ada di PATH.
        Process process;
        try {
            process = new ProcessBuilder("ffmpeg", "-nostdin", "-hide_banner", "-loglevel", "error",
                    "-y", "-protocol_whitelist", "file", "-format_whitelist", "mov,mp3,aac,wav,ogg,flac",
                    "-i", source.getAbsolutePath(), "-map", "0:a:0", "-map_metadata", "-1",
                    "-ac", "2", "-ar", "44100", "-c:a", "libmp3lame", "-b:a", "160k",
                    "-f", "mp3", output.toString()).inheritIO().start();
        } catch (IOException e) {
            throw new IOException(windows ? "Windows tidak dapat membaca format audio ini."
                    : "Tidak tersedia konverter audio untuk file ini.", e);
        }
        if (!finished(process)) throw new IOException("File audio tidak dapat dikonversi.");
    }

    private static boolean finished(Process process) throws InterruptedIOException {
        try {
            return process.waitFor() == 0;
        } catch (InterruptedException e) {
            process.destroyForcibly();
            Thread.currentThread().interrupt();
            throw new InterruptedIOException("Konversi dihentikan.");
        }
    }
}
