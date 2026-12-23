package com.akilluminati47.upod;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Pixel lettering for the early black and white screens, read from assets/podfont.txt. */
final class PodFont {
    private static final class Glyph {
        int first;
        int width;
        /** Runs of lit pixels: row, start, end. */
        final List<int[]> runs = new ArrayList<>();
    }

    private static PodFont big;
    private static PodFont small;

    private final Map<Integer, Glyph> glyphs = new HashMap<>();
    private final Paint pixel = new Paint();
    private final Paint other = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int cap;
    private final int space;

    private PodFont(int cap, int space) {
        this.cap = cap;
        this.space = space;
        this.other.setTextSize(cap * 1.36f);
        this.other.setFakeBoldText(cap > 7);
    }

    static PodFont big(Context context) {
        load(context);
        return big;
    }

    static PodFont small(Context context) {
        load(context);
        return small;
    }

    private static void load(Context context) {
        if (big != null) {
            return;
        }
        PodFont loadedBig = new PodFont(9, 4);
        PodFont loadedSmall = new PodFont(7, 3);
        PodFont font = loadedBig;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(context.getAssets().open("podfont.txt"), StandardCharsets.UTF_8))) {
            Glyph glyph = null;
            int row = 0;
            for (String line = reader.readLine(); line != null; line = reader.readLine()) {
                if (line.startsWith("@ ")) {
                    font = line.endsWith("small") ? loadedSmall : loadedBig;
                } else if (line.startsWith("= ")) {
                    glyph = new Glyph();
                    glyph.first = Integer.parseInt(line.substring(4));
                    row = glyph.first;
                    font.glyphs.put((int) line.charAt(2), glyph);
                } else if (glyph != null) {
                    glyph.width = line.length();
                    int start = -1;
                    for (int x = 0; x <= line.length(); x++) {
                        boolean lit = x < line.length() && line.charAt(x) == '#';
                        if (lit && start < 0) {
                            start = x;
                        } else if (!lit && start >= 0) {
                            glyph.runs.add(new int[]{row, start, x});
                            start = -1;
                        }
                    }
                    row++;
                }
            }
        } catch (Exception e) {
            // Without the file every letter uses the phone's own font instead.
        }
        big = loadedBig;
        small = loadedSmall;
    }

    /** Swaps accents and curly punctuation for the plain letters the early screens had. */
    private int plain(int code) {
        if (code == ' ' || this.glyphs.containsKey(code)) {
            return code;
        }
        switch (code) {
            case 0x2018:
            case 0x2019:
                return '\'';
            case 0x201C:
            case 0x201D:
                return '"';
            case 0x2010:
            case 0x2013:
            case 0x2014:
                return '-';
            case 0x00A0:
                return ' ';
            default:
                int base = Normalizer.normalize(new String(Character.toChars(code)), Normalizer.Form.NFD).codePointAt(0);
                return this.glyphs.containsKey(base) ? base : code;
        }
    }

    private int advance(int code) {
        if (code == ' ') {
            return this.space;
        }
        Glyph glyph = this.glyphs.get(code);
        if (glyph != null) {
            return glyph.width + 1;
        }
        return (int) Math.ceil(this.other.measureText(new String(Character.toChars(code))));
    }

    int width(String text) {
        int width = 0;
        for (int i = 0; i < text.length(); i += Character.charCount(text.codePointAt(i))) {
            width += advance(plain(text.codePointAt(i)));
        }
        return Math.max(0, width - 1);
    }

    String fit(String text, int room) {
        if (width(text) <= room) {
            return text;
        }
        int end = text.length();
        while (end > 0 && width(text.substring(0, end).trim() + "\u2026") > room) {
            end = text.offsetByCodePoints(end, -1);
        }
        return text.substring(0, end).trim() + "\u2026";
    }

    /** Draws with the top of the capitals at y, in screen pixels of the old device. */
    void draw(Canvas canvas, String text, int x, int y, int color) {
        this.pixel.setColor(color);
        this.other.setColor(color);
        for (int i = 0; i < text.length(); i += Character.charCount(text.codePointAt(i))) {
            int code = plain(text.codePointAt(i));
            Glyph glyph = this.glyphs.get(code);
            if (glyph != null) {
                for (int[] run : glyph.runs) {
                    canvas.drawRect(x + run[1], y + run[0], x + run[2], y + run[0] + 1, this.pixel);
                }
            } else if (code != ' ') {
                canvas.drawText(new String(Character.toChars(code)), x, y + this.cap, this.other);
            }
            x += advance(code);
        }
    }
}
