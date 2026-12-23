package com.akilluminati47.upod;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;

public final class Meta {
    public static int backIdx;
    public static String key;
    public static ConcurrentHashMap<String, String[]> map = new ConcurrentHashMap<>();
    public static int kind = 1;

    public static final class Trk implements Comparator {
        @Override
        public int compare(Object obj, Object obj2) {
            return Meta.trk((Song) obj) - Meta.trk((Song) obj2);
        }
    }

    public static String catName(int i) {
        return i == 1 ? "Artists" : i == 2 ? "Albums" : "Genres";
    }

    private static final String FILE = "tags";
    private static boolean loaded;

    // Lists already worked out, so scrolling through them doesn't sort the whole library for every row.
    private static final ArrayList[] KNOWN_CATS = new ArrayList[4];
    private static List catsOf;
    private static ArrayList knownSongs;
    private static List songsOf;
    private static String songsKey;
    private static int songsKind;

    /** Call on the main thread after tags have been added, so the lists are worked out again. */
    static void changed() {
        catsOf = null;
        songsOf = null;
    }

    public static ArrayList cats(int i, List list) {
        if (catsOf != list) {
            Arrays.fill(KNOWN_CATS, null);
            catsOf = list;
        }
        if (KNOWN_CATS[i] == null) {
            TreeSet treeSet = new TreeSet(String.CASE_INSENSITIVE_ORDER);
            Iterator it = list.iterator();
            while (it.hasNext()) {
                treeSet.add(val(i, (Song) it.next()));
            }
            KNOWN_CATS[i] = new ArrayList(treeSet);
        }
        return KNOWN_CATS[i];
    }

    /** Reads the saved tags, once. Older versions kept them with the settings, which slowed every start. */
    static synchronized void load(Context context) {
        if (loaded) {
            return;
        }
        loaded = true;
        SharedPreferences settings = context.getSharedPreferences("uPodSettings", 0);
        String old = settings.getString("metaCache", null);
        if (old != null) {
            for (String line : old.split("\n")) {
                add(line);
            }
            if (save(context)) {
                settings.edit().remove("metaCache").apply();
            }
            return;
        }
        File file = new File(context.getNoBackupFilesDir(), FILE);
        try (BufferedReader in = new BufferedReader(new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8), 1 << 16)) {
            for (String line = in.readLine(); line != null; line = in.readLine()) {
                add(line);
            }
        } catch (IOException e) {
            // Nothing saved yet. The tags are read from the songs again.
        }
    }

    private static void add(String line) {
        String[] parts = line.split("\t", -1);
        if (parts.length == 5) {
            map.put(parts[0], new String[]{parts[1], parts[2], parts[3], parts[4]});
        }
    }

    static synchronized boolean save(Context context) {
        File file = new File(context.getNoBackupFilesDir(), FILE);
        File draft = new File(context.getNoBackupFilesDir(), FILE + ".new");
        try (Writer out = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(draft), StandardCharsets.UTF_8), 1 << 16)) {
            for (Map.Entry<String, String[]> entry : map.entrySet()) {
                out.write(entry.getKey());
                for (String part : entry.getValue()) {
                    out.write('\t');
                    out.write(part);
                }
                out.write('\n');
            }
        } catch (IOException e) {
            draft.delete();
            return false;
        }
        return draft.renameTo(file);
    }

    public static ArrayList songsFor(int i, String str, List list) {
        if (songsOf == list && songsKind == i && str != null && str.equals(songsKey)) {
            return knownSongs;
        }
        ArrayList arrayList = new ArrayList();
        Iterator it = list.iterator();
        while (it.hasNext()) {
            Song song = (Song) it.next();
            if (val(i, song).equalsIgnoreCase(str)) {
                arrayList.add(song);
            }
        }
        if (i == 2) {
            Collections.sort(arrayList, new Trk());
        }
        songsOf = list;
        songsKind = i;
        songsKey = str;
        knownSongs = arrayList;
        return arrayList;
    }

    static List<String> titles(List<Song> songs) {
        List<String> titles = new ArrayList<>(songs.size());
        for (Song song : songs) {
            titles.add(song.getTitle());
        }
        return titles;
    }

    public static int trk(Song song) {
        String[] strArr = map.get(song.getUri().toString());
        if (strArr != null) {
            String str = strArr[3];
            String strSubstring = str;
            if (str != null) {
                try {
                    int iIndexOf = strSubstring.indexOf(47);
                    if (iIndexOf >= 0) {
                        strSubstring = strSubstring.substring(0, iIndexOf);
                    }
                    return Integer.parseInt(strSubstring.trim());
                } catch (Throwable th) {
                    return 9999;
                }
            }
        }
        return 9999;
    }

    public static String unk(int i) {
        return i == 1 ? "Unknown Artist" : i == 2 ? "Unknown Album" : "Unknown Genre";
    }

    /** An artist (1), album (2) or genre (3) as the file gives it. Empty when it doesn't say, or isn't read yet. */
    static String tag(int i, Song song) {
        String[] tags = map.get(song.getUri().toString());
        return tags == null || tags[i - 1] == null ? "" : tags[i - 1];
    }

    public static String val(int i, Song song) {
        String tag = tag(i, song);
        return tag.isEmpty() ? unk(i) : tag;
    }
}
