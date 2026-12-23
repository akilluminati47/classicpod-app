package com.akilluminati47.upod;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.AssetManager;
import android.media.SoundPool;
import android.os.Build;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;

public final class Snd {
    static final int REPEAT_ALL = 0;
    static final int REPEAT_ONE = 1;
    static final int REPEAT_OFF = 2;
    private static int[] ids;
    private static long lastMs;
    private static SoundPool pool;

    private static void buzz(Context context, int i) {
        Vibrator vibrator;
        try {
            if (haptics(context) && (vibrator = (Vibrator) context.getSystemService("vibrator")) != null) {
                long j = i != 0 ? 22L : 12L;
                int i2 = Build.VERSION.SDK_INT;
                if (i2 >= 29) {
                    vibrator.vibrate(VibrationEffect.createPredefined(i != 0 ? 0 : 2));
                } else if (i2 >= 26) {
                    vibrator.vibrate(VibrationEffect.createOneShot(j, -1));
                } else {
                    vibrator.vibrate(j);
                }
            }
        } catch (Exception e) {
        }
    }

    public static void click(Context context) {
        go(context, 1);
    }

    public static void cycle(Context context) {
        SharedPreferences.Editor editorEdit = prefs(context).edit();
        editorEdit.putInt("sndStyle", (style(context) + 1) % 4);
        editorEdit.apply();
    }

    private static void ensure(Context context) {
        if (pool != null) {
            return;
        }
        SoundPool soundPool = new SoundPool(4, 3, 0);
        pool = soundPool;
        int[] iArr = new int[6];
        ids = iArr;
        try {
            AssetManager assets = context.getAssets();
            for (int i = 0; i < 3; i++) {
                int i2 = i + 1;
                int i3 = i * 2;
                iArr[i3] = soundPool.load(assets.openFd(name("tick", i2)), 1);
                iArr[i3 + 1] = soundPool.load(assets.openFd(name("click", i2)), 1);
            }
        } catch (Exception e) {
        }
    }

    private static void go(Context context, int i) {
        if (i == 0) {
            long jUptimeMillis = SystemClock.uptimeMillis();
            if (jUptimeMillis - lastMs < 30) {
                return;
            } else {
                lastMs = jUptimeMillis;
            }
        }
        buzz(context, i);
        int iStyle = style(context);
        if (iStyle <= 0 || iStyle > 3) {
            return;
        }
        try {
            ensure(context);
            pool.play(ids[((iStyle - 1) * 2) + i], 1.0f, 1.0f, 1, 0, 1.0f);
        } catch (Exception e) {
        }
    }

    public static boolean haptics(Context context) {
        return prefs(context).getBoolean("haptics", true);
    }

    public static String hlabel(Context context) {
        return haptics(context) ? "Haptics: On" : "Haptics: Off";
    }

    public static String label(Context context) {
        int iStyle = style(context);
        return iStyle == 1 ? "Sound: Classic" : iStyle == 2 ? "Sound: Soft" : iStyle == 3 ? "Sound: Mechanical" : "Sound: Off";
    }

    private static String name(String str, int i) {
        return str + i + ".wav";
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("uPodSettings", 0);
    }

    /** What happens when a song ends: REPEAT_ALL, REPEAT_ONE or REPEAT_OFF. */
    static int repeat(Context context) {
        return prefs(context).getInt("repeat", REPEAT_ALL);
    }

    static String repeatLabel(Context context) {
        int repeat = repeat(context);
        return "Repeat: " + (repeat == REPEAT_ONE ? "One" : repeat == REPEAT_OFF ? "Off" : "All");
    }

    static void nextRepeat(Context context) {
        prefs(context).edit().putInt("repeat", (repeat(context) + 1) % 3).apply();
    }

    public static void selCycle(Context context) {
        SharedPreferences sharedPreferencesPrefs = prefs(context);
        int i = (sharedPreferencesPrefs.getInt("selColor", 0) + 1) % 7;
        SharedPreferences.Editor editorEdit = sharedPreferencesPrefs.edit();
        editorEdit.putInt("selColor", i);
        editorEdit.apply();
    }

    public static String selLabel(Context context) {
        int i = prefs(context).getInt("selColor", 0);
        String[] strArrSplit = "Blue,Red,Green,Orange,Purple,Pink,Graphite".split(",");
        if (i < 0 || i >= strArrSplit.length) {
            i = 0;
        }
        return "Selector: " + strArrSplit[i];
    }

    public static boolean shuffle(Context context) {
        return prefs(context).getBoolean("shuffle", false);
    }

    public static String slabel(Context context) {
        return shuffle(context) ? "Shuffle: On" : "Shuffle: Off";
    }

    public static int style(Context context) {
        return prefs(context).getInt("sndStyle", 1);
    }

    public static void tick(Context context) {
        go(context, 0);
    }

    public static void toggleHaptics(Context context) {
        SharedPreferences.Editor editorEdit = prefs(context).edit();
        editorEdit.putBoolean("haptics", !haptics(context));
        editorEdit.apply();
    }

    public static void toggleShuffle(Context context) {
        SharedPreferences.Editor editorEdit = prefs(context).edit();
        editorEdit.putBoolean("shuffle", !shuffle(context));
        editorEdit.apply();
    }
}
