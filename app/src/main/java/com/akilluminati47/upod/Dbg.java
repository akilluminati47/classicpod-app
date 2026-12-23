package com.akilluminati47.upod;

import android.app.NotificationManager;
import android.content.Context;
import androidx.core.view.PointerIconCompat;

public final class Dbg {
    public static void err(Context context, int i, int i2) {
        log(context, "PLAYER ERROR what=" + i + " extra=" + i2);
    }

    public static void fg(Context context, Throwable th) {
        log(context, "startForeground FAILED: " + th.getClass().getSimpleName());
    }

    public static void focus(Context context, int i) {
        log(context, "audio focus " + i);
    }

    public static void log(Context context, String str) {
        try {
            ((NotificationManager) context.getSystemService(NotificationManager.class)).cancel(PointerIconCompat.TYPE_HELP);
        } catch (Throwable th) {
        }
    }
}
