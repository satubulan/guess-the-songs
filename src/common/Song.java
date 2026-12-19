package common;

/** Lagu lokal beserta informasi untuk satu ronde permainan. */
public final class Song {
    public final String file;
    public final String title;
    public final String artist;
    public final String category;
    public final int durationSec;

    public Song(String file, String title, String artist, String category, int durationSec) {
        this.file = file;
        this.title = title;
        this.artist = artist;
        this.category = category;
        this.durationSec = durationSec;
    }
}
