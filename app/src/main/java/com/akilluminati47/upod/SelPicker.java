package com.akilluminati47.upod;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

public final class SelPicker implements SeekBar.OnSeekBarChangeListener, DialogInterface.OnClickListener {
    private MainActivity act;
    private View prev;
    private SeekBar sb;
    private SeekBar sg;
    private SeekBar sr;

    private int col() {
        return Color.rgb(this.sr.getProgress(), this.sg.getProgress(), this.sb.getProgress());
    }

    private static SeekBar row(Context context, LinearLayout linearLayout, String str, int i, SeekBar.OnSeekBarChangeListener onSeekBarChangeListener) {
        TextView textView = new TextView(context);
        textView.setText(str);
        linearLayout.addView(textView);
        SeekBar seekBar = new SeekBar(context);
        seekBar.setMax(255);
        seekBar.setProgress(i);
        seekBar.setOnSeekBarChangeListener(onSeekBarChangeListener);
        linearLayout.addView(seekBar);
        return seekBar;
    }

    public static void show(MainActivity mainActivity) {
        SelPicker selPicker = new SelPicker();
        selPicker.act = mainActivity;
        int i = mainActivity.getSharedPreferences("uPodSettings", 0).getInt("selRgb", -12942114);
        LinearLayout linearLayout = new LinearLayout(mainActivity);
        linearLayout.setOrientation(1);
        linearLayout.setPadding(60, 40, 60, 20);
        View view = new View(mainActivity);
        selPicker.prev = view;
        linearLayout.addView(view, new LinearLayout.LayoutParams(-1, 120));
        selPicker.sr = row(mainActivity, linearLayout, "Red", Color.red(i), selPicker);
        selPicker.sg = row(mainActivity, linearLayout, "Green", Color.green(i), selPicker);
        selPicker.sb = row(mainActivity, linearLayout, "Blue", Color.blue(i), selPicker);
        selPicker.upd();
        new AlertDialog.Builder(mainActivity).setTitle("Selector Color").setView(linearLayout).setPositiveButton("Apply", selPicker).setNegativeButton("Cancel", (DialogInterface.OnClickListener) null).show();
    }

    private void upd() {
        if (this.sb == null) {
            return;
        }
        int iCol = col();
        this.prev.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{Skin.top(iCol), Skin.bot(iCol)}));
    }

    @Override
    public void onClick(DialogInterface dialogInterface, int i) {
        int iCol = col();
        MainActivity mainActivity = this.act;
        SharedPreferences.Editor editorEdit = mainActivity.getSharedPreferences("uPodSettings", 0).edit();
        editorEdit.putInt("selRgb", iCol);
        editorEdit.apply();
        mainActivity.selRefresh();
    }

    @Override
    public void onProgressChanged(SeekBar seekBar, int i, boolean z) {
        upd();
    }

    @Override
    public void onStartTrackingTouch(SeekBar seekBar) {
    }

    @Override
    public void onStopTrackingTouch(SeekBar seekBar) {
    }
}
