package com.akilluminati47.upod;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

public final class Bat extends BroadcastReceiver {
    public static Activity act;
    public static Bat inst = new Bat();
    public static Intent last;
    private static final int[] CLASSIC = {
        R.drawable.batt_c1, R.drawable.batt_c2, R.drawable.batt_c3, R.drawable.batt_c4, R.drawable.batt_c5,
        R.drawable.batt_c6, R.drawable.batt_c7, R.drawable.batt_c8, R.drawable.batt_c9, R.drawable.batt_c10,
        R.drawable.batt_c11, R.drawable.batt_c12, R.drawable.batt_c13, R.drawable.batt_c14, R.drawable.batt_c15,
        R.drawable.batt_c16, R.drawable.batt_c17, R.drawable.batt_c18, R.drawable.batt_c19, R.drawable.batt_c20,
    };

    public static void apply(Activity activity, Intent intent) {
        if (intent != null) {
            try {
                last = intent;
                if (activity instanceof MainActivity && ((MainActivity) activity).pod != null) {
                    ((MainActivity) activity).pod.refresh();
                }
                int iPct = pct(intent);
                int iMode = mode(activity);
                View viewVw = activity.findViewById(R.id.batteryBox);
                if (viewVw != null) {
                    if (iMode == 0) {
                        viewVw.setVisibility(8);
                        pad(activity, 12);
                        return;
                    }
                    if (iPct >= 0) {
                        viewVw.setVisibility(0);
                        pad(activity, 34);
                        View viewVw2 = activity.findViewById(R.id.batteryIcon);
                        if (viewVw2 != null) {
                            if (iMode == 3) {
                                viewVw2.setVisibility(8);
                            } else {
                                viewVw2.setVisibility(0);
                                img((ImageView) viewVw2, iMode == 1 ? omni(iPct) : cls(iPct));
                            }
                        }
                        View viewVw3 = activity.findViewById(R.id.batteryText);
                        if (viewVw3 != null) {
                            if (iMode != 3 && iMode != 4) {
                                viewVw3.setVisibility(8);
                                return;
                            }
                            viewVw3.setVisibility(0);
                            TextView textView = (TextView) viewVw3;
                            textView.setText(iPct + "%");
                            textView.setTextColor(col(iPct));
                        }
                    }
                }
            } catch (Throwable th) {
            }
        }
    }

    private static int cls(int i) {
        int i2 = (i + 4) / 5;
        if (i2 <= 0) {
            i2 = 1;
        }
        if (i2 > 20) {
            i2 = 20;
        }
        return CLASSIC[i2 - 1];
    }

    private static int col(int i) {
        if (i >= 75) {
            return -11740828;
        }
        if (i >= 40) {
            return -13312;
        }
        return i >= 16 ? -27392 : -50384;
    }

    private static void img(ImageView imageView, int picture) {
        imageView.setImageResource(picture);
    }

    public static String label(Context context) {
        int iMode = mode(context);
        StringBuilder sb = new StringBuilder();
        sb.append("Battery: ");
        sb.append(iMode == 1 ? "Omnitrix" : iMode == 2 ? "Classic" : iMode == 3 ? "Percent" : iMode == 4 ? "Classic + %" : "Off");
        return sb.toString();
    }

    public static int mode(Context context) {
        return context.getSharedPreferences("uPodSettings", 0).getInt("batteryMode", 0);
    }

    private static int omni(int i) {
        return i >= 75 ? R.drawable.batt_g : i >= 40 ? R.drawable.batt_y : i >= 16 ? R.drawable.batt_o : R.drawable.batt_r;
    }

    private static void pad(Activity activity, int i) {
        View viewVw = activity.findViewById(R.id.screenTitle);
        if (viewVw != null) {
            int i2 = (int) (activity.getResources().getDisplayMetrics().density * i);
            ((TextView) viewVw).setPadding(i2, 0, i2, 0);
        }
    }

    private static int pct(Intent intent) {
        int intExtra = intent.getIntExtra("level", -1);
        int intExtra2 = intent.getIntExtra("scale", 100);
        if (intExtra < 0 || intExtra2 <= 0) {
            return -1;
        }
        return (intExtra * 100) / intExtra2;
    }

    public static void refresh(Activity activity) {
        try {
            Intent intentRegisterReceiver = last;
            if (intentRegisterReceiver == null) {
                intentRegisterReceiver = activity.registerReceiver(null, new IntentFilter("android.intent.action.BATTERY_CHANGED"));
            }
            if (intentRegisterReceiver != null) {
                apply(activity, intentRegisterReceiver);
            }
        } catch (Throwable th) {
        }
    }

    public static void start(Activity activity) {
        try {
            act = activity;
            Intent intentRegisterReceiver = activity.registerReceiver(inst, new IntentFilter("android.intent.action.BATTERY_CHANGED"));
            if (intentRegisterReceiver != null) {
                apply(activity, intentRegisterReceiver);
            }
        } catch (Throwable th) {
        }
    }

    public static void stop(Activity activity) {
        try {
            activity.unregisterReceiver(inst);
        } catch (Throwable th) {
        }
    }

    public static void toggle(Activity activity) {
        int iMode = mode(activity) + 1;
        if (iMode >= 5) {
            iMode = 0;
        }
        activity.getSharedPreferences("uPodSettings", 0).edit().putInt("batteryMode", iMode).apply();
        refresh(activity);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        try {
            Activity activity = act;
            if (activity != null) {
                apply(activity, intent);
            }
        } catch (Throwable th) {
        }
    }
}
