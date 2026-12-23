package com.akilluminati47.upod;

import android.graphics.Bitmap;
import java.util.Collections;
import java.util.List;

/** What the drawn iPod screens show at one moment: a list, or the song that is playing. */
final class PodState {
    String menu = "";
    String title = "";
    List<String> items = Collections.emptyList();
    String empty = "";
    int selected;
    int top;
    boolean chevrons;

    String song = "";
    String artist = "";
    String album = "";
    Bitmap art;
    int index;
    int count;
    int position;
    int duration;
    boolean playing;
    boolean paused;
    boolean shuffle;
    int repeat;
}
