package com.akilluminati47.upod;

import android.app.AlertDialog;
import android.content.ContentResolver;
import android.content.Context;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.os.StatFs;
import android.os.SystemClock;
import android.provider.DocumentsContract;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.zip.CRC32;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Copies and moves music between the folders of the players. These are ordinary files in ordinary folders: a copy is the
 * same file byte for byte, and it is read back and compared before it gets its name. Nothing is ever overwritten, and the
 * only files this deletes are its own unfinished copies.
 */
final class Transfer {
    /** The end of a copy's name until it is complete. Files like this are not shown as music. */
    private static final String UNFINISHED = ".upodcopy";
    private static final int BUFFER = 1 << 18;
    /** Written this often for real, so the bar shows what has arrived and Cancel never waits for long. */
    private static final long SYNC = 32L << 20;
    private static final long REFRESH_MS = 200;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    /** A music file in the music folder or on a player. */
    private static final class Item {
        /** The player it is on, or null when it is elsewhere in the music folder. */
        final String player;
        /** Folders between the player's folder and the file. */
        final String[] dirs;
        final String name;
        final long size;
        final String id;
        final String parent;

        Item(String player, String[] dirs, String name, long size, String id, String parent) {
            this.player = player;
            this.dirs = dirs;
            this.name = name;
            this.size = size;
            this.id = id;
            this.parent = parent;
        }

        /** The same on every player that has this very file. */
        String place() {
            return key(this.dirs) + "/" + this.name.toLowerCase(Locale.ROOT) + "\n" + this.size;
        }
    }

    // Only touched on the main thread.
    private static Job job;
    private static AlertDialog dialog;
    private static MainActivity shownIn;

    private Transfer() {
    }

    // ---- Turning Individual Storage on ----

    /** Makes a folder for every player, then says what to do with them. */
    static void prepare(final MainActivity act, final Uri tree) {
        final Context app = act.getApplicationContext();
        final AlertDialog wait = waiting(act, "Making a folder for every player\u2026");
        new Thread(() -> {
            String trouble = null;
            try {
                Store.makeFolders(app, tree);
            } catch (Exception e) {
                trouble = "The folders could not be made: " + reason(e);
            }
            final String text = trouble;
            MAIN.post(() -> {
                close(wait);
                if (act.isFinishing() || act.isDestroyed()) {
                    return;
                }
                if (text != null) {
                    Store.individual(act, false);
                    act.storageChanged();
                    new AlertDialog.Builder(act).setTitle("Individual Storage").setMessage(text).setPositiveButton("OK", null).show();
                    return;
                }
                new AlertDialog.Builder(act).setTitle("Individual Storage is on")
                    .setMessage("Your music folder now has a folder called \u201c" + Store.TOP + "\u201d with one folder for every generation and color. "
                        + "Put music on a player with Transfer Music, or copy files into its folder with a computer.")
                    .setPositiveButton("Transfer Music", (d, w) -> choose(act, tree)).setNegativeButton("Later", null).show();
            });
        }).start();
    }

    // ---- Choosing what goes where ----

    static void choose(final MainActivity act, final Uri tree) {
        if (job != null) {
            attach(act);
            return;
        }
        final ContentResolver resolver = act.getContentResolver();
        final AlertDialog wait = waiting(act, "Looking through your folders\u2026");
        new Thread(() -> {
            final List<Item> items = new ArrayList<>();
            String trouble = null;
            try {
                Set<String> players = new HashSet<>();
                for (String[] player : Store.players()) {
                    players.add(key(Store.path(player)));
                }
                walk(resolver, tree, DocumentsContract.getTreeDocumentId(tree), new ArrayList<String>(), null, 0, players, items);
                Collections.sort(items, (a, b) -> a.name.compareToIgnoreCase(b.name));
            } catch (Exception e) {
                trouble = "Your music folder could not be read: " + reason(e);
            }
            final String text = trouble;
            MAIN.post(() -> {
                close(wait);
                if (act.isFinishing() || act.isDestroyed()) {
                    return;
                }
                if (text != null) {
                    new AlertDialog.Builder(act).setTitle("Transfer Music").setMessage(text).setPositiveButton("OK", null).show();
                } else {
                    new Chooser(act, tree, items).show();
                }
            });
        }).start();
    }

