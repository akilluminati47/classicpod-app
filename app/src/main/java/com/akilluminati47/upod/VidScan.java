package com.akilluminati47.upod;

import android.net.Uri;
import java.util.ArrayList;

public final class VidScan implements Runnable {
    private final MainActivity act;
    private final String uri;

    public VidScan(MainActivity mainActivity, String str) {
        this.act = mainActivity;
        this.uri = str;
    }

    public static void start(MainActivity mainActivity) {
        try {
            String string = mainActivity.getSharedPreferences("uPodSettings", 0).getString("videoFolderUri", null);
            if (string != null) {
                new Thread(new VidScan(mainActivity, string)).start();
            }
        } catch (Throwable th) {
        }
    }

    @Override
    public void run() {
        try {
            MainActivity mainActivity = this.act;
            ArrayList arrayListScan = VideoStore.scan(mainActivity, Uri.parse(this.uri));
            if (this.uri.equals(mainActivity.getSharedPreferences("uPodSettings", 0).getString("videoFolderUri", null))) {
                mainActivity.runOnUiThread(new VidApply(mainActivity, arrayListScan));
            }
        } catch (Throwable th) {
        }
    }
}
