package com.akilluminati47.upod;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

/** Small symbols drawn from shapes: playback marks and the icons of the touch models. */
final class PodIcons {
    private static final Path PATH = new Path();
    private static final RectF BOX = new RectF();

    private PodIcons() {
    }

    static void triangle(Canvas c, float x, float cy, float w, float h, Paint p) {
        PATH.rewind();
        PATH.moveTo(x, cy - h / 2.0f);
        PATH.lineTo(x + w, cy);
        PATH.lineTo(x, cy + h / 2.0f);
        PATH.close();
        c.drawPath(PATH, p);
    }

    /** A play arrow or two pause bars, centred, s tall. */
    static void state(Canvas c, boolean playing, float cx, float cy, float s, Paint p) {
        if (playing) {
            triangle(c, cx - s * 0.38f, cy, s * 0.85f, s, p);
        } else {
            c.drawRect(cx - s * 0.38f, cy - s / 2.0f, cx - s * 0.1f, cy + s / 2.0f, p);
            c.drawRect(cx + s * 0.1f, cy - s / 2.0f, cx + s * 0.38f, cy + s / 2.0f, p);
        }
    }

    static void playPause(Canvas c, float cx, float cy, float s, Paint p) {
        triangle(c, cx - s * 0.95f, cy, s * 0.85f, s, p);
        c.drawRect(cx + s * 0.2f, cy - s / 2.0f, cx + s * 0.42f, cy + s / 2.0f, p);
        c.drawRect(cx + s * 0.65f, cy - s / 2.0f, cx + s * 0.87f, cy + s / 2.0f, p);
    }

    /** Skip mark: dir 1 for next, -1 for previous. */
    static void skip(Canvas c, int dir, float cx, float cy, float s, Paint p) {
        c.save();
        c.scale(dir, 1.0f, cx, cy);
        triangle(c, cx - s * 0.9f, cy, s * 0.78f, s, p);
        triangle(c, cx - s * 0.12f, cy, s * 0.78f, s, p);
        c.drawRect(cx + s * 0.68f, cy - s / 2.0f, cx + s * 0.86f, cy + s / 2.0f, p);
        c.restore();
    }

    static void chevron(Canvas c, int dir, float cx, float cy, float h, float stroke, Paint p) {
        Paint.Style style = p.getStyle();
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(stroke);
        PATH.rewind();
        PATH.moveTo(cx - dir * h * 0.25f, cy - h / 2.0f);
        PATH.lineTo(cx + dir * h * 0.25f, cy);
        PATH.lineTo(cx - dir * h * 0.25f, cy + h / 2.0f);
        c.drawPath(PATH, p);
        p.setStyle(style);
    }

    /** A loop with two arrows, s tall, for repeating everything, or with a 1 inside for repeating one song. */
    static void repeat(Canvas c, float cx, float cy, float s, boolean one, Paint p) {
        Paint.Style style = p.getStyle();
        float r = s * 0.32f;
        float side = s * 0.66f;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(s * 0.15f);
        for (int dir = -1; dir <= 1; dir += 2) {
            c.save();
            c.scale(dir, dir, cx, cy);
            PATH.rewind();
            PATH.moveTo(cx - side, cy + s * 0.1f);
            PATH.lineTo(cx - side, cy);
            PATH.quadTo(cx - side, cy - r, cx - side + r, cy - r);
            PATH.lineTo(cx + side * 0.45f, cy - r);
            c.drawPath(PATH, p);
            c.restore();
        }
        p.setStyle(Paint.Style.FILL);
        for (int dir = -1; dir <= 1; dir += 2) {
            c.save();
            c.scale(dir, dir, cx, cy);
            triangle(c, cx + side * 0.4f, cy - r, s * 0.34f, s * 0.5f, p);
            c.restore();
        }
        if (one) {
            c.drawRect(cx - s * 0.06f, cy - s * 0.17f, cx + s * 0.07f, cy + s * 0.17f, p);
        }
        p.setStyle(style);
    }

    /** Two crossing arrows, s tall. */
    static void shuffle(Canvas c, float cx, float cy, float s, Paint p) {
        Paint.Style style = p.getStyle();
        float side = s * 0.68f;
        float rise = s * 0.3f;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(s * 0.15f);
        for (int dir = -1; dir <= 1; dir += 2) {
            PATH.rewind();
            PATH.moveTo(cx - side, cy - dir * rise);
            PATH.lineTo(cx - side * 0.5f, cy - dir * rise);
            PATH.lineTo(cx + side * 0.25f, cy + dir * rise);
            PATH.lineTo(cx + side * 0.55f, cy + dir * rise);
            c.drawPath(PATH, p);
        }
        p.setStyle(Paint.Style.FILL);
        triangle(c, cx + side * 0.5f, cy - rise, s * 0.34f, s * 0.5f, p);
        triangle(c, cx + side * 0.5f, cy + rise, s * 0.34f, s * 0.5f, p);
        p.setStyle(style);
    }

