package com.akilluminati47.upod;

import android.net.Uri;

public final class Song {
    private final String title;
    private final Uri uri;

    public Song(String title, Uri uri) {
        if (title == null) {
            throw new NullPointerException("title");
        }
        if (uri == null) {
            throw new NullPointerException("uri");
        }
        this.title = title;
        this.uri = uri;
    }

    public String getTitle() {
        return this.title;
    }

    public Uri getUri() {
        return this.uri;
    }

    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Song)) {
            return false;
        }
        Song s = (Song) other;
        return this.title.equals(s.title) && this.uri.equals(s.uri);
    }

    public int hashCode() {
        return (this.title.hashCode() * 31) + this.uri.hashCode();
    }

    public String toString() {
        return "Song(title=" + this.title + ", uri=" + this.uri + ")";
    }
}
