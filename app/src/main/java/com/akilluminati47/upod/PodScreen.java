package com.akilluminati47.upod;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.BatteryManager;
import android.os.SystemClock;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import androidx.core.graphics.ColorUtils;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * Draws the display of the chosen generation from a {@link PodState}. Everything is laid out in the old
 * device's own pixels and scaled up. Touch is only used by the models that had no wheel.
 */
final class PodScreen extends View {
    private static final long SLIDE_MS = 230;
    private static final long MARQUEE_WAIT_MS = 1300;
    private static final float MARQUEE_SPEED = 0.03f;
    private static final long COVER_MS = 9000;
    private static final long LETTER_MS = 700;

    // Pixel marks for the black and white screens.
    private static final String[] SHUFFLE = {"##.....#..", "..#...####", "...#.#.#..", "....#.....", "...#.#.#..", "..#...####", "##.....#.."};
    private static final String[] REPEAT = {"......#...", ".#######..", "#.....#..#", "#........#", "#..#.....#", "..#######.", "...#......"};

    private final MainActivity act;
    private final PodStyle style;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private final Rect source = new Rect();
    private final Typeface medium = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    private final Typeface bold = Typeface.create("sans-serif", Typeface.BOLD);

    private PodState state = new PodState();
    private PodState before;
    private long slideStart;
    private boolean forward;
    private String letter;
    private long letterUntil;
    private String marqueeKey = "";
    private long marqueeStart;
    private boolean moving;
    private long wake;
    private final Runnable waker = new Runnable() {
        @Override
        public void run() {
            invalidate();
        }
    };

    // Touch models only.
    private final int slop;
    private float downX;
    private float downY;
    private float lastX;
    private float lastY;
    private int drag;
    private boolean pressed;
    private boolean longPressed;
    private float scroll;
    private float speed;
    private float page;
    private int pageTarget;
    private int seekTo = -1;
    private VelocityTracker velocity;
    private final Runnable longPress = new Runnable() {
        @Override
        public void run() {
            if (PodScreen.this.pressed && PodScreen.this.drag == 0) {
                PodScreen.this.longPressed = true;
                PodScreen.this.act.goHome();
            }
        }
    };

    PodScreen(MainActivity act, PodStyle style) {
        super(act);
        this.act = act;
        this.style = style;
        this.slop = ViewConfiguration.get(act).getScaledTouchSlop();
        setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
    }

    // ---- State ----

    private static int depth(String menu) {
        switch (menu) {
            case "Main":
            case "Music":
                return 0;
            case "Style":
            case "MetaList":
            case "PlaylistDetail":
            case "Songs":
                return 2;
            case "AddSongs":
                return 3;
            case "Now Playing":
            case "VideoPlay":
                return 9;
            default:
                return 1;
        }
    }

    private boolean nowPlaying(PodState s) {
        return "Now Playing".equals(s.menu);
    }

    private boolean root(PodState s) {
        return depth(s.menu) == 0;
    }

    void show(PodState next) {
        PodState old = this.state;
        boolean moved = !next.menu.equals(old.menu);
        if (moved) {
            if (!old.menu.isEmpty() && !"VideoPlay".equals(old.menu) && getWidth() > 0) {
                this.before = old;
                this.slideStart = SystemClock.uptimeMillis();
                this.forward = depth(next.menu) >= depth(old.menu);
            }
            this.speed = 0.0f;
        }
        int rows = visibleRows(next);
        next.top = moved ? 0 : old.top;
        if (next.selected < next.top) {
            next.top = next.selected;
        } else if (next.selected >= next.top + rows) {
            next.top = next.selected - rows + 1;
        }
        next.top = Math.max(0, Math.min(next.top, next.items.size() - rows));
        this.state = next;
        if (this.style.kind == PodStyle.TOUCH && !moved) {
            if ("Search".equals(next.menu) && next.items != old.items) {
                this.scroll = 0.0f;
            }
            clampScroll();
        }
        if (this.style.kind == PodStyle.TOUCH && moved) {
            this.scroll = Math.max(0.0f, (next.selected - 1) * rowHeight());
            clampScroll();
            this.pageTarget = root(next) && perPage() > 0 ? next.selected / perPage() : 0;
            this.page = this.pageTarget;
        }
        String said = nowPlaying(next) ? next.song + ", " + next.artist
            : next.selected >= 0 && next.selected < next.items.size() ? next.title + ", " + next.items.get(next.selected).trim() : next.title;
        if (!said.contentEquals(getContentDescription() == null ? "" : getContentDescription())) {
            setContentDescription(said);
        }
        invalidate();
    }

    void progress(int position, int duration) {
        this.state.position = position;
        this.state.duration = duration;
        invalidate();
    }

    void letter(String what) {
        this.letter = what;
        this.letterUntil = SystemClock.uptimeMillis() + LETTER_MS;
        invalidate();
    }

    private int visibleRows(PodState s) {
        if (this.style.kind == PodStyle.TALL && root(s)) {
            return Math.max(1, s.items.size());
        }
        return this.style.rows;
    }

    // ---- Drawing ----

    @Override
    protected void onDraw(Canvas c) {
        this.moving = false;
        this.wake = Long.MAX_VALUE;
        float w = getWidth();
        long now = SystemClock.uptimeMillis();
        float p = this.before == null ? 1.0f : (now - this.slideStart) / (float) SLIDE_MS;
        if (p < 1.0f) {
            float eased = 1.0f - (1.0f - p) * (1.0f - p);
            float shift = this.forward ? -w : w;
            float dot = this.style.kind == PodStyle.MONO ? w / this.style.vw : 1.0f;
            float dx = Math.round(shift * eased / dot) * dot;
            c.save();
            c.translate(dx, 0.0f);
            paint(c, this.before);
            c.translate(-shift, 0.0f);
            paint(c, this.state);
            c.restore();
            this.moving = true;
        } else {
            this.before = null;
            paint(c, this.state);
        }
        if (this.letter != null) {
            if (now < this.letterUntil && !nowPlaying(this.state)) {
                letterBox(c, this.letter);
                wakeIn(this.letterUntil - now + 20);
            } else {
                this.letter = null;
            }
        }
        removeCallbacks(this.waker);
        if (this.moving) {
            postInvalidateOnAnimation();
        } else if (this.wake != Long.MAX_VALUE) {
            postDelayed(this.waker, this.wake);
        }
    }

