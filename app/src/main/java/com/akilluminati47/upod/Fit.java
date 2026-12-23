package com.akilluminati47.upod;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.PowerManager;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import androidx.core.app.NotificationManagerCompat;

public final class Fit implements View.OnLayoutChangeListener, View.OnTouchListener, Runnable {
    private static final int REQUEST_NOTIFICATIONS = 101;
    private static final int SIDE_BY_SIDE_MIN_WIDTH = 540;
    private static Fit cur = null;
    public static int pend = -1;
    private MainActivity act;
    private int lastWidth;
    private int lastHeight;
    private int phase;

    public Fit(MainActivity mainActivity) {
        this.act = mainActivity;
    }

    public static void askBatt(Activity activity) {
        try {
            SharedPreferences sharedPreferences = activity.getSharedPreferences("uPodSettings", 0);
            if (sharedPreferences.getBoolean("battAsked", false)) {
                return;
            }
            SharedPreferences.Editor editorEdit = sharedPreferences.edit();
            editorEdit.putBoolean("battAsked", true);
            editorEdit.apply();
            PowerManager powerManager = (PowerManager) activity.getSystemService("power");
            String packageName = activity.getPackageName();
            if (powerManager.isIgnoringBatteryOptimizations(packageName)) {
                return;
            }
            Intent intent = new Intent("android.settings.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS");
            intent.setData(Uri.parse("package:".concat(packageName)));
            activity.startActivity(intent);
        } catch (Throwable th) {
        }
    }

    public static void askNotif(Activity activity) {
        try {
            if (Build.VERSION.SDK_INT >= 33 && activity.checkSelfPermission("android.permission.POST_NOTIFICATIONS") != 0) {
                activity.requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, REQUEST_NOTIFICATIONS);
            }
        } catch (Exception e) {
        }
    }

    public static void attach(MainActivity mainActivity) {
        View viewFindViewById = mainActivity.findViewById(R.id.mainBackground);
        if (viewFindViewById != null) {
            Fit fit = new Fit(mainActivity);
            viewFindViewById.addOnLayoutChangeListener(fit);
            cur = fit;
            askNotif(mainActivity);
            View viewFindViewById2 = mainActivity.findViewById(R.id.npProgress);
            if (viewFindViewById2 != null) {
                viewFindViewById2.setOnTouchListener(fit);
            }
        }
    }

    /** Places the screen and the wheel for the space there is, in dp measured from the real view size. */
    private void go(int width, int height) {
        if (this.lastWidth == width && this.lastHeight == height) {
            return;
        }
        this.lastWidth = width;
        this.lastHeight = height;
        if (this.act.pod != null) {
            this.act.pod.layout(width, height);
            this.act.selRefresh();
            return;
        }
        float density = this.act.getResources().getDisplayMetrics().density;
        int w = (int) (width / density);
        int h = (int) (height / density);
        if (w > h && w >= SIDE_BY_SIDE_MIN_WIDTH) {
            sideBySide(w, h);
        } else {
            stacked(h);
        }
        this.act.selRefresh();
    }

    /** Upright: screen on top, wheel below. Shorter phones lose the gap first, then some screen height. */
    private void stacked(int h) {
        int missing = 862 - h;
        int screen = 330;
        int gap = 174;
        if (missing > 124) {
            gap = 50;
            screen = Math.max(240, 330 - (missing - 124));
        } else if (missing > 0) {
            gap = 174 - missing;
        }
        arrange(LinearLayout.VERTICAL, Gravity.CENTER_HORIZONTAL | Gravity.TOP, 24, 34, 24);
        place(R.id.screenBezel, ViewGroup.LayoutParams.MATCH_PARENT, 0.0f, 0, 0);
        place(R.id.controls, ViewGroup.LayoutParams.MATCH_PARENT, 0.0f, 0, 0);
        place(R.id.wheelContainer, px(240), 0.0f, 0, gap);
        setScreenHeight(screen);
    }

    /** Sideways: screen on the left, wheel on the right. */
    private void sideBySide(int w, int h) {
        // Wide phones have a camera cutout at one end, so keep further in.
        arrange(LinearLayout.HORIZONTAL, Gravity.CENTER_VERTICAL, w >= 700 ? 40 : 16, 0, 0);
        place(R.id.screenBezel, 0, 1.0f, 0, 0);
        place(R.id.controls, px(240), 0.0f, 24, 0);
        place(R.id.wheelContainer, px(240), 0.0f, 0, 0);
        setScreenHeight(Math.max(120, Math.min(420, h - 48)));
    }

    private int px(int dp) {
        return (int) (dp * this.act.getResources().getDisplayMetrics().density);
    }

    private void arrange(int orientation, int gravity, int side, int top, int bottom) {
        LinearLayout deck = this.act.findViewById(R.id.deck);
        deck.setOrientation(orientation);
        deck.setGravity(gravity);
        deck.setPaddingRelative(px(side), px(top), px(side), px(bottom));
    }

    private void place(int id, int width, float weight, int start, int top) {
        View view = this.act.findViewById(id);
        LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) view.getLayoutParams();
        params.width = width;
        params.weight = weight;
        params.setMarginStart(px(start));
        params.topMargin = px(top);
        view.setLayoutParams(params);
    }

    private void setScreenHeight(int dp) {
        View panel = this.act.findViewById(R.id.screenPanel);
        ViewGroup.LayoutParams params = panel.getLayoutParams();
        params.height = px(dp);
        panel.setLayoutParams(params);
    }

    public static void seek(MainActivity mainActivity, int i) {
        int iDurationMs;
        MusicPlaybackService musicPlaybackService = mainActivity.musicService;
        if (musicPlaybackService != null && (iDurationMs = musicPlaybackService.durationMs()) > 0) {
            int iPositionMs = pend;
            if (iPositionMs < 0) {
                iPositionMs = musicPlaybackService.positionMs();
            }
            int i2 = iPositionMs + i;
            int i3 = iDurationMs + NotificationManagerCompat.IMPORTANCE_UNSPECIFIED;
            if (i3 < 0) {
                i3 = 0;
            }
            if (i2 > i3) {
                i2 = i3;
            }
            if (i2 < 0) {
                i2 = 0;
            }
            pend = i2;
            Snd.tick(mainActivity);
            mainActivity.refreshProgress();
            Fit fit = cur;
            if (fit == null) {
                return;
            }
            Handler handler = mainActivity.handler;
            fit.phase = 0;
            handler.removeCallbacks(fit);
            handler.postDelayed(fit, 150L);
        }
    }

    @Override
    public void onLayoutChange(View view, int i, int i2, int i3, int i4, int i5, int i6, int i7, int i8) {
        go(i3 - i, i4 - i2);
    }

    @Override
    public boolean onTouch(View view, MotionEvent motionEvent) {
        return true;
    }

    @Override
    public void run() {
        MainActivity mainActivity = this.act;
        if (this.phase != 0) {
            pend = -1;
            this.phase = 0;
            return;
        }
        int i = pend;
        if (i < 0) {
            return;
        }
        MusicPlaybackService musicPlaybackService = mainActivity.musicService;
        if (musicPlaybackService != null) {
            musicPlaybackService.seekTo(i);
        }
        this.phase = 1;
        mainActivity.handler.postDelayed(this, 450L);
    }
}
