package com.akilluminati47.upod;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.text.Layout;
import android.text.SpannableStringBuilder;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;
import androidx.core.graphics.ColorUtils;
import androidx.core.view.ViewCompat;
import java.util.List;

public final class Skin {
    public static int bot;
    public static boolean chevS;
    public static String menuS;
    public static TextView ov;
    public static int selStart;
    public static int top;
    public static TextView tv;
    public static float xtra;

    public static int bot(int i) {
        return ColorUtils.blendARGB(i, ViewCompat.MEASURED_STATE_MASK, 0.25f);
    }

    public static CharSequence build(Context context, List list, int i, String str) {
        int i2 = i;
        pick(context);
        SpannableStringBuilder spannableStringBuilder = new SpannableStringBuilder();
        boolean zContains = "|Main|Music|Playlists|Artists|Albums|Genres|".contains("|" + str + "|");
        chevS = zContains;
        menuS = str;
        float paddingLeft = 0.0f;
        TextPaint paint = null;
        TextView textView = tv;
        if (textView != null) {
            xtra = textView.getLineSpacingExtra();
            int width = textView.getWidth();
            if (width > 0) {
                paint = textView.getPaint();
                paddingLeft = (((width - textView.getPaddingLeft()) - textView.getPaddingRight()) - paint.measureText("   ")) - ((zContains ? 1.5f : 0.6f) * textView.getTextSize());
            }
        }
        int size = list.size();
        int i22 = 0;
        while (i22 < size) {
            if (i22 > 0) {
                spannableStringBuilder.append((CharSequence) "\n");
            }
            int length = spannableStringBuilder.length();
            spannableStringBuilder.append((CharSequence) "   ");
            CharSequence charSequenceEllipsize = (CharSequence) list.get(i22);
            boolean z = false;
            if (i22 == i2) {
                z = true;
                selStart = length;
            }
            if (paint != null && Math.abs(i22 - i2) <= 14) {
                charSequenceEllipsize = TextUtils.ellipsize(charSequenceEllipsize, paint, paddingLeft, TextUtils.TruncateAt.END);
            }
            spannableStringBuilder.append(charSequenceEllipsize);
            int length2 = spannableStringBuilder.length();
            if (z || zContains) {
                spannableStringBuilder.setSpan(new RowSpan(z, zContains), length, length2, 33);
                if (z) {
                    spannableStringBuilder.setSpan(new ForegroundColorSpan(-1), length, length2, 33);
                }
            }
            i22++;
            i2 = i;
        }
        return spannableStringBuilder;
    }

    public static void drawRow(Canvas canvas, float f, float f2, float f3, float f4, boolean z, boolean z2) {
        Canvas canvas2;
        float f22;
        float f32;
        float f42;
        if (!z) {
            canvas2 = canvas;
            f22 = f2;
            f32 = f3;
            f42 = f4;
        } else {
            Paint paint = new Paint();
            paint.setShader(grad(f2, f4));
            canvas2 = canvas;
            f22 = f2;
            f32 = f3;
            f42 = f4;
            canvas2.drawRect(f, f22, f32, f42, paint);
        }
        if (z2) {
            Paint paint2 = new Paint();
            paint2.setAntiAlias(true);
            paint2.setStyle(Paint.Style.STROKE);
            paint2.setStrokeCap(Paint.Cap.ROUND);
            float f5 = f42 - f22;
            paint2.setStrokeWidth(0.07f * f5);
            paint2.setColor(z ? -1 : -12303292);
            Path path = new Path();
            float f6 = f32 - (f5 * 0.5f);
            float f7 = (f22 + f42) * 0.5f;
            float f8 = 0.22f * f5;
            float f9 = 0.14f * f5;
            float f10 = f6 - f9;
            path.moveTo(f10, f7 - f8);
            path.lineTo(f6 + f9, f7);
            path.lineTo(f10, f7 + f8);
            canvas2.drawPath(path, paint2);
        }
    }

    public static Shader grad(float f, float f2) {
        return new LinearGradient(0.0f, f, 0.0f, f2, top, bot, Shader.TileMode.CLAMP);
    }

    public static void hideOv() {
        TextView textView = ov;
        if (textView != null) {
            textView.setVisibility(8);
        }
    }