    static void note(Canvas c, float cx, float cy, float s, Paint p) {
        BOX.set(cx - s * 0.42f, cy + s * 0.18f, cx - s * 0.08f, cy + s * 0.44f);
        c.drawOval(BOX, p);
        BOX.set(cx + s * 0.1f, cy + s * 0.08f, cx + s * 0.44f, cy + s * 0.34f);
        c.drawOval(BOX, p);
        c.drawRect(cx - s * 0.16f, cy - s * 0.34f, cx - s * 0.08f, cy + s * 0.31f, p);
        c.drawRect(cx + s * 0.36f, cy - s * 0.44f, cx + s * 0.44f, cy + s * 0.21f, p);
        PATH.rewind();
        PATH.moveTo(cx - s * 0.16f, cy - s * 0.34f);
        PATH.lineTo(cx + s * 0.44f, cy - s * 0.46f);
        PATH.lineTo(cx + s * 0.44f, cy - s * 0.26f);
        PATH.lineTo(cx - s * 0.16f, cy - s * 0.14f);
        PATH.close();
        c.drawPath(PATH, p);
    }

    /** The icon for a home screen entry, s across. "hole" is the colour behind it, for cut-outs. */
    static void home(Canvas c, String item, float cx, float cy, float s, Paint p, int hole) {
        int ink = p.getColor();
        switch (item) {
            case "Playlists":
                for (int i = -1; i <= 1; i++) {
                    c.drawCircle(cx - s * 0.38f, cy + i * s * 0.28f, s * 0.06f, p);
                    c.drawRect(cx - s * 0.24f, cy + i * s * 0.28f - s * 0.05f, cx + s * 0.44f, cy + i * s * 0.28f + s * 0.05f, p);
                }
                break;
            case "Artists":
                c.drawCircle(cx, cy - s * 0.18f, s * 0.2f, p);
                BOX.set(cx - s * 0.38f, cy + s * 0.08f, cx + s * 0.38f, cy + s * 0.84f);
                c.drawArc(BOX, 180.0f, 180.0f, true, p);
                break;
            case "Albums":
                c.drawCircle(cx, cy, s * 0.44f, p);
                p.setColor(hole);
                c.drawCircle(cx, cy, s * 0.15f, p);
                p.setColor(ink);
                c.drawCircle(cx, cy, s * 0.06f, p);
                break;
            case "Genres":
                for (int i = 0; i < 5; i++) {
                    float h = s * (i == 2 ? 0.86f : i % 2 == 1 ? 0.56f : 0.3f);
                    float x = cx + (i - 2) * s * 0.19f;
                    c.drawRect(x - s * 0.055f, cy - h / 2.0f, x + s * 0.055f, cy + h / 2.0f, p);
                }
                break;
            case "Search": {
                Paint.Style style = p.getStyle();
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(s * 0.11f);
                c.drawCircle(cx - s * 0.09f, cy - s * 0.09f, s * 0.27f, p);
                p.setStrokeWidth(s * 0.15f);
                c.drawLine(cx + s * 0.13f, cy + s * 0.13f, cx + s * 0.4f, cy + s * 0.4f, p);
                p.setStyle(style);
                break;
            }
            case "Videos":
                BOX.set(cx - s * 0.44f, cy - s * 0.32f, cx + s * 0.44f, cy + s * 0.32f);
                c.drawRoundRect(BOX, s * 0.06f, s * 0.06f, p);
                p.setColor(hole);
                for (int i = 0; i < 4; i++) {
                    float x = cx + (i - 1.5f) * s * 0.22f;
                    c.drawRect(x - s * 0.05f, cy - s * 0.27f, x + s * 0.05f, cy - s * 0.19f, p);
                    c.drawRect(x - s * 0.05f, cy + s * 0.19f, x + s * 0.05f, cy + s * 0.27f, p);
                }
                triangle(c, cx - s * 0.08f, cy, s * 0.2f, s * 0.24f, p);
                p.setColor(ink);
                break;
            case "Now Playing":
                triangle(c, cx - s * 0.24f, cy, s * 0.62f, s * 0.72f, p);
                break;
            case "Settings":
                for (int i = 0; i < 8; i++) {
                    c.save();
                    c.rotate(i * 45.0f, cx, cy);
                    c.drawRect(cx - s * 0.08f, cy - s * 0.46f, cx + s * 0.08f, cy - s * 0.26f, p);
                    c.restore();
                }
                c.drawCircle(cx, cy, s * 0.33f, p);
                p.setColor(hole);
                c.drawCircle(cx, cy, s * 0.14f, p);
                p.setColor(ink);
                break;
            default:
                note(c, cx, cy, s * 0.95f, p);
                break;
        }
    }
}