    /** Asks for another frame after a while, keeping only the soonest request. */
    private void wakeIn(long ms) {
        this.wake = Math.min(this.wake, ms);
    }

    private String clock() {
        wakeIn(60000 - System.currentTimeMillis() % 60000 + 50);
        return DateFormat.getTimeFormat(getContext()).format(new Date());
    }

    private void paint(Canvas c, PodState s) {
        c.save();
        c.clipRect(0, 0, getWidth(), getHeight());
        c.drawColor(this.style.paper);
        float scale;
        if (this.style.kind == PodStyle.TOUCH) {
            scale = touchScale();
        } else {
            scale = getWidth() / (float) this.style.vw;
        }
        c.scale(scale, scale);
        switch (this.style.kind) {
            case PodStyle.MONO:
                mono(c, s);
                break;
            case PodStyle.TOUCH:
                touch(c, s, getWidth() / scale, getHeight() / scale);
                break;
            default:
                if (nowPlaying(s)) {
                    colorSong(c, s);
                } else {
                    colorMenu(c, s);
                }
                break;
        }
        c.restore();
    }

    private void fill(int color) {
        this.paint.setShader(null);
        this.paint.setStyle(Paint.Style.FILL);
        this.paint.setColor(color);
    }

    private void fade(float top, float bottom, int from, int to) {
        fill(Color.BLACK);
        this.paint.setShader(new LinearGradient(0.0f, top, 0.0f, bottom, from, to, Shader.TileMode.CLAMP));
    }

    private void rect(Canvas c, float l, float t, float r, float b) {
        c.drawRect(l, t, r, b, this.paint);
    }

    private void type(float size, boolean heavy, int color) {
        this.text.setTypeface(heavy ? this.bold : this.medium);
        this.text.setTextSize(size);
        this.text.setColor(color);
        this.text.setShadowLayer(0.0f, 0.0f, 0.0f, 0);
    }

    /** Text cut to fit, with the middle of its capitals at y. align: -1 left, 0 centre, 1 right. */
    private void write(Canvas c, String what, float x, float y, float room, int align) {
        String shown = TextUtils.ellipsize(what, this.text, room, TextUtils.TruncateAt.END).toString();
        float width = this.text.measureText(shown);
        float left = align < 0 ? x : align == 0 ? x - width / 2.0f : x - width;
        c.drawText(shown, left, y + this.text.getTextSize() * 0.36f, this.text);
    }

    /** How far long text has scrolled, looping after "length". Starts again whenever the text changes. */
    private float marquee(String key, float length) {
        long now = SystemClock.uptimeMillis();
        if (!key.equals(this.marqueeKey)) {
            this.marqueeKey = key;
            this.marqueeStart = now;
        }
        long loop = (long) (length / MARQUEE_SPEED) + MARQUEE_WAIT_MS;
        long t = (now - this.marqueeStart) % loop;
        if (t < MARQUEE_WAIT_MS) {
            wakeIn(MARQUEE_WAIT_MS - t);
            return 0.0f;
        }
        this.moving = true;
        return (t - MARQUEE_WAIT_MS) * MARQUEE_SPEED;
    }

    /** Like write, but text that doesn't fit scrolls past instead of being cut. */
    private void writeMoving(Canvas c, String what, float x, float y, float room, int align) {
        float width = this.text.measureText(what);
        if (width <= room) {
            write(c, what, x, y, room, align);
            return;
        }
        float left = align < 0 ? x : x - room / 2.0f;
        float loop = width + 30.0f;
        float shift = marquee(what, loop);
        float base = y + this.text.getTextSize() * 0.36f;
        c.save();
        c.clipRect(left, y - this.text.getTextSize(), left + room, y + this.text.getTextSize());
        c.drawText(what, left - shift, base, this.text);
        c.drawText(what, left - shift + loop, base, this.text);
        c.restore();
    }

    private float battery() {
        if (Bat.last == null) {
            return 1.0f;
        }
        int level = Bat.last.getIntExtra(BatteryManager.EXTRA_LEVEL, 100);
        int scale = Bat.last.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        return scale <= 0 ? 1.0f : Math.max(0.0f, Math.min(1.0f, level / (float) scale));
    }

    private String left(PodState s) {
        return "-" + this.act.formatTime(Math.max(0, s.duration - s.position));
    }

    private static float done(PodState s) {
        return s.duration <= 0 ? 0.0f : Math.max(0.0f, Math.min(1.0f, s.position / (float) s.duration));
    }

    /** The letter a fast spin has reached, in the middle of the list. */
    private void letterBox(Canvas c, String what) {
        float scale = getWidth() / (float) this.style.vw;
        float w = this.style.vw;
        float h = this.style.vh;
        c.save();
        c.scale(scale, scale);
        if (this.style.kind == PodStyle.MONO) {
            this.paint.setAntiAlias(false);
            PodFont big = PodFont.big(getContext());
            int zoom = 3;
            int width = big.width(what);
            float left = Math.round((w - 45) / 2.0f);
            float top = Math.round((h + this.style.head - 45) / 2.0f);
            fill(this.style.paper);
            rect(c, left - 1, top - 1, left + 46, top + 46);
            fill(this.style.ink);
            rect(c, left, top, left + 45, top + 45);
            c.translate(left + Math.round((45 - width * zoom) / 2.0f), top + 9);
            c.scale(zoom, zoom);
            big.draw(c, what, 0, 0, this.style.paper);
            this.paint.setAntiAlias(true);
        } else {
            float size = h * 0.34f;
            float cy = (h + this.style.head) / 2.0f;
            fill(0xC0202226);
            this.box.set((w - size) / 2.0f, cy - size / 2.0f, (w + size) / 2.0f, cy + size / 2.0f);
            c.drawRoundRect(this.box, size * 0.15f, size * 0.15f, this.paint);
            type(size * 0.62f, true, Color.WHITE);
            write(c, what, w / 2.0f, cy, size, 0);
        }
        c.restore();
    }

    // ---- Black and white screens ----

    private void pixels(Canvas c, String[] rows, int x, int y) {
        for (int i = 0; i < rows.length; i++) {
            for (int j = 0; j < rows[i].length(); j++) {
                if (rows[i].charAt(j) == '#') {
                    rect(c, x + j, y + i, x + j + 1, y + i + 1);
                }
            }
        }
    }