    private static String key(String[] path) {
        return android.text.TextUtils.join("/", path).toLowerCase(Locale.ROOT);
    }

    private static void walk(ContentResolver resolver, Uri tree, String id, List<String> path, String player, int from, Set<String> players, List<Item> items) {
        String[] columns = {DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE, DocumentsContract.Document.COLUMN_SIZE};
        List<String[]> folders = new ArrayList<>();
        try (Cursor cursor = resolver.query(DocumentsContract.buildChildDocumentsUriUsingTree(tree, id), columns, null, null, null)) {
            while (cursor != null && cursor.moveToNext()) {
                String name = cursor.getString(1);
                if (name == null) {
                    continue;
                }
                if (DocumentsContract.Document.MIME_TYPE_DIR.equals(cursor.getString(2))) {
                    folders.add(new String[]{cursor.getString(0), name});
                } else if (Library.isMusic(name)) {
                    items.add(new Item(player, path.subList(from, path.size()).toArray(new String[0]), name, cursor.getLong(3), cursor.getString(0), id));
                }
            }
        }
        for (String[] folder : folders) {
            if (path.size() >= 40) {
                return;
            }
            path.add(folder[1]);
            String[] here = path.toArray(new String[0]);
            if (player == null && players.contains(key(here))) {
                // Names come from the list, so a folder that was typed in other letters still counts.
                String found = null;
                for (String[] each : Store.players()) {
                    if (key(Store.path(each)).equals(key(here))) {
                        found = Store.name(each);
                    }
                }
                walk(resolver, tree, folder[0], path, found, path.size(), players, items);
            } else {
                walk(resolver, tree, folder[0], path, player, from, players, items);
            }
            path.remove(path.size() - 1);
        }
    }

    /** The window with From, To and the list of songs. */
    private static final class Chooser {
        private final MainActivity act;
        private final Uri tree;
        private final List<Item> items;
        /** Null stands for the music folder itself. */
        private final List<String[]> places = new ArrayList<>();
        private final List<Item> listed = new ArrayList<>();
        private Spinner from;
        private Spinner to;
        private CheckBox all;
        private ListView list;
        private TextView room;
        private AlertDialog window;

        Chooser(MainActivity act, Uri tree, List<Item> items) {
            this.act = act;
            this.tree = tree;
            this.items = items;
            String here = Store.name(Store.player(act));
            List<String[]> filled = new ArrayList<>();
            List<String[]> empty = new ArrayList<>();
            this.places.add(null);
            for (String[] player : Store.players()) {
                if (Store.name(player).equals(here)) {
                    this.places.add(player);
                } else if (used(Store.name(player)) > 0) {
                    filled.add(player);
                } else {
                    empty.add(player);
                }
            }
            this.places.addAll(filled);
            this.places.addAll(empty);
        }

        private long used(String player) {
            long bytes = 0;
            for (Item item : this.items) {
                if (player == null ? item.player == null : player.equals(item.player)) {
                    bytes += item.size;
                }
            }
            return bytes;
        }

        private String title(String[] place) {
            return place == null ? "Music Folder" : Store.name(place);
        }

