package com.akilluminati47.upod;

import android.content.Context;
import android.media.AudioManager;

public final class Foc implements AudioManager.OnAudioFocusChangeListener {
    private static Foc inst;
    public static boolean keep;
    public static boolean vis;
    private boolean resume;
    private MusicPlaybackService svc;

    public static void abandon(Context context) {
        AudioManager audioManager;
        try {
            Foc foc = inst;
            if (foc != null && (audioManager = (AudioManager) context.getSystemService("audio")) != null) {
                audioManager.abandonAudioFocus(foc);
            }
        } catch (Exception e) {
        }
    }

    public static void request(MusicPlaybackService musicPlaybackService) {
        try {
            Foc foc = inst;
            if (foc == null) {
                foc = new Foc();
                inst = foc;
            }
            foc.svc = musicPlaybackService;
            AudioManager audioManager = (AudioManager) musicPlaybackService.getSystemService("audio");
            if (audioManager != null) {
                audioManager.requestAudioFocus(foc, 3, 1);
            }
        } catch (Exception e) {
        }
    }

    public static void ui(MainActivity mainActivity, boolean z) {
        vis = z;
        MusicPlaybackService musicPlaybackService = mainActivity.musicService;
        if (musicPlaybackService != null) {
            musicPlaybackService.onUiVisible(z);
        }
    }

    /** Stops a finished phone call or alert from restarting the music. */
    static void forgetResume() {
        if (inst != null) {
            inst.resume = false;
        }
    }

    public void handle(int i) {
        MusicPlaybackService musicPlaybackService = this.svc;
        if (musicPlaybackService == null) {
            return;
        }
        Dbg.focus(musicPlaybackService, i);
        if (i == 1) {
            if (this.resume) {
                this.resume = false;
                musicPlaybackService.resumePlayback();
                return;
            }
            return;
        }
        if (i == -1) {
            this.resume = false;
            if (musicPlaybackService.isPlaying() || musicPlaybackService.isStarting()) {
                musicPlaybackService.pausePlayback();
                return;
            }
            return;
        }
        if (i == -2 && (musicPlaybackService.isPlaying() || musicPlaybackService.isStarting())) {
            this.resume = true;
            keep = true;
            musicPlaybackService.pausePlayback();
            keep = false;
        }
    }

    @Override
    public void onAudioFocusChange(int i) {
        try {
            handle(i);
        } catch (Throwable th) {
        }
    }
}