    private void monoModes(Canvas c, PodState s, PodFont small, int right, int y) {
        int x = right;
        if (s.repeat == Snd.REPEAT_ONE) {
            x -= small.width("1");
            small.draw(c, "1", x, y, this.style.ink);
            x -= 2;
        }
        fill(this.style.ink);
        if (s.repeat != Snd.REPEAT_OFF) {
            x -= REPEAT[0].length();
            pixels(c, REPEAT, x, y);
            x -= 5;
        }
        if (s.shuffle) {
            pixels(c, SHUFFLE, x - SHUFFLE[0].length(), y);
        }
    }

    /** A setting that is too long loses the end of its name, never its value: "Individual Stor\u2026: Off". */
    private static String keepValue(PodFont font, String what, int room) {
        int colon = what.indexOf(": ");
        if (colon < 0 || font.width(what) <= room) {
            return what;
        }
        String value = what.substring(colon);
        return font.fit(what.substring(0, colon), room - font.width(value)) + value;
    }

    private void monoText(Canvas c, PodFont font, String what, int x, int y, int room, boolean centre, int color, boolean scrolls) {
        int width = font.width(what);
        if (width <= room) {
            font.draw(c, what, centre ? x + (room - width) / 2 : x, y, color);
        } else if (!scrolls) {
            font.draw(c, font.fit(what, room), x, y, color);
        } else {
            int shift = (int) marquee(what, width + 24);
            c.save();
            c.clipRect(x, y - 2, x + room, y + 13);
            font.draw(c, what, x - shift, y, color);
            font.draw(c, what, x - shift + width + 24, y, color);
            c.restore();
        }
    }

    private void mono(Canvas c, PodState s) {
        this.paint.setAntiAlias(false);
        PodFont big = PodFont.big(getContext());
        PodFont small = PodFont.small(getContext());
        int w = this.style.vw;
        int h = this.style.vh;
        int ink = this.style.ink;
        int paper = this.style.paper;
        int head = this.style.head;
        int mid = head / 2;

        fill(ink);
        if (s.playing) {
            for (int i = 0; i < 5; i++) {
                rect(c, 5 + i, mid - 5 + i, 6 + i, mid + 4 - i);
            }
        } else if (s.paused) {
            rect(c, 5, mid - 5, 7, mid + 4);
            rect(c, 9, mid - 5, 11, mid + 4);
        }
        monoText(c, big, s.title, 16, mid - 5, w - 16 - 28, true, ink, false);
        fill(ink);
        int bx = w - 24;
        rect(c, bx, mid - 5, bx + 18, mid + 4);
        rect(c, bx + 18, mid - 2, bx + 20, mid + 1);
        fill(paper);
        rect(c, bx + 1, mid - 4, bx + 17, mid + 3);
        fill(ink);
        rect(c, bx + 2, mid - 3, bx + 2 + Math.round(14 * battery()), mid + 2);
        rect(c, 0, head - 1, w, head);

        if (nowPlaying(s)) {
            monoSong(c, s, big, small, w, h, head);
        } else {
            monoRows(c, s, big, w, h, head);
        }
        this.paint.setAntiAlias(true);
    }

    private void monoRows(Canvas c, PodState s, PodFont big, int w, int h, int head) {
        int ink = this.style.ink;
        int paper = this.style.paper;
        int rows = this.style.rows;
        int row = (h - head) / rows;
        if (s.items.isEmpty()) {
            String[] lines = s.empty.split("\n");
            for (int i = 0; i < lines.length; i++) {
                monoText(c, big, lines[i], 4, head + 24 + i * 16, w - 8, true, ink, true);
            }
            return;
        }
        boolean bar = s.items.size() > rows;
        int right = bar ? w - 8 : w;
        for (int i = s.top; i < Math.min(s.items.size(), s.top + rows); i++) {
            int y = head + 1 + (i - s.top) * row;
            boolean on = i == s.selected;
            if (on) {
                fill(ink);
                rect(c, 0, y, right, y + row);
            }
            int color = on ? paper : ink;
            int room = right - 8 - (s.chevrons ? 10 : 0);
            monoText(c, big, "Settings".equals(s.title) ? keepValue(big, s.items.get(i), room) : s.items.get(i), 5, y + (row - 9) / 2, room, false, color, on);
            if (s.chevrons) {
                big.draw(c, ">", right - 9, y + (row - 9) / 2 - 1, color);
            }
        }
        if (bar) {
            int top = head + 1;
            int bottom = h - 1;
            fill(ink);
            rect(c, w - 7, top, w - 1, bottom);
            fill(paper);
            rect(c, w - 6, top + 1, w - 2, bottom - 1);
            fill(ink);
            int space = bottom - top - 4;
            int size = Math.max(6, space * rows / s.items.size());
            int at = top + 2 + (space - size) * s.top / Math.max(1, s.items.size() - rows);
            rect(c, w - 5, at, w - 3, at + size);
        }
    }

    private void monoSong(Canvas c, PodState s, PodFont big, PodFont small, int w, int h, int head) {
        int ink = this.style.ink;
        boolean mini = h < 128;
        if (s.count > 0) {
            small.draw(c, (s.index + 1) + " of " + s.count, 5, head + 4, ink);
            monoModes(c, s, small, w - 5, head + 4);
        }
        int y = head + (mini ? 16 : 21);
        int step = mini ? 14 : 16;
        monoText(c, big, s.song, 5, y, w - 10, true, ink, true);
        monoText(c, big, s.artist, 5, y + step, w - 10, true, ink, false);
        monoText(c, big, s.album, 5, y + 2 * step, w - 10, true, ink, false);
        int top = mini ? h - 26 : h - 29;
        fill(ink);
        rect(c, 7, top, w - 7, top + 8);
        rect(c, 6, top + 1, w - 6, top + 7);
        fill(this.style.paper);
        rect(c, 7, top + 1, w - 7, top + 7);
        fill(ink);
        rect(c, 8, top + 2, 8 + Math.round((w - 16) * done(s)), top + 6);
        int times = top + 12;
        big.draw(c, this.act.formatTime(s.position), 6, times, ink);
        String left = left(s);
        big.draw(c, left, w - 6 - big.width(left), times, ink);
    }

    // ---- Colour screens with a wheel ----

    private int pickTop() {
        return this.style.kind == PodStyle.COLOR ? 0xFF62ABEF : this.style.kind == PodStyle.SPLIT ? 0xFF74C4F0 : 0xFF8ACDE4;
    }

    private int pickBottom() {
        return this.style.kind == PodStyle.COLOR ? 0xFF2A6FD0 : this.style.kind == PodStyle.SPLIT ? 0xFF1878C4 : 0xFF2F90BE;
    }

