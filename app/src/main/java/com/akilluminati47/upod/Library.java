package com.akilluminati47.upod;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.DocumentsContract;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Finds the songs in the chosen folder without holding up the screen. The list from last time is kept in a file and
 * shown right away, while the folder is read again behind it for anything new.
 */
final class Library {
    /** Told about the library on the main thread. */
    interface Listener {
        /** A new list of songs. "complete" is false while the folder is still being read again. */
        void onSongs(List<Song> songs, boolean complete);

        /** Songs found so far, during the very first look through a folder. */
        void onSearching(int found);

        void onUnreadable();

        /** More artists, albums and genres are known now. */
        void onTags();
    }

    private static final Set<String> EXTENSIONS = new HashSet<>(Arrays.asList("mp3", "m4a", "aac", "wav", "ogg", "opus", "flac", "3gp"));
    private static final int FORMAT = 1;
    private static final long REPORT_MS = 300;
    private static final long TAGS_MS = 1500;
    private static final int TAGS_SAVE = 500;

    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    // Only touched on the main thread.
    private static Listener listener;
    private static List<Song> songs;
    private static String folder;
    private static boolean reading;
    private static long used;
    private static int left;

    /** Goes up when another folder is chosen, which stops work on the old one. */
    private static volatile int run;

    private Library() {
    }

    static void listen(Listener now) {
        listener = now;
    }

    static void unlisten(Listener old) {
        if (listener == old) {
            listener = null;
        }
    }

    /** True until there is a list to show for the chosen folder. */
    static boolean loading() {
        return songs == null && reading;
    }

    /** Bytes taken on a player with a limit. Known once its folder has been read. */
    static long used() {
        return used;
    }

    /** Songs in the folder that no longer fit on the player. */
    static int left() {
        return left;
    }

    /**
     * Shows a folder's songs. If they are already in memory that happens before this returns, and the folder is only
     * read again when "refresh" is set.
     */
    static void open(Context context, final Store.Place place, boolean refresh) {
        final Context app = context.getApplicationContext();
        boolean same = place.id().equals(folder);
        if (same && songs != null) {
            listener.onSongs(songs, !reading && !refresh);
        }
        if (same && (reading || songs != null && !refresh)) {
            return;
        }
        if (!same) {
            songs = null;
        }
        folder = place.id();
        reading = true;
        final int mine = ++run;
        final List<Song> shown = songs;
        WORKER.execute(new Runnable() {
            @Override
            public void run() {
                read(app, place, shown, mine);
            }
        });
    }

    private static void read(Context app, Store.Place place, List<Song> shown, final int mine) {
        Meta.load(app);
        if (shown == null) {
            shown = restore(app, place);
            if (shown != null) {
                deliver(shown, mine, false);
            }
        }
        List<Song> found = new ArrayList<>();
        final long[] room = new long[2];
        try {
            String id = place.player == null ? DocumentsContract.getTreeDocumentId(place.tree) : new Store.Folders(app.getContentResolver(), place.tree).find(Store.path(place.player));
            Scan scan = new Scan(app.getContentResolver(), place.tree, shown == null, mine);
            if (id != null) {
                scan.folder(id, 0, place.player != null);
            }
            for (Entry entry : fitting(once(scan.found), place.limit, room)) {
                found.add(entry.song);
            }
        } catch (Exception e) {
            // The folder was removed, or it is on a card that isn't in the phone.
            MAIN.post(new Runnable() {
                @Override
                public void run() {
                    if (mine == run) {
                        reading = false;
                        used = 0;
                        left = 0;
                        songs = new ArrayList<>();
                        if (listener != null) {
                            listener.onUnreadable();
                        }
                    }
                }
            });
            return;
        }
        if (mine != run) {
            return;
        }
        Collections.sort(found, new Comparator<Song>() {
            @Override
            public int compare(Song a, Song b) {
                return a.getTitle().toLowerCase(Locale.ROOT).compareTo(b.getTitle().toLowerCase(Locale.ROOT));
            }
        });
        boolean changed = !found.equals(shown);
        MAIN.post(new Runnable() {
            @Override
            public void run() {
                if (mine == run) {
                    used = room[0];
                    left = (int) room[1];
                }
            }
        });
        deliver(changed ? found : shown, mine, true);
        if (changed) {
            store(app, place, found);
        }
        readTags(app, found, mine);
    }

