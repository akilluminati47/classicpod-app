package com.akilluminati47.upod;

import android.content.Context;
import android.util.AttributeSet;
import androidx.appcompat.widget.AppCompatTextView;

/**
 * The menu list of the uPod look. Long lists only put the rows near the selected one in the view, so this keeps
 * the scroll bar in step with the whole list.
 */
public final class MenuText extends AppCompatTextView {
    private int first;
    private int shown = 1;
    private int total = 1;

    public MenuText(Context context, AttributeSet attributes) {
        super(context, attributes);
    }

    void part(int first, int shown, int total) {
        this.first = first;
        this.shown = Math.max(1, shown);
        this.total = Math.max(1, total);
    }

    @Override
    protected int computeVerticalScrollRange() {
        return (int) ((long) super.computeVerticalScrollRange() * this.total / this.shown);
    }

    @Override
    protected int computeVerticalScrollOffset() {
        return super.computeVerticalScrollOffset() + (int) ((long) super.computeVerticalScrollRange() * this.first / this.shown);
    }
}
