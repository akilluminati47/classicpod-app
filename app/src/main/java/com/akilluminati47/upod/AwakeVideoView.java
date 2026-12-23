package com.akilluminati47.upod;

import android.app.Activity;
import android.view.WindowManager;
import android.widget.VideoView;

/** A video that keeps the phone's screen on while it plays, and lets it turn off when paused or stopped. */
final class AwakeVideoView extends VideoView {
    private final Activity act;

    AwakeVideoView(Activity act) {
        super(act);
        this.act = act;
    }

    private void awake(boolean on) {
        if (on) {
            this.act.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } else {
            this.act.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
    }

    @Override
    public void start() {
        super.start();
        awake(true);
    }

    @Override
    public void pause() {
        super.pause();
        awake(false);
    }

    @Override
    public void stopPlayback() {
        super.stopPlayback();
        awake(false);
    }
}
