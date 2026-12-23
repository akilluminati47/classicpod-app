package com.akilluminati47.upod;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Pair;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** A few album covers from the library, shown beside the menus of the later models. */
final class Covers {
    private static final int WANTED = 6;
    private static final int SONGS_TO_TRY = 60;
    private static final int SIZE = 480;

    /** Covers with the album each belongs to. */
    private static List<Pair<String, Bitmap>> all = new ArrayList<>();
    private static String loadedFor;

    private Covers() {
    }

    /** The loaded covers, without the one from "album", which is already on show. */
    static List<Bitmap> except(String album) {
        List<Bitmap> covers = new ArrayList<>();
        for (Pair<String, Bitmap> cover : all) {
            if (!cover.first.equalsIgnoreCase(album)) {
                covers.add(cover.second);
            }
        }
        return covers;
    }

    /** Loads covers once per library, off the main thread, then runs "done" on it. */
    static void load(Context context, List<Song> library, final Runnable done) {
        if (library.isEmpty()) {
            return;
        }
        String key = library.size() + "|" + library.get(0).getUri();
        if (key.equals(loadedFor)) {
            return;
        }
        loadedFor = key;
        final Context app = context.getApplicationContext();
        final List<Song> songs = new ArrayList<>(library);
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<Pair<String, Bitmap>> found = new ArrayList<>();
                Set<String> albums = new HashSet<>();
                int tried = 0;
                for (Song song : songs) {
                    if (found.size() >= WANTED || tried >= SONGS_TO_TRY) {
                        break;
                    }
                    if (Meta.map.containsKey(song.getUri().toString()) && !albums.add(Meta.val(2, song))) {
                        continue;
                    }
                    tried++;
                    Bitmap cover = read(app, song.getUri());
                    if (cover != null) {
                        found.add(new Pair<>(Meta.val(2, song), cover));
                    }
                }
                new Handler(Looper.getMainLooper()).post(new Runnable() {
                    @Override
                    public void run() {
                        all = found;
                        done.run();
                    }
                });
            }
        }).start();
    }

    private static Bitmap read(Context context, Uri uri) {
        MediaMetadataRetriever retriever = new MediaMetadataRetriever();
        try {
            retriever.setDataSource(context, uri);
            byte[] picture = retriever.getEmbeddedPicture();
            return picture == null ? null : decode(picture);
        } catch (Exception | OutOfMemoryError e) {
            return null;
        } finally {
            try {
                retriever.release();
            } catch (Exception e) {
                // Nothing left to free.
            }
        }
    }

    /** Decodes at about the size it is shown, so very large covers don't use much memory. */
    static Bitmap decode(byte[] picture) {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(picture, 0, picture.length, options);
        int shorter = Math.min(options.outWidth, options.outHeight);
        options.inSampleSize = 1;
        while (shorter / (options.inSampleSize * 2) >= SIZE) {
            options.inSampleSize *= 2;
        }
        options.inJustDecodeBounds = false;
        return BitmapFactory.decodeByteArray(picture, 0, picture.length, options);
    }
}