    private void header(Canvas c, PodState s, float w) {
        float h = this.style.head;
        boolean later = this.style.kind != PodStyle.COLOR;
        fade(0.0f, h, 0xFFFBFCFD, 0xFFC6CBD2);
        rect(c, 0.0f, 0.0f, w, h);
        fill(0xFF969CA6);
        rect(c, 0.0f, h - 0.8f, w, h);
        float size = h * (later ? 0.68f : 0.7f);
        float mid = h / 2.0f - 0.4f;
        float bw = h * 1.1f;
        float right = w - 5.0f;
        colorBattery(c, right - bw, mid - h * 0.24f, bw, h * 0.48f);
        fill(later ? 0xFF3C8FCB : 0xFF35609C);
        boolean marks = nowPlaying(s) && s.count > 0 && w > 230.0f;
        if (marks) {
            // Later models have the play mark beside the battery, so these go before it.
            modes(c, s, right - bw - (later ? 27.0f : 15.0f), mid, h * 0.46f);
        }
        type(size, true, 0xFF15171B);
        if (later) {
            if (s.playing || s.paused) {
                PodIcons.state(c, s.playing, right - bw - 11.0f, mid, h * 0.5f, this.paint);
            }
            String title = this.style.kind == PodStyle.TALL && root(s) ? clock() : s.title;
            write(c, title, 6.0f, mid, w - bw - 36.0f, -1);
        } else {
            if (s.playing || s.paused) {
                PodIcons.state(c, s.playing, 11.0f, mid, h * 0.5f, this.paint);
            }
            write(c, s.title, w / 2.0f, mid, w - 2 * (bw + (marks ? 42.0f : 10.0f)), 0);
        }
    }

    /** Marks for repeat and shuffle, the last one centered on x. */
    private void modes(Canvas c, PodState s, float x, float y, float size) {
        if (s.repeat != Snd.REPEAT_OFF) {
            PodIcons.repeat(c, x, y, size, s.repeat == Snd.REPEAT_ONE, this.paint);
            x -= size * 2.0f;
        }
        if (s.shuffle) {
            PodIcons.shuffle(c, x, y, size, this.paint);
        }
    }

    private void colorBattery(Canvas c, float x, float y, float w, float h) {
        float level = battery();
        fill(0xFF5D636C);
        this.box.set(x, y, x + w - 2.0f, y + h);
        c.drawRoundRect(this.box, 1.6f, 1.6f, this.paint);
        rect(c, x + w - 2.0f, y + h * 0.3f, x + w, y + h * 0.7f);
        fill(0xFFF4F6F8);
        rect(c, x + 1.0f, y + 1.0f, x + w - 3.0f, y + h - 1.0f);
        boolean low = level <= 0.2f;
        fade(y + 1.0f, y + h - 1.0f, low ? 0xFFF08A7A : 0xFFA6E07A, low ? 0xFFC42A1C : 0xFF4B9E26);
        rect(c, x + 1.6f, y + 1.6f, x + 1.6f + (w - 5.2f) * level, y + h - 1.6f);
    }

    private void colorMenu(Canvas c, PodState s) {
        float w = this.style.vw;
        float h = this.style.vh;
        float head = this.style.head;
        boolean half = this.style.kind == PodStyle.SPLIT && root(s);
        boolean strip = this.style.kind == PodStyle.TALL && root(s);
        float width = half ? w / 2.0f : w;
        float stripH = strip ? (h > 340 ? 80.0f : 84.0f) : 0.0f;
        int rows = visibleRows(s);
        float row = (h - head - stripH) / rows;
        rows(c, s, width, head, row, rows, strip);
        header(c, s, width);
        if (half) {
            cover(c, cover(s, 0), width, 0.0f, w, h);
            fill(Color.BLACK);
            this.paint.setShader(new LinearGradient(width, 0.0f, width + 7.0f, 0.0f, 0x70000000, 0, Shader.TileMode.CLAMP));
            rect(c, width, 0.0f, width + 7.0f, h);
        } else if (strip) {
            float top = h - stripH;
            if (this.style.vh > 340) {
                for (int i = 0; i < 3; i++) {
                    cover(c, cover(s, i), i * w / 3.0f + (i > 0 ? 1.0f : 0.0f), top, (i + 1) * w / 3.0f, h);
                }
            } else {
                cover(c, cover(s, 0), 0.0f, top, w, h);
            }
            fade(top, top + 5.0f, 0x60000000, 0);
            rect(c, 0.0f, top, w, top + 5.0f);
        }
    }

    private void rows(Canvas c, PodState s, float w, float head, float row, int rows, boolean strip) {
        float size = Math.min(row * 0.66f, strip ? 19.0f : this.style.kind == PodStyle.TALL ? 17.5f : 16.5f);
        int ink = this.style.ink;
        if (s.items.isEmpty()) {
            type(size, false, 0xFF6A7079);
            String[] lines = s.empty.split("\n");
            for (int i = 0; i < lines.length; i++) {
                write(c, lines[i], w / 2.0f, head + row * (1.5f + i), w - 12.0f, 0);
            }
            return;
        }
        boolean bar = s.items.size() > rows;
        float right = bar ? w - 9.0f : w;
        for (int i = s.top; i < Math.min(s.items.size(), s.top + rows); i++) {
            float y = head + (i - s.top) * row;
            float mid = y + row / 2.0f;
            boolean on = i == s.selected;
            float room = right - 12.0f - (s.chevrons ? 12.0f : 0.0f);
            if (on) {
                fade(y, y + row, pickTop(), pickBottom());
                rect(c, 0.0f, y, right, y + row);
            }
            type(size, this.style.kind != PodStyle.COLOR, on ? Color.WHITE : ink);
            if (on) {
                writeMoving(c, s.items.get(i), 6.0f, mid, room, -1);
            } else {
                write(c, s.items.get(i), 6.0f, mid, room, -1);
            }
            // Later models only point at the selected row.
            if (s.chevrons && (on || this.style.kind == PodStyle.COLOR)) {
                fill(on ? Color.WHITE : 0xFF555B64);
                PodIcons.chevron(c, 1, right - 8.0f, mid, row * 0.4f, 1.9f, this.paint);
            }
        }
        if (bar) {
            float bottom = head + row * rows;
            fill(0xFFE3E6EA);
            rect(c, right, head, w, bottom);
            float space = bottom - head - 2.0f;
            float length = Math.max(14.0f, space * rows / s.items.size());
            float at = head + 1.0f + (space - length) * s.top / Math.max(1, s.items.size() - rows);
            fade(at, at + length, pickTop(), pickBottom());
            this.box.set(right + 1.5f, at, w - 1.5f, at + length);
            c.drawRoundRect(this.box, 3.0f, 3.0f, this.paint);
        }
    }

