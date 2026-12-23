package com.akilluminati47.upod;

import android.content.ContentResolver;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.UriPermission;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import java.io.FileNotFoundException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Where a player keeps its music and how much fits on it. Normally every player shows the whole music folder. With
 * Individual Storage each generation and colour has a real folder of its own inside it, such as
 * "uPod Players/Nano 5 (2009)/Blue", which the phone's file apps and a computer see as well.
 */
final class Store {
    /** The folder inside the music folder that holds one folder for every player. */
    static final String TOP = "uPod Players";
    private static final String OWN_LOOK = "uPod";
    private static final String INDIVIDUAL = "individualStorage";
    private static final String LIMITS = "classicLimits";
    private static final String PLAYLISTS = "customPlaylistsJson";
    /** What a gigabyte was on the box. */
    private static final long GB = 1000000000L;

    /** The folder that is shown as the library, and how much of it fits. */
    static final class Place {
        final Uri tree;
        /** The player whose folder this is, or null for the whole music folder. */
        final String[] player;
        /** In bytes, or 0 when there is no limit. */
        final long limit;

        Place(Uri tree, String[] player, long limit) {
            this.tree = tree;
            this.player = player;
            this.limit = limit;
        }

        /** Tells one library from another. The whole folder without a limit is known by its address alone. */
        String id() {
            return this.tree + (this.player == null ? "" : "\n" + name(this.player)) + (this.limit == 0 ? "" : "\n" + this.limit);
        }

        /** The file that remembers this library's songs. */
        String file() {
            return this.player == null ? "library" : "library-" + name(this.player).toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-");
        }
    }

    private Store() {
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("uPodSettings", Context.MODE_PRIVATE);
    }

    // ---- Which player is this ----

    /** Generation and colour, as the names of their folders. */
    static String[] player(Context context) {
        PodStyle style = Pod.chosen(context);
        return style == null ? new String[]{OWN_LOOK} : new String[]{style.name, Pod.finish(context, style).name};
    }

    /** Every player there is, the app's own look first. */
    static List<String[]> players() {
        List<String[]> all = new ArrayList<>();
        all.add(new String[]{OWN_LOOK});
        for (PodStyle style : PodStyle.ALL) {
            for (PodStyle.Finish finish : style.finishes) {
                all.add(new String[]{style.name, finish.name});
            }
        }
        return all;
    }

    static String name(String[] player) {
        return player.length == 1 ? player[0] : player[0] + ", " + player[1];
    }

    static Place here(Context context, Uri tree) {
        return new Place(tree, individual(context) ? player(context) : null, limit(context, player(context)));
    }

    // ---- Individual Storage ----

    static boolean individual(Context context) {
        return prefs(context).getBoolean(INDIVIDUAL, false);
    }

    static void individual(Context context, boolean on) {
        prefs(context).edit().putBoolean(INDIVIDUAL, on).apply();
    }

    static String individualLabel(Context context) {
        return "Individual Storage: " + (individual(context) ? "On" : "Off");
    }

    /** Playlists belong to a player too once each has its own music. */
    static String playlistsKey(Context context) {
        return individual(context) ? playlistsKey(player(context)) : PLAYLISTS;
    }

    static String playlistsKey(String[] player) {
        return player == null ? PLAYLISTS : PLAYLISTS + "_" + name(player);
    }

    /** Making folders and copying needs more than the permission to read that playing music gets by with. */
    static boolean canWrite(Context context, Uri tree) {
        for (UriPermission permission : context.getContentResolver().getPersistedUriPermissions()) {
            if (permission.isWritePermission() && permission.getUri().equals(tree)) {
                return true;
            }
        }
        return false;
    }

    /** Makes the folders of all players, so music can be put on any of them from a computer as well. */
    static void makeFolders(Context context, Uri tree) throws FileNotFoundException {
        Folders folders = new Folders(context.getContentResolver(), tree);
        for (String[] player : players()) {
            folders.make(path(player));
        }
    }

    static String[] path(String[] player) {
        String[] path = new String[player.length + 1];
        path[0] = TOP;
        System.arraycopy(player, 0, path, 1, player.length);
        return path;
    }

    /** Finds and makes folders by name, remembering what it has seen. */
    static final class Folders {
        private static final String[] COLUMNS = {
            DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_MIME_TYPE};

        private final ContentResolver resolver;
        private final Uri tree;
        /** Folders inside a folder: its id, then the name in lower case (storage doesn't tell "Blue" from "blue"), then their id. */
        private final Map<String, Map<String, String>> inside = new HashMap<>();

        Folders(ContentResolver resolver, Uri tree) {
            this.resolver = resolver;
            this.tree = tree;
        }

        private Map<String, String> inside(String id) {
            Map<String, String> known = this.inside.get(id);
            if (known == null) {
                known = new HashMap<>();
                try (Cursor cursor = this.resolver.query(DocumentsContract.buildChildDocumentsUriUsingTree(this.tree, id), COLUMNS, null, null, null)) {
                    while (cursor != null && cursor.moveToNext()) {
                        if (DocumentsContract.Document.MIME_TYPE_DIR.equals(cursor.getString(2)) && cursor.getString(1) != null) {
                            known.put(cursor.getString(1).toLowerCase(Locale.ROOT), cursor.getString(0));
                        }
                    }
                }
                this.inside.put(id, known);
            }
            return known;
        }