    public static void overlay(TextView textView, CharSequence charSequence, int i, int i2) {
        if (!"VideoPlay".equals(menuS) && textView.getVisibility() == 0) {
            ViewGroup viewGroup = (ViewGroup) textView.getParent();
            TextView textView2 = ov;
            if (textView2 == null || textView2.getParent() != viewGroup) {
                textView2 = new TextView(textView.getContext());
                textView2.setSingleLine(true);
                textView2.setEllipsize(TextUtils.TruncateAt.MARQUEE);
                textView2.setMarqueeRepeatLimit(-1);
                textView2.setTextColor(-1);
                textView2.setGravity(51);
                ov = textView2;
                viewGroup.addView(textView2);
            }
            float textSize = textView.getTextSize();
            textView2.setTextSize(0, textSize);
            textView2.setTypeface(textView.getTypeface());
            int iMeasureText = ((int) textView.getPaint().measureText("   ")) + textView.getPaddingLeft();
            int width = textView.getWidth();
            int i3 = (int) (textSize * 1.5f);
            if (chevS) {
                width -= i3;
            }
            int i4 = (int) (0.3f * textSize);
            if (textView.getPaint().measureText(charSequence.toString()) > ((textView.getWidth() - iMeasureText) - textView.getPaddingRight()) - ((chevS ? 1.5f : 0.6f) * textSize)) {
                textView2.setPadding(iMeasureText, (int) (xtra / 2.0f), i4, 0);
                FrameLayout.LayoutParams layoutParams = new FrameLayout.LayoutParams(width, i2);
                layoutParams.topMargin = 0;
                textView2.setLayoutParams(layoutParams);
                textView2.setTranslationY(i - (xtra / 2.0f));
                textView2.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{top, bot}));
                if (!textView2.getText().toString().equals(charSequence.toString())) {
                    textView2.setText(charSequence);
                    textView2.setSelected(false);
                    textView2.setSelected(true);
                }
                textView2.setVisibility(0);
                return;
            }
            hideOv();
            return;
        }
        hideOv();
    }

    public static void pick(Context context) {
        int i = context.getSharedPreferences("uPodSettings", 0).getInt("selRgb", -12942114);
        top = top(i);
        bot = bot(i);
    }

    public static void scroll(TextView textView, List list, int i) {
        Layout layout = textView.getLayout();
        if (layout == null || textView.getText().length() == 0) {
            return;
        }
        int lineForOffset = layout.getLineForOffset(selStart);
        int lineTop = layout.getLineTop(lineForOffset);
        int lineBottom = layout.getLineBottom(lineForOffset) - lineTop;
        if (lineForOffset + 1 >= layout.getLineCount()) {
            lineBottom += (int) xtra;
        }
        int height = textView.getHeight();
        int paddingTop = textView.getPaddingTop();
        int height2 = ((layout.getHeight() + paddingTop) + textView.getPaddingBottom()) - height;
        if (height2 < 0) {
            height2 = 0;
        }
        int i2 = ((lineTop + paddingTop) + (lineBottom / 2)) - (height / 2);
        if (i2 < 0) {
            i2 = 0;
        }
        if (i2 > height2) {
            i2 = height2;
        }
        textView.scrollTo(0, i2);
        int i3 = (paddingTop + lineTop) - i2;
        if (i < 0 || i >= list.size()) {
            hideOv();
            return;
        }
        hideOv();
        Ovr.tv = textView;
        Ovr.lst = list;
        Ovr.idx = i;
        Ovr ovr = Ovr.inst;
        textView.removeCallbacks(ovr);
        textView.postDelayed(ovr, 140L);
    }

    public static void scroll2(TextView textView, List list, int i) {
        Layout layout = textView.getLayout();
        if (layout == null || textView.getText().length() == 0) {
            return;
        }
        int lineForOffset = layout.getLineForOffset(selStart);
        int lineTop = layout.getLineTop(lineForOffset);
        int lineBottom = layout.getLineBottom(lineForOffset) - lineTop;
        if (lineForOffset + 1 >= layout.getLineCount()) {
            lineBottom += (int) xtra;
        }
        int height = textView.getHeight();
        int paddingTop = textView.getPaddingTop();
        int height2 = ((layout.getHeight() + paddingTop) + textView.getPaddingBottom()) - height;
        if (height2 < 0) {
            height2 = 0;
        }
        int i2 = ((lineTop + paddingTop) + (lineBottom / 2)) - (height / 2);
        if (i2 < 0) {
            i2 = 0;
        }
        if (i2 > height2) {
            i2 = height2;
        }
        textView.scrollTo(0, i2);
        int i3 = (paddingTop + lineTop) - i2;
        if (i < 0 || i >= list.size()) {
            hideOv();
        } else {
            overlay(textView, (CharSequence) list.get(i), i3, lineBottom);
        }
    }

    public static void title(TextView textView, int i) {
        textView.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{ColorUtils.blendARGB(i, -1, 0.6f), ColorUtils.blendARGB(i, -1, 0.2f), ColorUtils.blendARGB(i, ViewCompat.MEASURED_STATE_MASK, 0.12f)}));
    }

    public static int top(int i) {
        return ColorUtils.blendARGB(i, -1, 0.3f);
    }
}
