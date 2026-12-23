package com.akilluminati47.upod;

import java.util.ArrayList;

public final class VidApply implements Runnable {
    private final MainActivity act;
    private final ArrayList list;

    public VidApply(MainActivity mainActivity, ArrayList arrayList) {
        this.act = mainActivity;
        this.list = arrayList;
    }

    @Override
    public void run() {
        try {
            this.act.vidApply(this.list);
        } catch (Throwable th) {
        }
    }
}
