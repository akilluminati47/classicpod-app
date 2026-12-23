package com.akilluminati47.upod;

import android.app.Activity;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.widget.FrameLayout;
import android.widget.MediaController;
import android.widget.Toast;
import android.widget.VideoView;
import androidx.core.view.ViewCompat;

public class VideoActivity extends Activity implements MediaPlayer.OnCompletionListener, MediaPlayer.OnErrorListener {
    public static int lastPos = -1;
    private int pos;
    private VideoView video;
    private final Noisy noisy = new Noisy(new Runnable() {
        @Override
        public void run() {
            if (video != null) {
                video.pause();
            }
        }
    });

    @Override
    public void onCompletion(MediaPlayer mediaPlayer) {
        finish();
    }

    @Override
    protected void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        FrameLayout frameLayout = new FrameLayout(this);
        frameLayout.setBackgroundColor(ViewCompat.MEASURED_STATE_MASK);
        VideoView videoView = new AwakeVideoView(this);
        frameLayout.addView(videoView, new FrameLayout.LayoutParams(-1, -1, 17));
        MediaController mediaController = new MediaController(this);
        mediaController.setAnchorView(videoView);
        videoView.setMediaController(mediaController);
        videoView.setOnErrorListener(this);
        videoView.setOnCompletionListener(this);
        this.video = videoView;
        this.pos = getIntent().getIntExtra("pos", 0);
        frameLayout.setSystemUiVisibility(5894);
        setContentView(frameLayout);
        Uri data = getIntent().getData();
        if (data == null) {
            finish();
        } else {
            videoView.setVideoURI(data);
            videoView.start();
        }
    }

    @Override
    protected void onDestroy() {
        VideoView videoView = this.video;
        if (videoView != null) {
            videoView.stopPlayback();
        }
        super.onDestroy();
    }

    @Override
    public boolean onError(MediaPlayer mediaPlayer, int i, int i2) {
        Toast.makeText(this, "Can't play this video", 1).show();
        finish();
        return true;
    }

    @Override
    protected void onPause() {
        super.onPause();
        this.noisy.stop(this);
        VideoView videoView = this.video;
        if (videoView != null) {
            int currentPosition = videoView.getCurrentPosition();
            this.pos = currentPosition;
            lastPos = currentPosition;
            videoView.pause();
        }
    }

    @Override
    protected void onResume() {
        int i;
        super.onResume();
        this.noisy.start(this);
        VideoView videoView = this.video;
        if (videoView == null || (i = this.pos) <= 0) {
            return;
        }
        videoView.seekTo(i);
        videoView.start();
    }
}
