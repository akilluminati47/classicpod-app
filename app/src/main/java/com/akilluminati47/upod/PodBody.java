package com.akilluminati47.upod;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ComposeShader;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;
import androidx.core.graphics.ColorUtils;

/** Draws the player itself: case, screen surround, wheel and buttons. */
final class PodBody extends View {
    private static final PorterDuffXfermode ADD = new PorterDuffXfermode(PorterDuff.Mode.ADD);
    private final Pod pod;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private final Path path = new Path();
    private Bitmap picture;
    private String painted;

    PodBody(Context context, Pod pod) {
        super(context);
        this.pod = pod;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    private static int lift(int color, float amount) {
        return ColorUtils.blendARGB(color, Color.WHITE, amount);
    }

    private static int drop(int color, float amount) {
        return ColorUtils.blendARGB(color, Color.BLACK, amount);
    }

    private void fill(int color) {
        this.paint.setShader(null);
        this.paint.setStyle(Paint.Style.FILL);
        this.paint.setColor(color);
    }

    private void shade(Shader shader) {
        fill(Color.BLACK);
        this.paint.setShader(shader);
    }

    private void line(int color, float width) {
        fill(color);
        this.paint.setStyle(Paint.Style.STROKE);
        this.paint.setStrokeWidth(width);
    }

    @Override
    protected void onDraw(Canvas c) {
        PodStyle style = this.pod.style;
        PodStyle.Finish finish = this.pod.finish();
        if (this.pod.body.isEmpty()) {
            return;
        }
        if (this.pod.pad()) {
            picture(c, style, finish);
            return;
        }
        shell(c, style, finish);
        surround(c, style, finish);
        switch (style.controls) {
            case PodStyle.RING:
                ring(c, finish);
                break;
            case PodStyle.BUTTONS:
                buttons(c, finish);
                break;
            case PodStyle.CLICK:
                clickWheel(c, finish);
                break;
            case PodStyle.HOME:
                home(c, finish);
                break;
            default:
                break;
        }
    }

    private void shell(Canvas c, PodStyle style, PodStyle.Finish finish) {
        RectF body = this.pod.body;
        float u = this.pod.unit;
        float r = style.corner * u;
        int base = finish.body;
        if (style.shell == PodStyle.GLOSS) {
            shade(new LinearGradient(body.left, body.top, body.right, body.bottom,
                new int[]{lift(base, 0.25f), base, drop(base, 0.07f)}, new float[]{0.0f, 0.4f, 1.0f}, Shader.TileMode.CLAMP));
        } else if (style.shell == PodStyle.METAL) {
            shade(new LinearGradient(body.left, body.top, body.left, body.bottom,
                new int[]{lift(base, 0.22f), base, drop(base, 0.1f)}, new float[]{0.0f, 0.35f, 1.0f}, Shader.TileMode.CLAMP));
        } else {
            shade(new LinearGradient(body.left, 0.0f, body.right, 0.0f,
                new int[]{drop(base, 0.45f), drop(base, 0.08f), lift(base, 0.2f), base, base, drop(base, 0.1f), drop(base, 0.5f)},
                new float[]{0.0f, 0.07f, 0.17f, 0.34f, 0.72f, 0.92f, 1.0f}, Shader.TileMode.CLAMP));
        }
        c.drawRoundRect(body, r, r, this.paint);

        // A bright inner edge and a dark outer one make the case look solid.
        float edge = Math.max(1.5f, u * 0.006f);
        this.box.set(body);
        this.box.inset(edge * 1.2f, edge * 1.2f);
        line(ColorUtils.setAlphaComponent(Color.WHITE, style.shell == PodStyle.GLOSS ? 90 : 70), edge);
        c.drawRoundRect(this.box, r - edge, r - edge, this.paint);
        this.box.set(body);
        this.box.inset(edge / 2.0f, edge / 2.0f);
        line(drop(base, 0.4f), edge);
        c.drawRoundRect(this.box, r, r, this.paint);
    }

    private void surround(Canvas c, PodStyle style, PodStyle.Finish finish) {
        float u = this.pod.unit;
        RectF screen = this.pod.screen;
        if (style.controls == PodStyle.HOME) {
            // The front is one sheet of glass, set into the metal back.
            this.box.set(this.pod.body);
            this.box.inset(u * 0.022f, u * 0.022f);
            fill(finish.wheel);
            float r = (style.corner - 0.022f) * u;
            c.drawRoundRect(this.box, r, r, this.paint);
            line(drop(finish.wheel, 0.18f), Math.max(1.0f, u * 0.003f));
            c.drawRoundRect(this.box, r, r, this.paint);
            line(0x55000000, Math.max(1.0f, u * 0.004f));
            c.drawRect(screen, this.paint);
            return;
        }
        this.box.set(screen);
        this.box.inset(-style.frame * u, -style.frame * u);
        float r = (style.kind == PodStyle.MONO ? 0.012f : style.kind == PodStyle.TOUCH ? 0.05f : 0.022f) * u;
        fill(style.kind == PodStyle.MONO ? 0xFF4A4D50 : 0xFF060607);
        c.drawRoundRect(this.box, r, r, this.paint);
        line(ColorUtils.setAlphaComponent(Color.BLACK, 70), Math.max(1.0f, u * 0.004f));
        c.drawRoundRect(this.box, r, r, this.paint);
    }

    private void disc(Canvas c, float cx, float cy, float r, int color, float depth) {
        shade(new LinearGradient(0.0f, cy - r, 0.0f, cy + r, lift(color, depth), drop(color, depth), Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, r, this.paint);
    }

    private void edge(Canvas c, float cx, float cy, float r, int color, float width) {
        line(color, width);
        c.drawCircle(cx, cy, r, this.paint);
    }

    private void labels(Canvas c, String menu, float reach, float size, int color) {
        float x = this.pod.wheelX;
        float y = this.pod.wheelY;
        fill(color);
        this.paint.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        this.paint.setTextAlign(Paint.Align.CENTER);
        this.paint.setTextSize(size);
        this.paint.setLetterSpacing(0.03f);
        c.drawText(menu, x, y - reach + size * 0.36f, this.paint);
        float mark = size * 0.72f;
        PodIcons.skip(c, -1, x - reach, y, mark, this.paint);
        PodIcons.skip(c, 1, x + reach, y, mark, this.paint);
        PodIcons.playPause(c, x, y + reach, mark, this.paint);
    }

    private void clickWheel(Canvas c, PodStyle.Finish finish) {
        float x = this.pod.wheelX;
        float y = this.pod.wheelY;
        float r = this.pod.wheelR;
        float b = this.pod.buttonR;
        float thin = Math.max(1.0f, r * 0.008f);
        disc(c, x, y, r, finish.wheel, 0.03f);
        edge(c, x, y, r, ColorUtils.setAlphaComponent(Color.BLACK, 45), thin);
        disc(c, x, y, b, finish.button, 0.07f);
        edge(c, x, y, b, ColorUtils.setAlphaComponent(Color.BLACK, 60), thin * 1.4f);
        labels(c, "MENU", (r + b) / 2.0f + (r - b) * 0.12f, r * 0.155f, finish.label);
    }

    /**
     * The clip-on model is painted once, without the graphics chip, and then shown as a picture. Its light needs layered
     * gradients with many steps, and some graphics drivers fail on those.
     */
    private void picture(Canvas c, PodStyle style, PodStyle.Finish finish) {
        RectF body = this.pod.body;
        String key = finish.name + " " + body.toShortString();
        int left = (int) Math.floor(body.left) - 1;
        int top = (int) Math.floor(body.top - 0.02f * this.pod.unit) - 1;
        if (!key.equals(this.painted)) {
            this.picture = Bitmap.createBitmap((int) Math.ceil(body.right) + 1 - left, (int) Math.ceil(body.bottom) + 1 - top, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(this.picture);
            canvas.translate(-left, -top);
            clip(canvas, style, finish);
            pad(canvas, finish);
            this.painted = key;
        }
        c.drawBitmap(this.picture, left, top, null);
    }

    /** Colour from the top edge of the case to the bottom one. The middle button is lit the same way. */
    private void front(PodStyle.Finish finish) {
        RectF body = this.pod.body;
        shade(new LinearGradient(0.0f, body.top, 0.0f, body.bottom, finish.body, finish.button, Shader.TileMode.CLAMP));
    }

    private static int light(int amount) {
        return ColorUtils.setAlphaComponent(Color.WHITE, amount);
    }

    private static int dark(int amount) {
        return ColorUtils.setAlphaComponent(Color.BLACK, amount);
    }

    /** The clip-on case, seen from the front: flat, almost square corners, and sides that curve away. */
    private void clip(Canvas c, PodStyle style, PodStyle.Finish finish) {
        RectF body = this.pod.body;
        float u = this.pod.unit;
        float r = style.corner * u;
        // The voice button and the switch stand a little above the top edge.
        for (float at : new float[]{0.553f, 0.782f}) {
            float left = body.left + at * u;
            float right = left + 0.086f * u;
            shade(new LinearGradient(left, 0.0f, right, 0.0f,
                new int[]{0xFF4A4D52, 0xFF80848A, 0xFFC6CAD0, 0xFFB2B7BD, 0xFF6A6E74, 0xFF55595F, 0xFFB4B9BF, 0xFFCACED4, 0xFF6A6E74, 0xFF44474C},
                new float[]{0.0f, 0.08f, 0.16f, 0.3f, 0.38f, 0.62f, 0.72f, 0.86f, 0.93f, 1.0f}, Shader.TileMode.CLAMP));
            this.box.set(left, body.top - 0.0115f * u, right, body.top + 0.012f * u);
            c.drawRoundRect(this.box, 0.005f * u, 0.005f * u, this.paint);
        }
        front(finish);
        c.drawRoundRect(body, r, r, this.paint);
        // Light on both curved sides is added to the colour, so it stays vivid. Yellow is bright enough to need less.
        int[] glow = {0, 20, 60, 66, 48, 24, 6, 0, 0, 28, 58, 76, 56, 0};
        double less = 1.0 - Math.max(0.0, (ColorUtils.calculateLuminance(finish.button) - 0.32) / 0.4);
        for (int i = 0; i < glow.length; i++) {
            glow[i] = light((int) Math.round(glow[i] * less));
        }
        shade(new LinearGradient(body.left, 0.0f, body.right, 0.0f, glow,
            new float[]{0.007f, 0.01f, 0.014f, 0.019f, 0.034f, 0.05f, 0.065f, 0.08f, 0.964f, 0.972f, 0.98f, 0.988f, 0.992f, 0.996f}, Shader.TileMode.CLAMP));
        this.paint.setXfermode(ADD);
        c.drawRoundRect(body, r, r, this.paint);
        this.paint.setXfermode(null);
        shade(new LinearGradient(body.left, 0.0f, body.right, 0.0f,
            new int[]{dark(140), dark(70), dark(0), dark(0), dark(10), dark(40), dark(30), dark(0), dark(0), dark(115)},
            new float[]{0.0f, 0.006f, 0.01f, 0.5f, 0.915f, 0.946f, 0.956f, 0.964f, 0.994f, 1.0f}, Shader.TileMode.CLAMP));
        c.drawRoundRect(body, r, r, this.paint);
        fill(dark(95));
        this.box.set(body.left + r, body.bottom - Math.max(1.0f, 0.004f * u), body.right - r, body.bottom);
        c.drawRect(this.box, this.paint);
    }

    /** The ring is hollowed out: whichever side of it faces the light, from above and a little to the left, is the bright one. */
    private void hollow(Canvas c, int ring) {
        float x = this.pod.wheelX;
        float y = this.pod.wheelY;
        float r = this.pod.wheelR;
        float b = this.pod.buttonR;
        float dx = 0.4f * r;
        float dy = 0.92f * r;
        float in = b / r;
        boolean black = ColorUtils.calculateLuminance(ring) < 0.5;
        int tone = black ? 0xFFFFFF : 0x102030;
        fill(ring);
        c.drawCircle(x, y, r, this.paint);
        for (int side = 0; side < 2; side++) {
            boolean outer = side == 0;
            // On white the far side falls into shadow, on black the near side catches light.
            float strong = black ? 92 : outer ? 61 : 51;
            float[] steps = {0.0f, 0.03f, 0.12f, black ? 0.2f : 0.29f, black ? 0.5f : 0.56f, 1.0f};
            int[] fades = new int[steps.length];
            for (int i = 0; i < steps.length; i++) {
                fades[outer == black ? steps.length - 1 - i : i] = tone | Math.round(strong * steps[i]) << 24;
            }
            Shader fall = new LinearGradient(x - dx, y - dy, x + dx, y + dy, fades, null, Shader.TileMode.CLAMP);
            float mid = black ? (outer ? 1.0f - (1.0f - in) * 0.5f : in + (1.0f - in) * 0.5f) : (1.0f + in) / 2.0f;
            int half = black ? 0x20000000 : 0x80000000;
            Shader near = new RadialGradient(x, y, r,
                outer ? new int[]{0, 0, half, 0xFF000000} : new int[]{0xFF000000, 0xFF000000, half, 0},
                new float[]{0.0f, in, mid, 1.0f}, Shader.TileMode.CLAMP);
            shade(new ComposeShader(fall, near, PorterDuff.Mode.DST_IN));
            c.drawCircle(x, y, r, this.paint);
        }
    }

    /** The player without a screen: volume above and below, and play in the middle. */
    private void pad(Canvas c, PodStyle.Finish finish) {
        float x = this.pod.wheelX;
        float y = this.pod.wheelY;
        float r = this.pod.wheelR;
        float b = this.pod.buttonR;
        float thin = Math.max(1.0f, r * 0.007f);
        hollow(c, finish.wheel);
        edge(c, x, y, r, dark(70), thin);
        front(finish);
        c.drawCircle(x, y, b, this.paint);
        edge(c, x, y, b, dark(70), thin);

        fill(finish.label);
        float reach = r * 0.8f;
        float half = r * 0.0765f;
        float thick = r * 0.016f;
        c.drawRect(x - half, y - reach - thick, x + half, y - reach + thick, this.paint);
        c.drawRect(x - thick, y - reach - half, x + thick, y - reach + half, this.paint);
        c.drawRect(x - half, y + reach - thick, x + half, y + reach + thick, this.paint);
        for (int dir = -1; dir <= 1; dir += 2) {
            c.save();
            c.scale(dir, 1.0f, x, y);
            float at = x + r * 0.695f;
            float wide = r * 0.091f;
            PodIcons.triangle(c, at, y, wide, r * 0.113f, this.paint);
            PodIcons.triangle(c, at + r * 0.096f, y, wide, r * 0.113f, this.paint);
            c.drawRect(at + r * 0.192f, y - r * 0.0565f, at + r * 0.214f, y + r * 0.0565f, this.paint);
            c.restore();
        }
        // Printed on the metal: dark on silver, light grey on the colours, a darker one on yellow.
        double metal = ColorUtils.calculateLuminance(finish.button);
        boolean silver = ColorUtils.calculateLuminance(finish.wheel) < 0.5 && metal > 0.2;
        fill(silver ? 0xFF26282A : metal > 0.42 ? 0xFF8F979C : 0xFFB3BABE);
        PodIcons.triangle(c, x - r * 0.162f, y, r * 0.157f, r * 0.168f, this.paint);
        float tall = r * 0.0755f;
        c.drawRect(x + r * 0.061f, y - tall, x + r * 0.096f, y + tall, this.paint);
        c.drawRect(x + r * 0.147f, y - tall, x + r * 0.182f, y + tall, this.paint);
    }

    /** The first model: a wheel that turns, inside a ring of four buttons. */
    private void ring(Canvas c, PodStyle.Finish finish) {
        float x = this.pod.wheelX;
        float y = this.pod.wheelY;
        float r = this.pod.wheelR;
        float inner = r * 0.79f;
        float b = this.pod.buttonR;
        int groove = drop(finish.body, 0.34f);
        float thin = Math.max(1.5f, r * 0.011f);
        disc(c, x, y, r, finish.wheel, 0.05f);
        line(groove, thin);
        for (int i = 0; i < 4; i++) {
            double a = Math.toRadians(45 + i * 90);
            float cos = (float) Math.cos(a);
            float sin = (float) Math.sin(a);
            c.drawLine(x + cos * inner, y + sin * inner, x + cos * r, y + sin * r, this.paint);
        }
        edge(c, x, y, r, groove, thin);
        // The turning part dips towards the middle.
        shade(new LinearGradient(x, y - inner, x, y + inner, drop(finish.wheel, 0.07f), lift(finish.wheel, 0.5f), Shader.TileMode.CLAMP));
        c.drawCircle(x, y, inner, this.paint);
        edge(c, x, y, inner, groove, thin);
        disc(c, x, y, b, finish.button, 0.05f);
        edge(c, x, y, b, groove, thin);
        labels(c, "menu", (r + inner) / 2.0f, r * 0.1f, finish.label);
    }

    /** The third generation: four lit touch buttons in a row above a plain wheel. */
    private void buttons(Canvas c, PodStyle.Finish finish) {
        float x = this.pod.wheelX;
        float y = this.pod.wheelY;
        float r = this.pod.wheelR;
        float b = this.pod.buttonR;
        float thin = Math.max(1.0f, r * 0.01f);
        shade(new RadialGradient(x, y, r, new int[]{lift(finish.wheel, 0.3f), finish.wheel, drop(finish.wheel, 0.1f)},
            new float[]{0.0f, 0.86f, 1.0f}, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, r, this.paint);
        edge(c, x, y, r, drop(finish.body, 0.16f), thin);
        disc(c, x, y, b, finish.button, 0.05f);
        edge(c, x, y, b, drop(finish.body, 0.2f), thin);
        float d = this.pod.keyR;
        for (int i = 0; i < 4; i++) {
            float kx = this.pod.keyX[i];
            float ky = this.pod.keyY;
            disc(c, kx, ky, d, drop(finish.body, 0.02f), 0.05f);
            edge(c, kx, ky, d, drop(finish.body, 0.16f), thin);
            shade(new RadialGradient(kx, ky, d * 0.85f, ColorUtils.setAlphaComponent(finish.label, 60), ColorUtils.setAlphaComponent(finish.label, 0), Shader.TileMode.CLAMP));
            c.drawCircle(kx, ky, d * 0.85f, this.paint);
            fill(finish.label);
            float s = d * 0.36f;
            if (i == 0) {
                PodIcons.skip(c, -1, kx, ky, s, this.paint);
            } else if (i == 1) {
                this.paint.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
                this.paint.setTextAlign(Paint.Align.CENTER);
                this.paint.setLetterSpacing(0.02f);
                this.paint.setTextSize(d * 0.46f);
                c.drawText("MENU", kx, ky + d * 0.165f, this.paint);
            } else if (i == 2) {
                PodIcons.playPause(c, kx, ky, s, this.paint);
            } else {
                PodIcons.skip(c, 1, kx, ky, s, this.paint);
            }
        }
    }

    private void home(Canvas c, PodStyle.Finish finish) {
        float x = this.pod.wheelX;
        float y = this.pod.wheelY;
        float r = this.pod.wheelR;
        disc(c, x, y, r, finish.wheel, 0.06f);
        edge(c, x, y, r, finish.label, Math.max(1.5f, r * 0.05f));
        edge(c, x, y, r * 0.4f, finish.label, Math.max(1.5f, r * 0.07f));
    }
}