        void show() {
            LinearLayout box = new LinearLayout(this.act);
            box.setOrientation(LinearLayout.VERTICAL);
            int edge = dp(this.act, 24);
            box.setPadding(edge, dp(this.act, 8), edge, 0);
            List<String> names = new ArrayList<>();
            for (int i = 0; i < this.places.size(); i++) {
                String[] place = this.places.get(i);
                long bytes = used(place == null ? null : Store.name(place));
                names.add(title(place) + (i == 1 ? " (this player)" : "") + (bytes > 0 ? ", " + Store.amount(bytes) : ""));
            }
            this.from = spinner(box, "From", names);
            this.to = spinner(box, "To", names);
            int start = 0;
            for (int i = this.places.size() - 1; i >= 0; i--) {
                // Start with a place that has something on it: the music folder if possible.
                if (i != 1 && used(this.places.get(i) == null ? null : Store.name(this.places.get(i))) > 0) {
                    start = i;
                }
            }
            this.from.setSelection(start);
            this.to.setSelection(1);
            this.all = new CheckBox(this.act);
            box.addView(this.all);
            this.list = new ListView(this.act);
            this.list.setChoiceMode(ListView.CHOICE_MODE_MULTIPLE);
            this.list.setFastScrollEnabled(true);
            box.addView(this.list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.0f));
            this.room = new TextView(this.act);
            this.room.setPadding(0, dp(this.act, 8), 0, 0);
            box.addView(this.room);

            AdapterView.OnItemSelectedListener picked = new AdapterView.OnItemSelectedListener() {
                @Override
                public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                    if (parent == from) {
                        fill();
                    }
                    update();
                }

                @Override
                public void onNothingSelected(AdapterView<?> parent) {
                }
            };
            this.from.setOnItemSelectedListener(picked);
            this.to.setOnItemSelectedListener(picked);
            this.list.setOnItemClickListener((parent, view, position, id) -> update());
            this.all.setOnClickListener(view -> {
                for (int i = 0; i < this.listed.size(); i++) {
                    this.list.setItemChecked(i, this.all.isChecked());
                }
                update();
            });