    private static void deliver(final List<Song> list, final int mine, final boolean complete) {
        MAIN.post(new Runnable() {
            @Override
            public void run() {
                if (mine != run) {
                    return;
                }
                boolean news = songs != list;
                songs = list;
                if (complete) {
                    reading = false;
                }
                if (listener != null && (news || complete)) {
                    listener.onSongs(list, complete);
                }
            }
        });
    }

    /** A song file, with what is needed to tell whether it fits and whether it is a copy. */
    static final class Entry {
        final Song song;
        final String file;
        final long size;
        final long date;
        /** Inside the folder of one of the players. */
        final boolean onPlayer;

        Entry(Song song, String file, long size, long date, boolean onPlayer) {
            this.song = song;
            this.file = file;
            this.size = size;
            this.date = date;
            this.onPlayer = onPlayer;
        }
    }

    static boolean isMusic(String name) {
        int dot = name.lastIndexOf('.');
        return dot >= 0 && EXTENSIONS.contains(name.substring(dot + 1).toLowerCase(Locale.ROOT));
    }

    /** A song that was copied to one or more players is still one song when the whole folder is shown. */
    private static List<Entry> once(List<Entry> all) {
        List<Entry> kept = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (int pass = 0; pass < 2; pass++) {
            for (Entry entry : all) {
                if (entry.onPlayer == (pass == 1)) {
                    String name = entry.file.toLowerCase(Locale.ROOT);
                    boolean first = seen.add(name + "\n" + entry.size);
                    // Transfer Music adds a number to a copy whose name was taken.
                    String plain = name.replaceFirst(" \\(\\d+\\)(\\.[^.]+)$", "$1");
                    if (pass == 0 || first && (plain.equals(name) || !seen.contains(plain + "\n" + entry.size))) {
                        kept.add(entry);
                    }
                }
            }
        }
        return kept;
    }

    /** What was there first stays when a player is full. room gets the bytes used and the number of songs left out. */
    private static List<Entry> fitting(List<Entry> all, long limit, long[] room) {
        List<Entry> kept = all;
        if (limit > 0) {
            Collections.sort(all, new Comparator<Entry>() {
                @Override
                public int compare(Entry a, Entry b) {
                    return a.date != b.date ? Long.compare(a.date, b.date) : a.song.getUri().compareTo(b.song.getUri());
                }
            });
            kept = new ArrayList<>();
        }
        for (Entry entry : limit > 0 ? all : new ArrayList<Entry>()) {
            if (room[0] + entry.size <= limit) {
                room[0] += entry.size;
                kept.add(entry);
            } else {
                room[1]++;
            }
        }
        return kept;
    }

    private static final class Scan {
        private static final String[] COLUMNS = {
            DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE, DocumentsContract.Document.COLUMN_LAST_MODIFIED};
        private static final int DEEPEST = 40;

        private final ContentResolver resolver;
        private final Uri tree;
        private final List<Entry> found = new ArrayList<>();
        private final boolean report;
        private final int mine;
        private long reported = SystemClock.uptimeMillis();

        Scan(ContentResolver resolver, Uri tree, boolean report, int mine) {
            this.resolver = resolver;
            this.tree = tree;
            this.report = report;
            this.mine = mine;
        }

        /** alone: this is one player's own folder, so there is nothing to compare its songs with. */
        void folder(String id, int depth, boolean alone) {
            folder(id, depth, alone, false);
        }