    /** A cover for the menu's picture area: the playing song's first, then others from the library in turn. */
    private Bitmap cover(PodState s, int place) {
        boolean playing = s.art != null;
        if (playing && place == 0) {
            return s.art;
        }
        List<Bitmap> covers = Covers.except(playing ? s.album : null);
        int others = playing ? place - 1 : place;
        int shown = (this.style.vh > 340 ? 3 : 1) - (playing ? 1 : 0);
        if (covers.size() > shown) {
            wakeIn(COVER_MS - System.currentTimeMillis() % COVER_MS + 30);
            return covers.get((int) ((System.currentTimeMillis() / COVER_MS + others) % covers.size()));
        }
        return others < covers.size() ? covers.get(others) : null;
    }

    /** Fills an area with a picture, cropped around its middle, or with a note when there is none. */
    private void cover(Canvas c, Bitmap art, float l, float t, float r, float b) {
        if (art == null || art.isRecycled()) {
            fade(t, b, 0xFFE9ECF0, 0xFFB9C0C9);
            rect(c, l, t, r, b);
            fill(0xFF8D959F);
            PodIcons.note(c, (l + r) / 2.0f, (t + b) / 2.0f, Math.min(r - l, b - t) * 0.42f, this.paint);
            return;
        }
        float scale = Math.max((r - l) / art.getWidth(), (b - t) / art.getHeight());
        int cw = Math.round((r - l) / scale);
        int ch = Math.round((b - t) / scale);
        int x = (art.getWidth() - cw) / 2;
        int y = (art.getHeight() - ch) / 2;
        this.source.set(x, y, x + cw, y + ch);
        this.box.set(l, t, r, b);
        fill(Color.BLACK);
        c.drawBitmap(art, this.source, this.box, this.paint);
    }

    private void bar(Canvas c, float l, float t, float r, float h, float part, int top, int bottom) {
        fill(0xFF858C96);
        this.box.set(l, t, r, t + h);
        c.drawRoundRect(this.box, h / 2.0f, h / 2.0f, this.paint);
        fade(t + 0.8f, t + h - 0.8f, 0xFFD9DDE2, 0xFFFFFFFF);
        this.box.inset(0.8f, 0.8f);
        c.drawRoundRect(this.box, h / 2.0f, h / 2.0f, this.paint);
        if (part > 0.0f) {
            c.save();
            c.clipRect(l, t, l + Math.max(1.5f, (r - l) * part), t + h);
            fade(t + 0.8f, t + h - 0.8f, top, bottom);
            c.drawRoundRect(this.box, h / 2.0f, h / 2.0f, this.paint);
            c.restore();
        }
    }

    private void colorSong(Canvas c, PodState s) {
        float w = this.style.vw;
        float h = this.style.vh;
        float head = this.style.head;
        int soft = 0xFF50565F;
        String of = s.count > 0 ? (s.index + 1) + " of " + s.count : "";
        if (this.style.kind == PodStyle.TALL) {
            // The cover fills the width; the words and the bar sit under it.
            float under = Math.min(h - head - w, h > 340 ? 116.0f : 66.0f);
            float top = h - under;
            cover(c, s.art, 0.0f, head, w, top);
            header(c, s, w);
            boolean roomy = under > 90.0f;
            fade(top, h, 0xFFFDFDFE, 0xFFE3E7EC);
            rect(c, 0.0f, top, w, h);
            float y = top + (roomy ? 17.0f : 12.0f);
            type(roomy ? 17.0f : 15.0f, true, this.style.ink);
            writeMoving(c, s.song, w / 2.0f, y, w - 16.0f, 0);
            type(roomy ? 14.0f : 12.5f, false, soft);
            write(c, s.artist, w / 2.0f, y + (roomy ? 21.0f : 16.0f), w - 16.0f, 0);
            if (roomy) {
                write(c, s.album, w / 2.0f, y + 40.0f, w - 16.0f, 0);
            }
            float line = h - (roomy ? 24.0f : 14.0f);
            type(12.0f, true, soft);
            write(c, this.act.formatTime(s.position), 7.0f, line, 50.0f, -1);
            write(c, left(s), w - 7.0f, line, 50.0f, 1);
            bar(c, 45.0f, line - 4.0f, w - 49.0f, 8.0f, done(s), pickTop(), pickBottom());
            return;
        }
        header(c, s, w);
        float unit = h / 240.0f;
        boolean tiny = h < 200;
        float bottom = h - (tiny ? 30.0f : 44.0f);
        float size = tiny ? 12.5f : 17.0f;
        float art = tiny ? bottom - head - 14.0f : 122.0f;
        float x = 0.05f * w;
        float y = head + (bottom - head - art) / 2.0f + (tiny ? 2.0f : 0.0f);
        if (this.style.kind == PodStyle.SPLIT) {
            tilted(c, s.art, x, y - 4.0f, art);
        } else {
            cover(c, s.art, x, y, x + art, y + art);
            fill(0x40000000);
            this.paint.setStyle(Paint.Style.STROKE);
            this.paint.setStrokeWidth(0.7f);
            rect(c, x, y, x + art, y + art);
        }
        float tx = x + art + (tiny ? 8.0f : 14.0f);
        float room = w - tx - 6.0f;
        float step = size * 1.45f;
        float ty = y + art / 2.0f - step * (of.isEmpty() ? 1.0f : 1.4f);
        type(size, true, this.style.ink);
        writeMoving(c, s.song, tx, ty, room, -1);
        type(size * 0.88f, false, soft);
        write(c, s.artist, tx, ty + step, room, -1);
        write(c, s.album, tx, ty + 2 * step, room, -1);
        type(size * 0.78f, false, 0xFF7C838D);
        write(c, of, tx, ty + 3 * step, room, -1);
        if (w <= 230.0f && s.count > 0) {
            // The title bar is too narrow for these.
            fill(0xFF35609C);
            modes(c, s, w - 13.0f, ty + 3 * step, 8.0f);
        }
        float thick = tiny ? 8.0f : 12.0f;
        float at = bottom + (tiny ? 2.0f : 6.0f);
        bar(c, 0.05f * w, at, 0.95f * w, thick, done(s), pickTop(), pickBottom());
        type(tiny ? 11.0f : 14.0f * Math.max(1.0f, unit), true, soft);
        float times = at + thick + (tiny ? 9.0f : 13.0f);
        write(c, this.act.formatTime(s.position), 0.05f * w, times, w / 2.0f, -1);
        write(c, left(s), 0.95f * w, times, w / 2.0f, 1);
    }

