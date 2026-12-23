package com.akilluminati47.upod;

import android.media.session.MediaSession;

public final class Sess extends MediaSession.Callback {
    private MusicPlaybackService svc;

    public Sess(MusicPlaybackService musicPlaybackService) {
        this.svc = musicPlaybackService;
    }

    @Override
    public void onPause() {
        this.svc.pausePlayback();
    }

    @Override
    public void onPlay() {
        this.svc.resumePlayback();
    }

    @Override
    public void onSeekTo(long j) {
        this.svc.seekTo((int) j);
    }

    @Override
    public void onSkipToNext() {
        this.svc.playNext();
    }

    @Override
    public void onSkipToPrevious() {
        this.svc.playPrevious();
    }

    @Override
    public void onStop() {
        this.svc.pausePlayback();
    }
}