        private void folder(String id, int depth, boolean alone, boolean onPlayer) {
            List<String> inside = new ArrayList<>();
            String players = null;
            try (Cursor cursor = this.resolver.query(DocumentsContract.buildChildDocumentsUriUsingTree(this.tree, id), COLUMNS, null, null, null)) {
                while (cursor != null && cursor.moveToNext()) {
                    String name = cursor.getString(1);
                    if (name == null) {
                        continue;
                    }
                    if (DocumentsContract.Document.MIME_TYPE_DIR.equals(cursor.getString(2))) {
                        inside.add(cursor.getString(0));
                        if (depth == 0 && !alone && Store.TOP.equalsIgnoreCase(name)) {
                            players = cursor.getString(0);
                        }
                        continue;
                    }
                    if (isMusic(name)) {
                        Song song = new Song(name.substring(0, name.lastIndexOf('.')), DocumentsContract.buildDocumentUriUsingTree(this.tree, cursor.getString(0)));
                        this.found.add(new Entry(song, name, cursor.getLong(3), cursor.getLong(4), onPlayer));
                    }
                }
            } catch (RuntimeException e) {
                if (depth == 0) {
                    throw e;
                }
                // One unreadable folder shouldn't hide the rest.
            }
            report();
            for (String next : inside) {
                if (this.mine != run || depth >= DEEPEST) {
                    return;
                }
                folder(next, depth + 1, alone, onPlayer || next.equals(players));
            }
        }

        private void report() {
            long now = SystemClock.uptimeMillis();
            if (!this.report || now - this.reported < REPORT_MS) {
                return;
            }
            this.reported = now;
            final int count = this.found.size();
            final int mine = this.mine;
            MAIN.post(new Runnable() {
                @Override
                public void run() {
                    if (mine == run && listener != null && loading()) {
                        listener.onSearching(count);
                    }
                }
            });
        }
    }

    // ---- The list from last time ----

    private static List<Song> restore(Context context, Store.Place place) {
        File file = new File(context.getNoBackupFilesDir(), place.file());
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(new FileInputStream(file), 1 << 16))) {
            if (in.readInt() != FORMAT || !in.readUTF().equals(place.id())) {
                return null;
            }
            int count = in.readInt();
            List<Song> list = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                list.add(new Song(in.readUTF(), Uri.parse(in.readUTF())));
            }
            return list;
        } catch (IOException e) {
            // Not saved yet, or cut short. The folder is about to be read anyway.
            return null;
        }
    }

    private static void store(Context context, Store.Place place, List<Song> list) {
        File file = new File(context.getNoBackupFilesDir(), place.file());
        File draft = new File(context.getNoBackupFilesDir(), place.file() + ".new");
        try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(draft), 1 << 16))) {
            out.writeInt(FORMAT);
            out.writeUTF(place.id());
            out.writeInt(list.size());
            for (Song song : list) {
                out.writeUTF(song.getTitle());
                out.writeUTF(song.getUri().toString());
            }
        } catch (IOException e) {
            draft.delete();
            return;
        }
        if (!draft.renameTo(file)) {
            draft.delete();
        }
    }

    // ---- Artists, albums and genres ----

    private static void readTags(Context context, List<Song> list, int mine) {
        int read = 0;
        long told = SystemClock.uptimeMillis();
        for (Song song : list) {
            if (mine != run) {
                break;
            }
            String uri = song.getUri().toString();
            if (Meta.map.containsKey(uri)) {
                continue;
            }
            Meta.map.put(uri, MetaScan.read(context, song.getUri()));
            read++;
            if (read % TAGS_SAVE == 0) {
                Meta.save(context);
            }
            if (SystemClock.uptimeMillis() - told > TAGS_MS) {
                tellTags(mine);
                told = SystemClock.uptimeMillis();
            }
        }
        if (read > 0) {
            Meta.save(context);
            tellTags(mine);
        }
    }

    private static void tellTags(final int mine) {
        MAIN.post(new Runnable() {
            @Override
            public void run() {
                if (mine == run && listener != null) {
                    listener.onTags();
                }
            }
        });
    }
}
