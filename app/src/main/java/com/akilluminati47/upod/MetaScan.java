package com.akilluminati47.upod;

import android.content.Context;
import android.media.MediaMetadataRetriever;
import android.net.Uri;

/** Reads the artist, album, genre and track number from a song's file. */
final class MetaScan {
    private MetaScan() {
    }

    private static String ex(MediaMetadataRetriever retriever, int key) {
        String value = retriever.extractMetadata(key);
        return value == null ? "" : value.replace("\t", " ").replace("\n", " ").replace("\r", " ").trim();
    }

    static String[] read(Context context, Uri uri) {
        String[] tags = {"", "", "", ""};
        MediaMetadataRetriever retriever = new MediaMetadataRetriever();
        try {
            retriever.setDataSource(context, uri);
            tags[0] = ex(retriever, MediaMetadataRetriever.METADATA_KEY_ARTIST);
            if (tags[0].isEmpty()) {
                tags[0] = ex(retriever, MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST);
            }
            tags[1] = ex(retriever, MediaMetadataRetriever.METADATA_KEY_ALBUM);
            tags[2] = ex(retriever, MediaMetadataRetriever.METADATA_KEY_GENRE);
            tags[3] = ex(retriever, MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER);
        } catch (Exception e) {
            // Not every file has readable tags.
        }
        try {
            retriever.release();
        } catch (Exception e) {
            // Nothing left to free.
        }
        return tags;
    }
}