            AlertDialog.Builder builder = new AlertDialog.Builder(this.act).setTitle("Transfer Music").setView(box)
                .setPositiveButton("Copy", null).setNegativeButton("Cancel", null);
            if (Build.VERSION.SDK_INT >= 24) {
                builder.setNeutralButton("Move", null);
            }
            this.window = builder.create();
            this.window.show();
            this.window.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(view -> start(false));
            if (Build.VERSION.SDK_INT >= 24) {
                this.window.getButton(DialogInterface.BUTTON_NEUTRAL).setOnClickListener(view -> start(true));
            }
            // The list takes the room that is left.
            this.window.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, this.act.getResources().getDisplayMetrics().heightPixels * 85 / 100);
            fill();
            update();
        }

        private Spinner spinner(LinearLayout box, String label, List<String> names) {
            TextView text = new TextView(this.act);
            text.setText(label);
            box.addView(text);
            Spinner spinner = new Spinner(this.act);
            ArrayAdapter<String> adapter = new ArrayAdapter<>(this.act, android.R.layout.simple_spinner_item, names);
            adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
            spinner.setAdapter(adapter);
            spinner.setContentDescription(label);
            box.addView(spinner);
            return spinner;
        }

        private void fill() {
            String[] place = this.places.get(this.from.getSelectedItemPosition());
            this.listed.clear();
            List<String> rows = new ArrayList<>();
            for (Item item : this.items) {
                if (place == null ? item.player == null : Store.name(place).equals(item.player)) {
                    this.listed.add(item);
                    rows.add(item.name + "\n" + Store.amount(item.size));
                }
            }
            this.list.setAdapter(new ArrayAdapter<>(this.act, android.R.layout.simple_list_item_multiple_choice, rows));
        }

        private List<Item> chosen() {
            List<Item> chosen = new ArrayList<>();
            for (int i = 0; i < this.listed.size(); i++) {
                if (this.list.isItemChecked(i)) {
                    chosen.add(this.listed.get(i));
                }
            }
            return chosen;
        }

        private void update() {
            List<Item> chosen = chosen();
            this.all.setChecked(!this.listed.isEmpty() && chosen.size() == this.listed.size());
            this.all.setEnabled(!this.listed.isEmpty());
            this.all.setText(this.listed.isEmpty() ? "No music here" : "Select all (" + items(this.listed.size()) + ")");
            String[] target = this.places.get(this.to.getSelectedItemPosition());
            long limit = target == null ? 0 : Store.limit(this.act, target);
            this.room.setText((chosen.isEmpty() ? "Nothing selected" : items(chosen.size()) + " selected, " + Store.amount(total(chosen)))
                + (limit > 0 ? "\n" + Store.amount(Math.max(0, limit - used(Store.name(target)))) + " free of " + Store.amount(limit) + " on " + Store.name(target) : ""));
            boolean ready = !chosen.isEmpty() && this.from.getSelectedItemPosition() != this.to.getSelectedItemPosition();
            this.window.getButton(DialogInterface.BUTTON_POSITIVE).setEnabled(ready);
            if (Build.VERSION.SDK_INT >= 24) {
                this.window.getButton(DialogInterface.BUTTON_NEUTRAL).setEnabled(ready);
            }
        }

        private void start(boolean move) {
            List<Item> chosen = chosen();
            String[] source = this.places.get(this.from.getSelectedItemPosition());
            String[] target = this.places.get(this.to.getSelectedItemPosition());
            // What is already there is skipped, so it needs no room.
            Set<String> there = new HashSet<>();
            for (Item item : this.items) {
                if (target == null ? item.player == null : Store.name(target).equals(item.player)) {
                    there.add(item.place());
                }
            }
            List<Item> coming = new ArrayList<>();
            for (Item item : chosen) {
                if (!there.contains(item.place())) {
                    coming.add(item);
                }
            }
            long need = total(coming);
            long limit = target == null ? 0 : Store.limit(this.act, target);
            long over = limit == 0 ? 0 : used(Store.name(target)) + need - limit;
            String where = title(target);
            if (over <= 0 && !move && DocumentsContract.getTreeDocumentId(this.tree).startsWith("primary:")) {
                over = need - new StatFs(Environment.getExternalStorageDirectory().getPath()).getAvailableBytes();
                where = "your phone";
            }
            if (over > 0) {
                new AlertDialog.Builder(this.act).setTitle("Not enough space")
                    .setMessage("There is not enough space on " + where + ". You need another " + Store.amount(over) + " to " + (move ? "move" : "copy") + " " + items(coming.size()) + ".")
                    .setPositiveButton("OK", null).show();
                return;
            }
            close(this.window);
            job = new Job(this.act.getApplicationContext(), this.tree, chosen, source, target, title(source), title(target), move);
            new Thread(job).start();
            attach(this.act);
        }
    }

    // ---- The work ----

    private static final class Job implements Runnable {
        final Context app;
        final Uri tree;
        final List<Item> items;
        final String[] source;
        final String[] target;
        final String from;
        final String to;
        final boolean move;
        final long bytes;
        final long started = SystemClock.elapsedRealtime();
        volatile boolean cancelled;
        volatile String name = "";
        volatile int items0;
        /** Bytes written plus bytes read back and compared, so twice the size of what is finished. */
        volatile long work;

        private final List<String> trouble = new ArrayList<>();
        private int finished;
        private int there;
        /** Where songs went, by address. */
        private final Map<String, String> went = new HashMap<>();
        /** Files in the folders written to: folder id, then name in lower case, then size. */
        private final Map<String, Map<String, Long>> files = new HashMap<>();

        Job(Context app, Uri tree, List<Item> items, String[] source, String[] target, String from, String to, boolean move) {
            this.app = app;
            this.tree = tree;
            this.items = items;
            this.source = source;
            this.target = target;
            this.from = from;
            this.to = to;
            this.move = move;
            this.bytes = total(items);
        }

        private Uri uri(String id) {
            return DocumentsContract.buildDocumentUriUsingTree(this.tree, id);
        }

        @Override
        public void run() {
            ContentResolver resolver = this.app.getContentResolver();
            Store.Folders folders = new Store.Folders(resolver, this.tree);
            long before = 0;
            for (Item item : this.items) {
                if (this.cancelled) {
                    break;
                }
                this.name = item.name;
                try {
                    String[] base = this.target == null ? new String[0] : Store.path(this.target);
                    String[] path = Arrays.copyOf(base, base.length + item.dirs.length);
                    System.arraycopy(item.dirs, 0, path, base.length, item.dirs.length);
                    one(resolver, item, folders.make(path));
                } catch (Exception e) {
                    if (!this.cancelled) {
                        this.trouble.add(item.name + ": " + reason(e));
                    }
                    if (String.valueOf(e.getMessage()).contains("ENOSPC")) {
                        break;
                    }
                }
                before += item.size;
                this.work = before * 2;
                this.items0++;
            }
            if (!this.went.isEmpty()) {
                for (Map.Entry<String, String> song : this.went.entrySet()) {
                    String[] tags = Meta.map.get(song.getKey());
                    if (tags != null) {
                        Meta.map.put(song.getValue(), tags);
                    }
                }
                Meta.save(this.app);
                if (this.move) {
                    // The shared playlists follow the songs. The player they left no longer has them.
                    playlists(Store.playlistsKey((String[]) null), this.went, false);
                    if (this.source != null) {
                        playlists(Store.playlistsKey(this.source), this.went, true);
                    }
                }
            }
            MAIN.post(() -> done(this));
        }

        private void one(ContentResolver resolver, Item item, String folder) throws Exception {
            Map<String, Long> known = this.files.get(folder);
            if (known == null) {
                known = list(resolver, folder);
                this.files.put(folder, known);
            }
            String name = item.name;
            Long same = known.get(name.toLowerCase(Locale.ROOT));
            if (same != null && same == item.size) {
                this.there++;
                return;
            }
            if (this.move) {
                if (same != null) {
                    throw new IOException("another file there has the same name");
                }
                Uri moved = DocumentsContract.moveDocument(resolver, uri(item.id), uri(item.parent), uri(folder));
                if (moved == null) {
                    throw new IOException("it could not be moved");
                }
                known.put(name.toLowerCase(Locale.ROOT), item.size);
                this.went.put(uri(item.id).toString(), uri(DocumentsContract.getDocumentId(moved)).toString());
                this.finished++;
                return;
            }
            int dot = name.lastIndexOf('.');
            for (int n = 2; known.containsKey(name.toLowerCase(Locale.ROOT)); n++) {
                name = item.name.substring(0, dot) + " (" + n + ")" + item.name.substring(dot);
            }
            Uri draft = DocumentsContract.createDocument(resolver, uri(folder), "application/octet-stream", name + UNFINISHED);
            if (draft == null) {
                throw new IOException("the copy could not be made");
            }
            boolean whole = false;
            try {
                copy(resolver, uri(item.id), draft);
                Uri copy = DocumentsContract.renameDocument(resolver, draft, name);
                whole = true;
                known.put(name.toLowerCase(Locale.ROOT), item.size);
                this.went.put(uri(item.id).toString(), uri(DocumentsContract.getDocumentId(copy == null ? draft : copy)).toString());
                this.finished++;
            } finally {
                if (!whole) {
                    DocumentsContract.deleteDocument(resolver, draft);
                }
            }
        }

        /** What is in a folder. Copies that were cut short, when the phone went off for example, are cleared away first. */
        private Map<String, Long> list(ContentResolver resolver, String folder) throws FileNotFoundException {
            Map<String, Long> known = new HashMap<>();
            List<String> unfinished = new ArrayList<>();
            String[] columns = {DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_SIZE, DocumentsContract.Document.COLUMN_DOCUMENT_ID};
            try (Cursor cursor = resolver.query(DocumentsContract.buildChildDocumentsUriUsingTree(this.tree, folder), columns, null, null, null)) {
                while (cursor != null && cursor.moveToNext()) {
                    if (cursor.getString(0) != null && cursor.getString(0).endsWith(UNFINISHED)) {
                        unfinished.add(cursor.getString(2));
                    } else if (cursor.getString(0) != null) {
                        known.put(cursor.getString(0).toLowerCase(Locale.ROOT), cursor.getLong(1));
                    }
                }
            }
            for (String id : unfinished) {
                DocumentsContract.deleteDocument(resolver, uri(id));
            }
            return known;
        }

        private void step(int bytes) throws IOException {
            if (this.cancelled) {
                throw new IOException("cancelled");
            }
            this.work += bytes;
        }

        private void copy(ContentResolver resolver, Uri source, Uri target) throws IOException {
            byte[] buffer = new byte[BUFFER];
            CRC32 sent = new CRC32();
            try (InputStream in = resolver.openInputStream(source); ParcelFileDescriptor file = resolver.openFileDescriptor(target, "w")) {
                if (in == null || file == null) {
                    throw new FileNotFoundException("it could not be opened");
                }
                try (FileOutputStream out = new FileOutputStream(file.getFileDescriptor())) {
                    long waiting = 0;
                    for (int n = in.read(buffer); n >= 0; n = in.read(buffer)) {
                        out.write(buffer, 0, n);
                        sent.update(buffer, 0, n);
                        waiting += n;
                        if (waiting >= SYNC) {
                            out.getFD().sync();
                            waiting = 0;
                        }
                        step(n);
                    }
                    out.getFD().sync();
                }
            }
            CRC32 arrived = new CRC32();
            try (InputStream in = resolver.openInputStream(target)) {
                for (int n = in == null ? -1 : in.read(buffer); n >= 0; n = in.read(buffer)) {
                    arrived.update(buffer, 0, n);
                    step(n);
                }
            }
            if (sent.getValue() != arrived.getValue()) {
                throw new IOException("the copy differs from the original");
            }
        }

        private void playlists(String key, Map<String, String> moved, boolean drop) {
            SharedPreferences prefs = this.app.getSharedPreferences("uPodSettings", Context.MODE_PRIVATE);
            String json = prefs.getString(key, null);
            if (json == null) {
                return;
            }
            try {
                JSONArray lists = new JSONArray(json);
                for (int i = 0; i < lists.length(); i++) {
                    JSONArray songs = lists.getJSONObject(i).optJSONArray("songs");
                    JSONArray kept = new JSONArray();
                    for (int j = 0; songs != null && j < songs.length(); j++) {
                        JSONObject song = songs.getJSONObject(j);
                        String now = moved.get(song.optString("uri"));
                        if (now == null || !drop) {
                            kept.put(now == null ? song : song.put("uri", now));
                        }
                    }
                    lists.getJSONObject(i).put("songs", kept);
                }
                prefs.edit().putString(key, lists.toString()).apply();
            } catch (JSONException e) {
                // Playlists that can't be read are left as they are.
            }
        }

        /** What the window under the bar says. */
        String details() {
            long ms = Math.max(1, SystemClock.elapsedRealtime() - this.started);
            long done = this.work / 2;
            StringBuilder text = new StringBuilder("Name: ").append(this.name);
            text.append("\nItems remaining: ").append(this.items.size() - this.items0).append(" (").append(Store.amount(Math.max(0, this.bytes - done))).append(")");
            if (!this.move && ms > 1000 && done > 0) {
                long left = (this.bytes - done) * ms / done / 1000;
                text.append("\nTime remaining: ").append(left < 5 ? "a few seconds" : left < 90 ? "about " + (left + 4) / 5 * 5 + " seconds" : "about " + (left + 59) / 60 + " minutes");
                text.append("\nSpeed: ").append(Store.amount(done * 1000 / ms)).append("/s");
            }
            return text.toString();
        }
    }

    // ---- The window while it runs ----

    /** Shows the running transfer, also after the phone was turned or the app was left for a while. */
    static void attach(final MainActivity act) {
        if (job == null || dialog != null && shownIn == act) {
            return;
        }
        close(dialog);
        final Job now = job;
        LinearLayout box = new LinearLayout(act);
        box.setOrientation(LinearLayout.VERTICAL);
        int edge = dp(act, 24);
        box.setPadding(edge, dp(act, 12), edge, 0);
        final TextView head = new TextView(act);
        head.setText("From " + now.from + "\nTo " + now.to);
        box.addView(head);
        final ProgressBar bar = new ProgressBar(act, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(1000);
        LinearLayout.LayoutParams wide = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wide.topMargin = dp(act, 14);
        wide.bottomMargin = dp(act, 10);
        box.addView(bar, wide);
        final TextView details = new TextView(act);
        details.setMinLines(4);
        box.addView(details);
        final AlertDialog window = new AlertDialog.Builder(act).setView(box).setCancelable(false)
            .setTitle((now.move ? "Moving " : "Copying ") + items(now.items.size()) + " (" + Store.amount(now.bytes) + ")")
            .setNegativeButton("Cancel", null).create();
        window.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        window.show();
        window.getButton(DialogInterface.BUTTON_NEGATIVE).setOnClickListener(view -> {
            now.cancelled = true;
            view.setEnabled(false);
        });
        dialog = window;
        shownIn = act;
        new Runnable() {
            @Override
            public void run() {
                if (dialog != window || job != now) {
                    return;
                }
                long part = now.bytes == 0 ? 0 : now.work * 500 / now.bytes;
                bar.setProgress((int) Math.min(1000, part));
                details.setText(now.details());
                MAIN.postDelayed(this, REFRESH_MS);
            }
        }.run();
    }

    static void detach(MainActivity act) {
        if (shownIn == act) {
            close(dialog);
            dialog = null;
            shownIn = null;
        }
    }

    private static void done(Job now) {
        MainActivity act = shownIn;
        close(dialog);
        dialog = null;
        shownIn = null;
        job = null;
        String verb = now.move ? "moved" : "copied";
        String text = items(now.finished) + " " + verb + " to " + now.to;
        if (now.there > 0) {
            text += ". " + items(now.there) + (now.there == 1 ? " was" : " were") + " already there";
        }
        if (now.cancelled) {
            text += ". Cancelled";
        }
        if (act == null || act.isFinishing() || act.isDestroyed()) {
            Toast.makeText(now.app, text, Toast.LENGTH_LONG).show();
            return;
        }
        if (now.finished > 0) {
            act.storageChanged();
        }
        if (now.trouble.isEmpty()) {
            Toast.makeText(act, text, Toast.LENGTH_LONG).show();
            return;
        }
        StringBuilder list = new StringBuilder(text).append(".\n\n").append(items(now.trouble.size())).append(" could not be ").append(verb).append(":");
        for (int i = 0; i < now.trouble.size() && i < 8; i++) {
            list.append("\n").append(now.trouble.get(i));
        }
        if (now.trouble.size() > 8) {
            list.append("\nand ").append(now.trouble.size() - 8).append(" more");
        }
        new AlertDialog.Builder(act).setTitle("Transfer Music").setMessage(list).setPositiveButton("OK", null).show();
    }

    // ---- Small things ----

    private static AlertDialog waiting(MainActivity act, String text) {
        AlertDialog wait = new AlertDialog.Builder(act).setMessage(text).setCancelable(false).create();
        wait.show();
        return wait;
    }

    private static void close(AlertDialog window) {
        try {
            if (window != null && window.isShowing()) {
                window.dismiss();
            }
        } catch (IllegalArgumentException e) {
            // Its activity is already gone.
        }
    }

    private static String reason(Exception e) {
        String text = e.getMessage();
        return text == null ? e.getClass().getSimpleName() : text.contains("ENOSPC") ? "your phone is full" : text;
    }

    private static String items(int count) {
        return count + (count == 1 ? " item" : " items");
    }

    private static long total(List<Item> items) {
        long bytes = 0;
        for (Item item : items) {
            bytes += item.size;
        }
        return bytes;
    }

    private static int dp(Context context, int size) {
        return Math.round(size * context.getResources().getDisplayMetrics().density);
    }
}