    /** The cover turned slightly away, with its reflection below. */
    private void tilted(Canvas c, Bitmap art, float x, float y, float size) {
        float far = size * 0.92f;
        float in = size * 0.055f;
        Matrix lean = new Matrix();
        lean.setPolyToPoly(new float[]{0, 0, size, 0, size, size, 0, size}, 0, new float[]{0, 0, far, in, far, size - in, 0, size}, 0, 4);
        c.save();
        c.translate(x, y);
        c.concat(lean);
        cover(c, art, 0.0f, 0.0f, size, size);
        c.save();
        c.clipRect(0.0f, size, size, size * 1.32f);
        c.scale(1.0f, -1.0f, 0.0f, size);
        cover(c, art, 0.0f, 0.0f, size, size);
        c.restore();
        fade(size, size * 1.32f, ColorUtils.setAlphaComponent(this.style.paper, 140), this.style.paper);
        rect(c, 0.0f, size, size, size * 1.33f);
        c.restore();
    }

    // ---- Touch models ----

    private float touchScale() {
        return Math.min(getWidth(), getHeight()) / 240.0f;
    }

    private boolean wideTouch() {
        return getWidth() > getHeight();
    }

    private int columns() {
        return this.style.controls == PodStyle.HOME && wideTouch() ? 3 : 2;
    }

    private int lines() {
        return this.style.controls == PodStyle.HOME && !wideTouch() ? 3 : 2;
    }

    private int perPage() {
        return columns() * lines();
    }

    private int pages() {
        return Math.max(1, (this.state.items.size() + perPage() - 1) / perPage());
    }

    private float statusBar() {
        return this.style.controls == PodStyle.HOME ? 20.0f : 0.0f;
    }

    private float rowHeight() {
        return 44.0f;
    }

    private float listTop() {
        return statusBar() + this.style.head;
    }

    private void clampScroll() {
        float height = getWidth() == 0 ? this.style.vh : getHeight() / touchScale();
        float most = Math.max(0.0f, this.state.items.size() * rowHeight() - (height - listTop()));
        if (this.scroll < 0.0f || this.scroll > most) {
            this.speed = 0.0f;
        }
        this.scroll = Math.max(0.0f, Math.min(this.scroll, most));
    }

    private void touch(Canvas c, PodState s, float w, float h) {
        if (root(s)) {
            touchHome(c, s, w, h);
        } else if (nowPlaying(s)) {
            touchSong(c, s, w, h);
        } else {
            touchList(c, s, w, h);
        }
    }

    private void touchStatus(Canvas c, PodState s, float w, boolean dark) {
        if (statusBar() == 0.0f) {
            return;
        }
        fill(dark ? 0xFF000000 : 0x66000000);
        rect(c, 0.0f, 0.0f, w, 20.0f);
        type(12.5f, true, Color.WHITE);
        write(c, clock(), w / 2.0f, 10.0f, 90.0f, 0);
        fill(Color.WHITE);
        if (s.playing || s.paused) {
            PodIcons.state(c, s.playing, 12.0f, 10.0f, 9.0f, this.paint);
        }
        colorBattery(c, w - 27.0f, 5.5f, 21.0f, 9.0f);
    }

    private void touchHome(Canvas c, PodState s, float w, float h) {
        PodStyle.Finish finish = this.style.finishes[0];
        if (this.act.pod != null) {
            finish = this.act.pod.finish();
        }
        int base = finish.body;
        fill(Color.BLACK);
        this.paint.setShader(new LinearGradient(0.0f, 0.0f, w, h, ColorUtils.blendARGB(base, Color.WHITE, 0.25f), ColorUtils.blendARGB(base, Color.BLACK, 0.65f), Shader.TileMode.CLAMP));
        rect(c, 0.0f, 0.0f, w, h);
        if (this.before == null && this.drag != 2 && Math.abs(this.page - this.pageTarget) > 0.002f) {
            this.page += (this.pageTarget - this.page) * 0.28f;
            this.moving = true;
        } else if (this.drag != 2) {
            this.page = this.pageTarget;
        }
        boolean round = this.style.controls == PodStyle.HOME;
        int columns = columns();
        int lines = lines();
        float top = statusBar() + 4.0f;
        float cellW = w / columns;
        float cellH = (h - top - 16.0f) / lines;
        float icon = Math.min(cellW * (round ? 0.68f : 0.66f), cellH - 26.0f);
        int per = columns * lines;
        for (int i = 0; i < s.items.size(); i++) {
            float shift = (i / per - this.page) * w;
            if (shift <= -w || shift >= w) {
                continue;
            }
            int slot = i % per;
            float cx = shift + (slot % columns + 0.5f) * cellW;
            float cy = top + (slot / columns) * cellH + (cellH - 20.0f) / 2.0f + 2.0f;
            tile(c, s.items.get(i), cx, cy, icon, round, this.pressed && this.drag == 0 && i == hit(this.downX, this.downY));
            type(14.0f, true, Color.WHITE);
            this.text.setShadowLayer(2.0f, 0.0f, 1.0f, 0xB0000000);
            write(c, s.items.get(i), cx, cy + icon / 2.0f + 11.0f, cellW - 4.0f, 0);
        }
        int pages = Math.max(1, (s.items.size() + per - 1) / per);
        for (int i = 0; pages > 1 && i < pages; i++) {
            fill(Math.round(this.page) == i ? Color.WHITE : 0x77FFFFFF);
            c.drawCircle(w / 2.0f + (i - (pages - 1) / 2.0f) * 11.0f, h - 8.0f, 2.6f, this.paint);
        }
        touchStatus(c, s, w, false);
    }

