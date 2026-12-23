package com.akilluminati47.upod;

import android.content.Context;
import android.graphics.Bitmap;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Artist, album and cover of the playing song, read once and shared by the screen and the lock screen. */
final class SongInfo {
    interface Ready {
        void onReady(SongInfo info);
    }

    private static final ExecutorService READER = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    /** The song asked for most recently. Older requests are dropped, so skipping quickly doesn't pile up work. */
    private static volatile String wanted;
    private static volatile SongInfo last;

    final String uri;
    /** Empty when the file doesn't say. */
    final String artist;
    final String album;
    final Bitmap art;

    private SongInfo(String uri, String artist, String album, Bitmap art) {
        this.uri = uri;
        this.artist = artist == null ? "" : artist.trim();
        this.album = album == null ? "" : album.trim();
        this.art = art;
    }

    /** What is already known about a song, or null. */
    static SongInfo known(String uri) {
        SongInfo info = last;
        return info != null && info.uri.equals(uri) ? info : null;
    }

    /** Reads a song's details in the background, then hands them over on the main thread. */
    static void load(Context context, final String uri, final Ready ready) {
        final Context app = context.getApplicationContext();
        wanted = uri;
        READER.execute(new Runnable() {
            @Override
            public void run() {
                if (!uri.equals(wanted)) {
                    return;
                }
                final SongInfo info = known(uri) != null ? last : read(app, uri);
                last = info;
                MAIN.post(new Runnable() {
                    @Override
                    public void run() {
                        ready.onReady(info);
                    }
                });
            }
        });
    }

    private static SongInfo read(Context context, String uri) {
        MediaMetadataRetriever retriever = new MediaMetadataRetriever();
        String artist = null;
        String album = null;
        Bitmap art = null;
        try {
            retriever.setDataSource(context, Uri.parse(uri));
            artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST);
            album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM);
            byte[] picture = retriever.getEmbeddedPicture();
            art = picture == null ? null : Covers.decode(picture);
        } catch (Exception | OutOfMemoryError e) {
            // Some files have no readable details. They can still play.
        } finally {
            try {
                retriever.release();
            } catch (Exception e) {
                // Nothing left to free.
            }
        }
        return new SongInfo(uri, artist, album, art);
    }
}
