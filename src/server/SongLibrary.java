package server;

import common.Protocol;
import common.Song;

import java.io.*;
import javazoom.jl.decoder.Bitstream;
import javazoom.jl.decoder.BitstreamException;
import javazoom.jl.decoder.Header;
import java.util.*;

/** Memuat lagu dari nama file audio di folder server. */
public class SongLibrary {
    /** Soal: teks pilihan, indeks jawaban benar, dan jenis soal. */
    public static class Question {
        public final boolean askTitle;
        public final List<String> options;
        public final int correctIndex;

        Question(boolean askTitle, List<String> options, int correctIndex) {
            this.askTitle = askTitle;
            this.options = options;
            this.correctIndex = correctIndex;
        }
    }

    private static final String ALL_SONGS = "Semua Lagu";
    private final List<Song> songs = new ArrayList<>();
    private final Map<String, File> audioFiles = new HashMap<>();
    private final Random rnd = new Random();

    public SongLibrary(File dir) throws IOException {
        LocalAudio audio = new LocalAudio(dir);
        File[] files = dir.listFiles(LocalAudio::supported);
        if (files == null) throw new IOException("Folder lagu tidak dapat dibaca: " + dir);
        for (File file : files) {
            String name = file.getName();
            String stem = name.substring(0, name.lastIndexOf('.'));
            String[] parts = stem.split(" - ", 2);
            String artist = parts.length == 2 ? Protocol.clean(parts[0]) : "";
            String title = Protocol.clean(parts[parts.length - 1]);
            if (title.isEmpty()) continue;
            try {
                boolean mp3 = name.toLowerCase(Locale.ROOT).endsWith(".mp3");
                if (mp3 && isMp4Container(file)) mp3 = false;
                int duration = mp3 ? durationSeconds(file) : 0;
                LocalAudio.Track track = audio.prepare(file, !mp3 || duration < 0);
                if (!track.originalMp3()) duration = durationSeconds(track.file());
                if (duration < 0) throw new IOException("Tidak ditemukan frame MP3 yang dapat diputar.");
                audioFiles.put(track.id(), track.file());
                songs.add(new Song(track.id(), title, artist, ALL_SONGS, duration));
            } catch (InterruptedIOException e) {
                throw e;
            } catch (IOException e) {
                System.out.println("Lagu dilewati (" + name + "): " + e.getMessage());
            }
        }
    }

    // M4A yang hanya diubah ekstensinya menjadi MP3 tetap perlu dikonversi.
    static boolean isMp4Container(File file) throws IOException {
        try (InputStream in = new FileInputStream(file)) {
            byte[] header = in.readNBytes(8);
            return header.length == 8 && header[4] == 'f' && header[5] == 't'
                    && header[6] == 'y' && header[7] == 'p';
        }
    }

    private static int durationSeconds(File file) {
        try {
            return Mp3Duration.seconds(file);
        } catch (NoClassDefFoundError e) {
            // Dengan -cp out saja, server tetap bisa memutar cuplikan dari awal.
            return 0;
        }
    }

    private static class Mp3Duration {
        static int seconds(File file) {
            try (InputStream input = new BufferedInputStream(new FileInputStream(file))) {
                Bitstream stream = new Bitstream(input);
                double milliseconds = 0;
                Header frame;
                while ((frame = stream.readFrame()) != null) {
                    milliseconds += frame.ms_per_frame();
                    stream.closeFrame();
                }
                return milliseconds == 0 ? -1 : (int) (milliseconds / 1000);
            } catch (IOException | BitstreamException e) {
                return -1;
            }
        }
    }

    File audioFile(String id) { return audioFiles.get(id); }

    public int size() { return songs.size(); }

    /** Kategori yang punya minimal 4 lagu (syarat bikin 4 pilihan). */
    public List<String> categories() {
        Map<String, Integer> count = new TreeMap<>();
        for (Song s : songs) count.merge(s.category, 1, Integer::sum);
        List<String> result = new ArrayList<>();
        if (songs.size() >= 4) result.add(ALL_SONGS);
        for (Map.Entry<String, Integer> e : count.entrySet())
            if (e.getValue() >= 4 && !ALL_SONGS.equalsIgnoreCase(e.getKey())) result.add(e.getKey());
        return result;
    }

    public List<Song> songsIn(String category) {
        if (ALL_SONGS.equalsIgnoreCase(category)) return new ArrayList<>(songs);
        List<Song> r = new ArrayList<>();
        for (Song s : songs)
            if (s.category.equalsIgnoreCase(category)) r.add(s);
        return r;
    }

    /** Buat 1 benar + sampai 3 pilihan salah (diambil dari kategori yang sama, lalu dari semua lagu). */
    public Question buildQuestion(Song correct, List<Song> pool, boolean askTitle) {
        if (!askTitle && (correct.artist.isEmpty() || songs.stream().map(s -> s.artist)
                .filter(a -> !a.isEmpty()).distinct().limit(4).count() < 4)) {
            askTitle = true;
        }
        String right = askTitle ? correct.title : correct.artist;
        Set<String> wrong = new LinkedHashSet<>();
        addCandidates(wrong, pool, right, askTitle);
        if (wrong.size() < 3) addCandidates(wrong, songs, right, askTitle);

        List<String> wrongList = new ArrayList<>(wrong);
        Collections.shuffle(wrongList, rnd);
        List<String> options = new ArrayList<>(wrongList.subList(0, Math.min(3, wrongList.size())));
        options.add(right);
        Collections.shuffle(options, rnd);
        return new Question(askTitle, options, options.indexOf(right));
    }

    private void addCandidates(Set<String> out, List<Song> from, String right, boolean askTitle) {
        for (Song s : from) {
            String v = askTitle ? s.title : s.artist;
            if (!v.isEmpty() && !v.equalsIgnoreCase(right)) out.add(v);
        }
    }
}
