package com.akilluminati47.upod;

import android.os.Handler;
import android.os.Looper;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Pattern;

/** Searches the library by title, artist and album. Capitals and accents don't matter. */
final class Finder {
    /** One song found, with the text for its row. */
    static final class Hit {
        final Song song;
        final String label;

        Hit(Song song, String label) {
            this.song = song;
            this.label = label;
        }
    }

    interface Ready {
        void onFound(List<Hit> hits);
    }

    private static final class Entry {
        Song song;
        String title;
        String artist;
        String album;
        String artistName;
        String albumName;
    }

    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final Pattern ACCENTS = Pattern.compile("\\p{M}+");

    private static volatile int run;
    // Only touched by the worker.
    private static List<Entry> index = Collections.emptyList();
    private static List<Song> indexed;
    private static int indexedTags;

    private Finder() {
    }

    /** Looks for songs that contain every typed word. The answer comes on the main thread, unless a newer search has begun. */
    static void find(String typed, final List<Song> library, final Ready ready) {
        final int mine = ++run;
        final String[] words = plain(typed).trim().split("\\s+");
        WORKER.execute(new Runnable() {
            @Override
            public void run() {
                if (mine != run) {
                    return;
                }
                final List<Hit> hits = words[0].isEmpty() ? Collections.<Hit>emptyList() : look(words, library);
                MAIN.post(new Runnable() {
                    @Override
                    public void run() {
                        if (mine == run) {
                            ready.onFound(hits);
                        }
                    }
                });
            }
        });
    }

    static String plain(String text) {
        String lower = text.toLowerCase(Locale.ROOT);
        for (int i = 0; i < lower.length(); i++) {
            if (lower.charAt(i) > 127) {
                // Split letters from their accents, then drop the accents.
                return ACCENTS.matcher(Normalizer.normalize(lower, Normalizer.Form.NFKD)).replaceAll("");
            }
        }
        return lower;
    }

    private static void prepare(List<Song> library) {
        int tags = Meta.map.size();
        if (library == indexed && tags == indexedTags) {
            return;
        }
        List<Entry> entries = new ArrayList<>(library.size());
        for (Song song : library) {
            Entry entry = new Entry();
            entry.song = song;
            entry.title = plain(song.getTitle());
            entry.artistName = Meta.tag(1, song);
            entry.albumName = Meta.tag(2, song);
            entry.artist = plain(entry.artistName);
            entry.album = plain(entry.albumName);
            entries.add(entry);
        }
        index = entries;
        indexed = library;
        indexedTags = tags;
    }

    private static boolean all(String[] words, String text) {
        for (String word : words) {
            if (!text.contains(word)) {
                return false;
            }
        }
        return true;
    }

    /** Titles that start with the search come first, then other titles, then songs found by artist or album. */
    private static List<Hit> look(String[] words, List<Song> library) {
        prepare(library);
        List<Hit> starts = new ArrayList<>();
        List<Hit> titles = new ArrayList<>();
        List<Hit> others = new ArrayList<>();
        for (Entry entry : index) {
            if (all(words, entry.title)) {
                (entry.title.startsWith(words[0]) ? starts : titles).add(new Hit(entry.song, entry.song.getTitle()));
            } else if (all(words, entry.title + "\n" + entry.artist + "\n" + entry.album)) {
                // Say why this song is here.
                String why = entry.albumName;
                for (String word : words) {
                    if (entry.artist.contains(word)) {
                        why = entry.artistName;
                    }
                }
                others.add(new Hit(entry.song, entry.song.getTitle() + " - " + why));
            }
        }
        starts.addAll(titles);
        starts.addAll(others);
        return starts;
    }
}
