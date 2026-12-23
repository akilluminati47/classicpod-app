package com.akilluminati47.upod;

import android.app.Notification;
import android.app.NotificationManager;
import android.content.Context;
import androidx.core.view.PointerIconCompat;
import androidx.vectordrawable.graphics.drawable.PathInterpolatorCompat;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.Thread;

public final class Crash implements Thread.UncaughtExceptionHandler {
    private Context ctx;
    private Thread.UncaughtExceptionHandler prev;

    public static void install(Context context) {
        try {
            Context applicationContext = context.getApplicationContext();
            Thread.UncaughtExceptionHandler defaultUncaughtExceptionHandler = Thread.getDefaultUncaughtExceptionHandler();
            if (defaultUncaughtExceptionHandler instanceof Crash) {
                return;
            }
            Crash crash = new Crash();
            crash.ctx = applicationContext;
            crash.prev = defaultUncaughtExceptionHandler;
            Thread.setDefaultUncaughtExceptionHandler(crash);
        } catch (Throwable th) {
        }
    }

    @Override
    public void uncaughtException(Thread thread, Throwable th) {
        try {
            StringWriter stringWriter = new StringWriter();
            PrintWriter printWriter = new PrintWriter(stringWriter);
            th.printStackTrace(printWriter);
            printWriter.flush();
            String string = stringWriter.toString();
            if (string.length() > 3000) {
                string = string.substring(0, PathInterpolatorCompat.MAX_NUM_POINTS);
            }
            Context context = this.ctx;
            Notification.Builder builder = new Notification.Builder(context, MusicPlaybackService.CHANNEL_ID);
            builder.setSmallIcon(android.R.drawable.ic_media_play);
            builder.setContentTitle("uPod crashed - pull down to read");
            builder.setContentText(string);
            Notification.BigTextStyle bigTextStyle = new Notification.BigTextStyle();
            bigTextStyle.bigText(string);
            builder.setStyle(bigTextStyle);
            ((NotificationManager) context.getSystemService(NotificationManager.class)).notify(PointerIconCompat.TYPE_HAND, builder.build());
        } catch (Throwable th2) {
        }
        Thread.UncaughtExceptionHandler uncaughtExceptionHandler = this.prev;
        if (uncaughtExceptionHandler != null) {
            uncaughtExceptionHandler.uncaughtException(thread, th);
        }
    }
}
