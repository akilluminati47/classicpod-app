package com.akilluminati47.upod;

import android.widget.TextView;
import java.util.List;

public final class Ovr implements Runnable {
    public static int idx;
    public static Ovr inst = new Ovr();
    public static List lst;
    public static TextView tv;

    @Override
    public void run() {
        try {
            TextView textView = tv;
            List list = lst;
            if (textView != null && list != null) {
                Skin.scroll2(textView, list, idx);
            }
        } catch (Throwable th) {
        }
    }
}