    private static int tint(String item) {
        switch (item) {
            case "Playlists":
                return 0xFFF28A1E;
            case "Artists":
                return 0xFF8E54C8;
            case "Albums":
                return 0xFF2D8BE0;
            case "Songs":
                return 0xFFE8453C;
            case "Genres":
                return 0xFF27A98B;
            case "Search":
                return 0xFF4A6FB5;
            case "Videos":
                return 0xFF3C4A66;
            case "Now Playing":
                return 0xFF5CB531;
            default:
                return 0xFF7D858F;
        }
    }

    private void tile(Canvas c, String item, float cx, float cy, float size, boolean round, boolean down) {
        int color = tint(item);
        float half = size / 2.0f;
        this.box.set(cx - half, cy - half, cx + half, cy + half);
        float r = round ? half : size * 0.19f;
        fill(0x50000000);
        c.save();
        c.translate(0.0f, 1.6f);
        c.drawRoundRect(this.box, r, r, this.paint);
        c.restore();
        fade(cy - half, cy + half, ColorUtils.blendARGB(color, Color.WHITE, 0.38f), color);
        c.drawRoundRect(this.box, r, r, this.paint);
        fill(Color.WHITE);
        PodIcons.home(c, item, cx, cy, size * 0.56f, this.paint, ColorUtils.blendARGB(color, Color.WHITE, 0.18f));
        if (down) {
            fill(0x66000000);
            this.box.set(cx - half, cy - half, cx + half, cy + half);
            c.drawRoundRect(this.box, r, r, this.paint);
        }
    }

    private void touchHeader(Canvas c, PodState s, float w) {
        float top = statusBar();
        float bottom = listTop();
        boolean later = this.style.controls == PodStyle.HOME;
        fade(top, bottom, later ? 0xFFF7F8F9 : 0xFF5C6168, later ? 0xFFD3D7DD : 0xFF24272B);
        rect(c, 0.0f, top, w, bottom);
        fill(later ? 0xFFA3A9B2 : 0xFF0C0D0F);
        rect(c, 0.0f, bottom - 0.8f, w, bottom);
        int ink = later ? 0xFF33383F : Color.WHITE;
        fill(ink);
        PodIcons.chevron(c, -1, 15.0f, (top + bottom) / 2.0f, 13.0f, 2.6f, this.paint);
        type(17.0f, true, ink);
        write(c, s.title, w / 2.0f, (top + bottom) / 2.0f, w - 64.0f, 0);
    }

    private void touchList(Canvas c, PodState s, float w, float h) {
        if (s == this.state && Math.abs(this.speed) > 0.01f && !this.pressed) {
            this.scroll += this.speed * 16.0f;
            this.speed *= 0.95f;
            clampScroll();
            this.moving = true;
        }
        float offset = s == this.state ? this.scroll : 0.0f;
        float top = listTop();
        float row = rowHeight();
        if (s.items.isEmpty()) {
            type(16.0f, false, 0xFF6A7079);
            String[] lines = s.empty.split("\n");
            for (int i = 0; i < lines.length; i++) {
                write(c, lines[i], w / 2.0f, top + 36.0f + i * 24.0f, w - 16.0f, 0);
            }
        }
        int first = Math.max(0, (int) (offset / row));
        for (int i = first; i < s.items.size(); i++) {
            float y = top + i * row - offset;
            if (y > h) {
                break;
            }
            boolean down = this.pressed && this.drag == 0 && s == this.state && i == hit(this.downX, this.downY);
            if (down) {
                fade(y, y + row, 0xFF5BA9EE, 0xFF2372D2);
                rect(c, 0.0f, y, w, y + row);
            }
            fill(0xFFD8DBE0);
            rect(c, 0.0f, y + row - 0.7f, w, y + row);
            type(17.0f, true, down ? Color.WHITE : this.style.ink);
            write(c, s.items.get(i), 10.0f, y + row / 2.0f, w - 20.0f - (s.chevrons ? 14.0f : 0.0f), -1);
            if (s.chevrons) {
                fill(down ? Color.WHITE : 0xFFA9AFB8);
                PodIcons.chevron(c, 1, w - 13.0f, y + row / 2.0f, 11.0f, 2.2f, this.paint);
            }
        }
        float all = s.items.size() * row;
        if (all > h - top && (this.drag == 1 || Math.abs(this.speed) > 0.01f)) {
            float space = h - top;
            float length = Math.max(20.0f, space * space / all);
            float at = top + (space - length) * offset / (all - space);
            fill(0x80000000);
            this.box.set(w - 5.0f, at + 2.0f, w - 2.0f, at + length - 2.0f);
            c.drawRoundRect(this.box, 1.5f, 1.5f, this.paint);
        }
        touchHeader(c, s, w);
        touchStatus(c, s, w, true);
    }

    private float controlsTop(float h) {
        return h - 66.0f;
    }

    private void touchSong(Canvas c, PodState s, float w, float h) {
        cover(c, s.art, 0.0f, 0.0f, w, h);
        float top = statusBar();
        fill(0xA0000000);
        rect(c, 0.0f, top, w, top + 54.0f);
        rect(c, 0.0f, controlsTop(h), w, h);
        fill(Color.WHITE);
        PodIcons.chevron(c, -1, 14.0f, top + 27.0f, 13.0f, 2.6f, this.paint);
        if (s.repeat != Snd.REPEAT_OFF) {
            PodIcons.repeat(c, w - 14.0f, top + (s.shuffle ? 36.0f : 27.0f), 10.0f, s.repeat == Snd.REPEAT_ONE, this.paint);
        }
        if (s.shuffle) {
            PodIcons.shuffle(c, w - 14.0f, top + (s.repeat == Snd.REPEAT_OFF ? 27.0f : 18.0f), 10.0f, this.paint);
        }
        type(16.0f, true, Color.WHITE);
        writeMoving(c, s.song, w / 2.0f, top + 13.0f, w - 56.0f, 0);
        type(12.5f, false, 0xFFD5D8DC);
        write(c, s.artist, w / 2.0f, top + 29.0f, w - 56.0f, 0);
        write(c, s.album, w / 2.0f, top + 44.0f, w - 56.0f, 0);

        float line = controlsTop(h) + 14.0f;
        int position = this.seekTo >= 0 ? this.seekTo : s.position;
        float part = s.duration <= 0 ? 0.0f : Math.min(1.0f, position / (float) s.duration);
        type(11.5f, true, Color.WHITE);
        write(c, this.act.formatTime(position), 6.0f, line, 40.0f, -1);
        write(c, "-" + this.act.formatTime(Math.max(0, s.duration - position)), w - 6.0f, line, 44.0f, 1);
        float l = 42.0f;
        float r = w - 46.0f;
        fill(0x70FFFFFF);
        this.box.set(l, line - 1.8f, r, line + 1.8f);
        c.drawRoundRect(this.box, 1.8f, 1.8f, this.paint);
        fill(0xFF4FA8F2);
        this.box.set(l, line - 1.8f, l + (r - l) * part, line + 1.8f);
        c.drawRoundRect(this.box, 1.8f, 1.8f, this.paint);
        fill(Color.WHITE);
        c.drawCircle(l + (r - l) * part, line, 5.0f, this.paint);

        float mid = h - 24.0f;
        PodIcons.skip(c, -1, w / 2.0f - 66.0f, mid, 17.0f, this.paint);
        PodIcons.state(c, !s.playing, w / 2.0f, mid, 24.0f, this.paint);
        PodIcons.skip(c, 1, w / 2.0f + 66.0f, mid, 17.0f, this.paint);
        touchStatus(c, s, w, false);
    }

