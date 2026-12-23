package com.akilluminati47.upod;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.style.LineBackgroundSpan;

public final class RowSpan implements LineBackgroundSpan {
    private final boolean chev;
    private final boolean sel;

    public RowSpan(boolean z, boolean z2) {
        this.sel = z;
        this.chev = z2;
    }

    @Override
    public void drawBackground(Canvas canvas, Paint paint, int i, int i2, int i3, int i4, int i5, CharSequence charSequence, int i6, int i7, int i8) {
        float f4;
        float f = i;
        float f2 = i3;
        float f3 = i2;
        float f42 = i5;
        if (i7 < charSequence.length()) {
            f4 = f42;
        } else {
            f4 = f42 + Skin.xtra;
        }
        float f5 = Skin.xtra / 2.0f;
        Skin.drawRow(canvas, f, f2 - f5, f3, f4 - f5, this.sel, this.chev);
    }
}
