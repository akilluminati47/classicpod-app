package com.akilluminati47.upod;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.AudioManager;

/** Runs an action when sound is about to jump to the speaker, such as when headphones are unplugged. */
final class Noisy extends BroadcastReceiver {
    private final Runnable action;

    Noisy(Runnable action) {
        this.action = action;
    }

    void start(Context context) {
        context.registerReceiver(this, new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY));
    }

    void stop(Context context) {
        context.unregisterReceiver(this);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        this.action.run();
    }
}