        /** The document id of a folder, or null when it isn't there. */
        String find(String[] path) {
            String id = DocumentsContract.getTreeDocumentId(this.tree);
            for (String name : path) {
                id = inside(id).get(name.toLowerCase(Locale.ROOT));
                if (id == null) {
                    return null;
                }
            }
            return id;
        }

        /** The document id of a folder, which is made first if needed. */
        String make(String[] path) throws FileNotFoundException {
            String id = DocumentsContract.getTreeDocumentId(this.tree);
            for (String name : path) {
                Map<String, String> known = inside(id);
                String next = known.get(name.toLowerCase(Locale.ROOT));
                if (next == null) {
                    Uri made = DocumentsContract.createDocument(this.resolver, DocumentsContract.buildDocumentUriUsingTree(this.tree, id),
                        DocumentsContract.Document.MIME_TYPE_DIR, name);
                    if (made == null) {
                        throw new FileNotFoundException(name);
                    }
                    next = DocumentsContract.getDocumentId(made);
                    known.put(name.toLowerCase(Locale.ROOT), next);
                    this.inside.put(next, new HashMap<String, String>());
                }
                id = next;
            }
            return id;
        }
    }

    // ---- Classic Limits ----

    /** The sizes a player was sold in, in GB. Some colours came in certain sizes only. */
    static int[] sizes(String[] player) {
        PodStyle style = null;
        for (PodStyle each : PodStyle.ALL) {
            if (each.name.equals(player[0])) {
                style = each;
            }
        }
        if (style == null) {
            return new int[0];
        }
        String color = player[1];
        switch (style.id) {
            case "1g":
                return new int[]{5, 10};
            case "3g":
                return new int[]{10, 15, 20, 30, 40};
            case "mini":
                // Gold was gone when the 6 GB model came.
                return "Gold".equals(color) ? new int[]{4} : new int[]{4, 6};
            case "4g":
                return new int[]{20, 40};
            case "photo":
                return new int[]{20, 30, 40, 60};
            case "nano1":
                return new int[]{1, 2, 4};
            case "video":
                return new int[]{30, 60, 80};
            case "nano2":
                return "Silver".equals(color) ? new int[]{2, 4} : "Black".equals(color) ? new int[]{8} : "Red".equals(color) ? new int[]{4, 8} : new int[]{4};
            case "classic":
                return new int[]{80, 120, 160};
            case "nano3":
                return "Silver".equals(color) ? new int[]{4, 8} : new int[]{8};
            case "nano7":
                return new int[]{16};
            case "shuffle":
                return new int[]{2};
            default:
                return new int[]{8, 16};
        }
    }

    private static String sizeKey(String[] player) {
        return "podSize_" + name(player);
    }

    /** The chosen size of a player, or its largest one, in GB. 0 when it has no limit. */
    private static int size(Context context, String[] player) {
        int[] sizes = sizes(player);
        if (sizes.length == 0 || !prefs(context).getBoolean(LIMITS, false)) {
            return 0;
        }
        int chosen = prefs(context).getInt(sizeKey(player), 0);
        for (int size : sizes) {
            if (size == chosen) {
                return size;
            }
        }
        return sizes[sizes.length - 1];
    }

    /** How many bytes fit on a player, or 0 when there is no limit. */
    static long limit(Context context, String[] player) {
        return size(context, player) * GB;
    }

    /** The row in Settings, or null for the app's own look, which was never sold in a size. */
    static String limitLabel(Context context) {
        String[] player = player(context);
        if (sizes(player).length == 0) {
            return null;
        }
        int size = size(context, player);
        return "Classic Limits: " + (size == 0 ? "Unlimited" : size + " GB");
    }

    /** From unlimited through the sizes this player was sold in, then unlimited again. On and off count for every player. */
    static void nextLimit(Context context) {
        String[] player = player(context);
        int[] sizes = sizes(player);
        int size = size(context, player);
        int next = 0;
        for (int each : sizes) {
            if (each > size) {
                next = each;
                break;
            }
        }
        SharedPreferences.Editor editor = prefs(context).edit().putBoolean(LIMITS, next != 0);
        if (next != 0) {
            editor.putInt(sizeKey(player), next);
        }
        editor.apply();
    }

    /** "612 MB" or "7.4 GB", counted the way the boxes did. */
    static String amount(long bytes) {
        if (bytes >= GB) {
            String text = String.format(Locale.ROOT, bytes >= 100 * GB ? "%.0f" : "%.1f", bytes / (double) GB);
            return (text.endsWith(".0") ? text.substring(0, text.length() - 2) : text) + " GB";
        }
        if (bytes >= 1000000) {
            return Math.round(bytes / 1000000.0) + " MB";
        }
        return (bytes + 999) / 1000 + " KB";
    }
}
