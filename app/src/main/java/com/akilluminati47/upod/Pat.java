package com.akilluminati47.upod;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.view.View;
import android.widget.ImageView;

public final class Pat {
    public static int applied = -1;

    // One picture per theme, in the order of the Theme setting.
    private static final int[] BG = {
        R.drawable.pat_bg, R.drawable.pat_bg2, R.drawable.pat_bg3, R.drawable.pat_bg4,
        R.drawable.pat_bg5, R.drawable.pat_bg6, R.drawable.pat_bg7, R.drawable.pat_bg8,
    };
    private static final int[] GLOW = {
        R.drawable.pat_glow, R.drawable.pat_glow2, R.drawable.pat_glow3, R.drawable.pat_glow4,
        R.drawable.pat_glow5, R.drawable.pat_glow6, R.drawable.pat_glow7, R.drawable.pat_glow8,
    };
    private static final int[] LINES = {
        R.drawable.pat_lines, R.drawable.pat_lines2, R.drawable.pat_lines3, R.drawable.pat_lines4,
        R.drawable.pat_lines5, R.drawable.pat_lines6, R.drawable.pat_lines7, R.drawable.pat_lines8,
    };

    private static void art(Activity activity, int id, int picture) {
        ((ImageView) activity.findViewById(id)).setImageResource(picture);
    }

    public static String label(Context context) {
        return "Theme: " + nm(mode(context));
    }

    public static int lite(int i) {
        int iRed = Color.red(i);
        int i2 = (((255 - iRed) * 3) / 10) + iRed;
        int iGreen = Color.green(i);
        int i3 = (((255 - iGreen) * 3) / 10) + iGreen;
        int iBlue = Color.blue(i);
        return Color.rgb(i2, i3, (((255 - iBlue) * 3) / 10) + iBlue);
    }

    public static int mode(Context context) {
        SharedPreferences sharedPreferences = context.getSharedPreferences("uPodSettings", 0);
        int i = sharedPreferences.getInt("circuitMode", -1);
        return i >= 0 ? i : sharedPreferences.getBoolean("circuit", false) ? 1 : 0;
    }

    public static String nm(int i) {
        return i == 1 ? "Metal" : i == 2 ? "Core" : i == 3 ? "Synthwave" : i == 4 ? "Tron" : i == 5 ? "Rain" : i == 6 ? "Vinyl" : i == 7 ? "Wood" : i == 8 ? "Carbon" : "Off";
    }

    public static boolean on(Context context) {
        return mode(context) != 0;
    }

    private static void paint(Activity activity, int id, int i) {
        ImageView imageViewView = activity.findViewById(id);
        if (imageViewView != null) {
            imageViewView.setColorFilter(i, PorterDuff.Mode.SRC_IN);
        }
    }

    public static void show(Activity activity) {
        try {
            int iMode = mode(activity);
            View viewGroup = activity.findViewById(R.id.patGroup);
            if (viewGroup != null) {
                viewGroup.setVisibility(iMode != 0 ? 0 : 8);
                if (iMode != 0 && applied != iMode) {
                    applied = iMode;
                    art(activity, R.id.patBg, BG[iMode - 1]);
                    art(activity, R.id.patGlow, GLOW[iMode - 1]);
                    art(activity, R.id.patLines, LINES[iMode - 1]);
                }
            }
        } catch (Throwable th) {
        }
    }

    public static void tint(Activity activity, int i) {
        try {
            show(activity);
            int iLite = (-16777216) | i;
            paint(activity, R.id.patGlow, iLite);
            int iMode = mode(activity);
            if (iMode != 2) {
                iLite = iMode == 5 ? -2299659 : lite(iLite);
            }
            paint(activity, R.id.patLines, iLite);
        } catch (Throwable th) {
        }
    }

    public static void toggle(Activity activity) {
        int iMode = mode(activity) + 1;
        if (iMode >= 9) {
            iMode = 0;
        }
        activity.getSharedPreferences("uPodSettings", 0).edit().putInt("circuitMode", iMode).apply();
        show(activity);
    }
}