    /** The list row or home icon at a point given in view pixels, or -1. */
    private int hit(float px, float py) {
        float scale = touchScale();
        float x = px / scale;
        float y = py / scale;
        float w = getWidth() / scale;
        float h = getHeight() / scale;
        int i;
        if (root(this.state)) {
            float top = statusBar() + 4.0f;
            float cellH = (h - top - 16.0f) / lines();
            if (y < top || y >= top + cellH * lines()) {
                return -1;
            }
            int column = Math.min(columns() - 1, Math.max(0, (int) (x / (w / columns()))));
            i = this.pageTarget * perPage() + (int) ((y - top) / cellH) * columns() + column;
        } else {
            if (y < listTop()) {
                return -1;
            }
            i = (int) ((y - listTop() + this.scroll) / rowHeight());
        }
        return i >= 0 && i < this.state.items.size() ? i : -1;
    }

    private boolean onSeekBar(float py) {
        float y = py / touchScale();
        float top = controlsTop(getHeight() / touchScale());
        return nowPlaying(this.state) && y > top - 6.0f && y < top + 27.0f;
    }

    private void seekAt(float px) {
        float x = px / touchScale();
        float w = getWidth() / touchScale();
        float part = Math.max(0.0f, Math.min(1.0f, (x - 42.0f) / (w - 88.0f)));
        this.seekTo = Math.round(this.state.duration * part);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (this.style.kind != PodStyle.TOUCH) {
            return false;
        }
        if (this.velocity == null) {
            this.velocity = VelocityTracker.obtain();
        }
        this.velocity.addMovement(event);
        float x = event.getX();
        float y = event.getY();
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                this.downX = x;
                this.downY = y;
                this.lastX = x;
                this.lastY = y;
                this.drag = 0;
                this.pressed = true;
                this.longPressed = false;
                this.speed = 0.0f;
                if (onSeekBar(y) && this.state.duration > 0) {
                    this.drag = 3;
                    seekAt(x);
                } else {
                    // Holding a finger on the screen goes home, as it did on the square model.
                    postDelayed(this.longPress, 650L);
                }
                break;
            case MotionEvent.ACTION_MOVE:
                if (this.longPressed) {
                    break;
                }
                if (this.drag == 0 && Math.max(Math.abs(x - this.downX), Math.abs(y - this.downY)) > this.slop) {
                    this.drag = Math.abs(x - this.downX) > Math.abs(y - this.downY) ? 2 : 1;
                    removeCallbacks(this.longPress);
                }
                if (this.drag == 3) {
                    seekAt(x);
                } else if (this.drag == 1 && !root(this.state) && !nowPlaying(this.state)) {
                    this.scroll -= (y - this.lastY) / touchScale();
                    clampScroll();
                } else if (this.drag == 2 && root(this.state)) {
                    this.page = Math.max(-0.25f, Math.min(pages() - 0.75f, this.page - (x - this.lastX) / getWidth()));
                }
                this.lastX = x;
                this.lastY = y;
                break;
            case MotionEvent.ACTION_UP:
                removeCallbacks(this.longPress);
                this.pressed = false;
                if (!this.longPressed) {
                    this.velocity.computeCurrentVelocity(1);
                    release(x, y);
                }
                this.drag = 0;
                this.velocity.recycle();
                this.velocity = null;
                break;
            case MotionEvent.ACTION_CANCEL:
                removeCallbacks(this.longPress);
                this.pressed = false;
                this.drag = 0;
                this.seekTo = -1;
                this.velocity.recycle();
                this.velocity = null;
                break;
            default:
                break;
        }
        invalidate();
        return true;
    }

    private void release(float x, float y) {
        float moved = x - this.downX;
        if (this.drag == 3) {
            if (this.act.musicService != null) {
                this.act.musicService.seekTo(this.seekTo);
            }
            this.state.position = this.seekTo;
            this.seekTo = -1;
        } else if (this.drag == 1) {
            this.speed = -this.velocity.getYVelocity() / touchScale();
        } else if (this.drag == 2 && root(this.state)) {
            if (Math.abs(moved) > getWidth() * 0.18f) {
                this.pageTarget = Math.max(0, Math.min(pages() - 1, this.pageTarget + (moved < 0.0f ? 1 : -1)));
            }
        } else if (this.drag == 2) {
            if (moved > getWidth() * 0.22f) {
                this.act.goBack();
            }
        } else {
            performClick();
            tap(x, y);
        }
    }

    @Override
    public boolean performClick() {
        super.performClick();
        return true;
    }

    private void tap(float x, float y) {
        float scale = touchScale();
        float w = getWidth() / scale;
        float h = getHeight() / scale;
        float dx = x / scale;
        float dy = y / scale;
        if (nowPlaying(this.state)) {
            if (dy < statusBar() + 54.0f) {
                if (dx < 48.0f) {
                    this.act.goBack();
                }
            } else if (dy > controlsTop(h)) {
                if (dx < w / 2.0f - 33.0f) {
                    this.act.skip(-1);
                } else if (dx > w / 2.0f + 33.0f) {
                    this.act.skip(1);
                } else {
                    this.act.togglePlayback();
                }
            }
            return;
        }
        if (!root(this.state) && dy < listTop()) {
            if (dx < 60.0f) {
                this.act.goBack();
            } else {
                this.act.editSearch();
            }
            return;
        }
        int item = hit(x, y);
        if (item >= 0) {
            this.act.selectItem(item);
        } else {
            this.act.editSearch();
        }
    }
}
