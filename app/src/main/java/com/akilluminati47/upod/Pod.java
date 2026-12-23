package com.akilluminati47.upod;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import java.util.ArrayList;
import java.util.List;

/**
 * Dresses the player as one of the generations in {@link PodStyle}. The app's own menus, playback and wheel
 * handling keep running underneath; this places them on a drawn body and shows them on a drawn screen.
 */
final class Pod {
    private static final String PREFS = "uPodSettings";

    final PodStyle style;
    final RectF body = new RectF();
    final RectF screen = new RectF();
    final float[] keyX = new float[4];
    float keyY;
    float keyR;
    float unit;
    float wheelX;
    float wheelY;
    float wheelR;
    float buttonR;

    private final MainActivity act;
    private final PodBody shell;
    private final PodScreen display;
    private final View bezel;
    private final FrameLayout wheel;
    private final TextView status;
    private final View homeButton;

    // Only for the player without a screen.
    private TextView settings;
    private LinearLayout sheet;
    private TextView sheetTitle;
    private ArrayAdapter<String> sheetRows;

    static PodStyle chosen(Context context) {
        return PodStyle.byId(prefs(context).getString("podStyle", ""));
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** Rows of the Style menu. The first is uPod's own look. */
    static List<String> names(Context context) {
        PodStyle now = chosen(context);
        List<String> names = new ArrayList<>();
        names.add((now == null ? "\u2713 " : "  ") + "uPod");
        for (PodStyle style : PodStyle.ALL) {
            names.add((style == now ? "\u2713 " : "  ") + style.name);
        }
        return names;
    }

    static void choose(MainActivity act, int row) {
        String id = row <= 0 || row > PodStyle.ALL.length ? "" : PodStyle.ALL[row - 1].id;
        PodStyle now = chosen(act);
        if (id.equals(now == null ? "" : now.id)) {
            return;
        }
        prefs(act).edit().putString("podStyle", id).apply();
        act.recreate();
    }

    static String styleLabel(Context context) {
        PodStyle now = chosen(context);
        return "Style: " + (now == null ? "uPod" : now.name);
    }

    private static int finishIndex(Context context, PodStyle style) {
        int i = prefs(context).getInt("podFinish_" + style.id, 0);
        return i >= 0 && i < style.finishes.length ? i : 0;
    }

    /** The body colour row, or null when the generation came in one colour only. */
    static String finishLabel(Context context) {
        PodStyle now = chosen(context);
        if (now == null || now.finishes.length < 2) {
            return null;
        }
        return "Body Color: " + now.finishes[finishIndex(context, now)].name;
    }

    PodStyle.Finish finish() {
        return finish(this.act, this.style);
    }

    static PodStyle.Finish finish(Context context, PodStyle style) {
        return style.finishes[finishIndex(context, style)];
    }

    void nextFinish() {
        int next = (finishIndex(this.act, this.style) + 1) % this.style.finishes.length;
        prefs(this.act).edit().putInt("podFinish_" + this.style.id, next).apply();
        this.shell.invalidate();
        this.display.invalidate();
    }

    /** Returns the chosen style's player, or null for uPod's own look. */
    static Pod attach(MainActivity act) {
        PodStyle style = chosen(act);
        return style == null ? null : new Pod(act, style);
    }

    private Pod(final MainActivity act, PodStyle style) {
        this.act = act;
        this.style = style;
        FrameLayout background = act.findViewById(R.id.mainBackground);
        act.findViewById(R.id.deck).setVisibility(View.GONE);
        this.bezel = act.findViewById(R.id.screenBezel);
        this.wheel = act.findViewById(R.id.wheelContainer);
        this.status = act.findViewById(R.id.statusText);

        FrameLayout stage = new FrameLayout(act);
        background.addView(stage, new FrameLayout.LayoutParams(-1, -1));
        this.shell = new PodBody(act, this);
        stage.addView(this.shell, new FrameLayout.LayoutParams(-1, -1));
        for (View view : new View[]{this.bezel, this.wheel}) {
            ((ViewGroup) view.getParent()).removeView(view);
            stage.addView(view, new FrameLayout.LayoutParams(0, 0));
        }

        this.bezel.setBackground(null);
        this.bezel.setPadding(0, 0, 0, 0);
        View panel = act.findViewById(R.id.screenPanel);
        panel.getLayoutParams().height = ViewGroup.LayoutParams.MATCH_PARENT;
        ((View) act.findViewById(R.id.screenTitle).getParent()).setVisibility(View.GONE);
        GradientDrawable off = new GradientDrawable();
        off.setColor(Color.BLACK);
        panel.setBackground(off);

        this.display = new PodScreen(act, style);
        FrameLayout content = (FrameLayout) act.findViewById(R.id.screenMenu).getParent();
        content.addView(this.display, new FrameLayout.LayoutParams(-1, -1));

        this.wheel.setBackground(null);
        TextView select = act.findViewById(R.id.wheelSelect);
        select.setBackground(null);
        select.setText("");
        select.setContentDescription("Select");
        int[] labels = {R.id.wheelPrevious, R.id.wheelMenu, R.id.wheelPlay, R.id.wheelNext};
        String[] names = {"Previous", "Menu", "Play or pause", "Next"};
        for (int i = 0; i < labels.length; i++) {
            final TextView label = act.findViewById(labels[i]);
            label.setText("");
            label.setContentDescription(names[i]);
            if (pad() && (i == 1 || i == 2)) {
                label.setVisibility(View.GONE);
            } else if (style.controls != PodStyle.BUTTONS) {
                // The wheel itself knows which side was pressed. Screen readers get the four as actions instead.
                label.setVisibility(View.GONE);
                ViewCompat.addAccessibilityAction(this.wheel, names[i], (view, arguments) -> label.performClick());
            }
        }
        this.wheel.setContentDescription("Click wheel");
        this.wheel.setVisibility(hasWheel() ? View.VISIBLE : View.GONE);

        if (pad()) {
            select.setContentDescription("Play or pause");
            this.wheel.setContentDescription("Player");
            ViewCompat.addAccessibilityAction(this.wheel, "Volume up", (view, arguments) -> act.volume(1));
            ViewCompat.addAccessibilityAction(this.wheel, "Volume down", (view, arguments) -> act.volume(-1));
            this.bezel.setVisibility(View.GONE);
            this.settings = word("Settings", 17);
            this.settings.setOnClickListener(view -> act.openSettings());
            stage.addView(this.settings, new FrameLayout.LayoutParams(0, 0));
        }

        this.homeButton = new View(act);
        this.homeButton.setContentDescription("Home");
        this.homeButton.setVisibility(style.controls == PodStyle.HOME ? View.VISIBLE : View.GONE);
        this.homeButton.setOnClickListener(view -> act.goHome());
        stage.addView(this.homeButton, new FrameLayout.LayoutParams(0, 0));

        if (pad()) {
            stage.addView(sheet(), new FrameLayout.LayoutParams(-1, -1));
        }
    }

    private TextView word(String text, int size) {
        TextView word = new TextView(this.act);
        word.setText(text);
        word.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
        word.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        word.setGravity(Gravity.CENTER);
        return word;
    }

    /** Settings as a plain list over everything. It is only there while it's used. */
    private View sheet() {
        float dp = this.act.getResources().getDisplayMetrics().density;
        this.sheet = new LinearLayout(this.act);
        this.sheet.setOrientation(LinearLayout.VERTICAL);
        this.sheet.setBackgroundColor(Color.WHITE);
        this.sheet.setClickable(true);
        this.sheet.setVisibility(View.GONE);
        FrameLayout top = new FrameLayout(this.act);
        this.sheetTitle = word("", 20);
        this.sheetTitle.setTextColor(0xFF101216);
        top.addView(this.sheetTitle, new FrameLayout.LayoutParams(-2, -1, Gravity.LEFT));
        TextView done = word("Done", 17);
        done.setTextColor(0xFF136FCC);
        done.setOnClickListener(view -> this.act.goBack());
        top.addView(done, new FrameLayout.LayoutParams(-2, -1, Gravity.RIGHT));
        for (TextView word : new TextView[]{this.sheetTitle, done}) {
            word.setPadding(Math.round(20 * dp), 0, Math.round(20 * dp), 0);
        }
        this.sheet.addView(top, new LinearLayout.LayoutParams(-1, Math.round(60 * dp)));
        ListView list = new ListView(this.act);
        this.sheetRows = new ArrayAdapter<String>(this.act, android.R.layout.simple_list_item_1) {
            @Override
            public View getView(int position, View old, ViewGroup parent) {
                TextView row = (TextView) super.getView(position, old, parent);
                row.setTextColor(0xFF101216);
                row.setPadding(Math.round(20 * dp), 0, Math.round(20 * dp), 0);
                return row;
            }
        };
        list.setAdapter(this.sheetRows);
        list.setOnItemClickListener((parent, view, position, id) -> this.act.selectItem(position));
        this.sheet.addView(list, new LinearLayout.LayoutParams(-1, 0, 1.0f));
        return this.sheet;
    }

    /** True for the player without a screen: play in the middle, volume above and below, and Settings as a word under it. */
    boolean pad() {
        return this.style.controls == PodStyle.PAD;
    }

    boolean hasWheel() {
        return this.style.controls != PodStyle.HOME && this.style.controls != PodStyle.NONE;
    }

    /** True where the wheel only turns, and pressing is done with separate buttons. */
    boolean separateButtons() {
        return this.style.controls == PodStyle.BUTTONS;
    }

    /** True if a touch, measured from the middle of the wheel, is outside it. */
    boolean offWheel(float distance) {
        return distance > this.wheelR * 1.06f;
    }

    void show(PodState state) {
        if (pad()) {
            boolean open = !"Now Playing".equals(state.menu);
            this.sheet.setVisibility(open ? View.VISIBLE : View.GONE);
            if (open) {
                this.sheetTitle.setText(state.title);
                this.sheetRows.setNotifyOnChange(false);
                this.sheetRows.clear();
                this.sheetRows.addAll(state.items);
                this.sheetRows.notifyDataSetChanged();
            }
            ink();
            return;
        }
        boolean video = "VideoPlay".equals(state.menu);
        this.display.setVisibility(video ? View.GONE : View.VISIBLE);
        this.display.show(state);
        if ("Music".equals(state.menu) && (this.style.kind == PodStyle.SPLIT || this.style.kind == PodStyle.TALL)) {
            Covers.load(this.act, this.act.library(), this.display::invalidate);
        }
    }

    void progress(int position, int duration) {
        this.display.progress(position, duration);
    }

    /** Shows the letter the list has jumped to. */
    void letter(String letter) {
        this.display.letter(letter);
    }

    void refresh() {
        this.display.invalidate();
    }

    private static void put(View view, float left, float top, float width, float height) {
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(Math.round(width), Math.round(height), Gravity.TOP | Gravity.LEFT);
        params.leftMargin = Math.round(left);
        params.topMargin = Math.round(top);
        view.setLayoutParams(params);
    }

    /** Space hidden behind a camera cutout, beyond the margin the app already leaves. */
    private Rect cutout() {
        Rect hidden = new Rect();
        View root = this.act.findViewById(R.id.mainBackground);
        WindowInsetsCompat insets = ViewCompat.getRootWindowInsets(root);
        if (insets != null) {
            Insets cut = insets.getInsets(WindowInsetsCompat.Type.displayCutout());
            int[] at = new int[2];
            root.getLocationInWindow(at);
            View window = root.getRootView();
            hidden.left = Math.max(0, cut.left - at[0]);
            hidden.top = Math.max(0, cut.top - at[1]);
            hidden.right = Math.max(0, cut.right - (window.getWidth() - at[0] - root.getWidth()));
            hidden.bottom = Math.max(0, cut.bottom - (window.getHeight() - at[1] - root.getHeight()));
        }
        return hidden;
    }

    void layout(int width, int height) {
        float dp = this.act.getResources().getDisplayMetrics().density;
        Rect hidden = cutout();
        RectF area = new RectF(hidden.left + 4 * dp, hidden.top + 4 * dp, width - hidden.right - 4 * dp, height - hidden.bottom - 4 * dp);
        boolean wide = area.width() > area.height();
        if (pad()) {
            clip(area, dp, wide);
            return;
        }
        if (wide && hasWheel()) {
            besides(area, dp);
        } else {
            whole(area, wide);
        }

        put(this.bezel, this.screen.left, this.screen.top, this.screen.width(), this.screen.height());
        View panel = this.act.findViewById(R.id.screenPanel);
        panel.getLayoutParams().height = Math.round(this.screen.height());
        panel.requestLayout();
        if (hasWheel()) {
            placeWheel();
        }
        put(this.homeButton, this.wheelX - this.wheelR * 1.3f, this.wheelY - this.wheelR * 1.3f, this.wheelR * 2.6f, this.wheelR * 2.6f);
        this.shell.invalidate();
    }

    /** Settings can be read on any background. The app works out the colour for it. */
    private void ink() {
        this.settings.setTextColor(this.status.getCurrentTextColor());
        this.settings.setShadowLayer(this.status.getShadowRadius(), 0.0f, 0.0f, this.status.getShadowColor());
    }

    /** The player without a screen: a little smaller than the others, with Settings under it, or beside it sideways. */
    private void clip(RectF area, float dp, boolean wide) {
        float word = 52 * dp;
        float gap = 18 * dp;
        float w = wide ? area.height() * 0.92f / this.style.ratio : Math.min(area.width() * 0.84f, (area.height() - 2 * (word + gap)) / this.style.ratio);
        float h = w * this.style.ratio;
        this.body.set(area.centerX() - w / 2.0f, area.centerY() - h / 2.0f, area.centerX() + w / 2.0f, area.centerY() + h / 2.0f);
        this.unit = w;
        this.wheelX = this.body.centerX();
        this.wheelY = this.body.top + this.style.wheelY * w;
        this.wheelR = this.style.wheelD * w / 2.0f;
        this.buttonR = this.style.buttonD * w / 2.0f;
        placeWheel();
        float room = 130 * dp;
        if (wide) {
            put(this.settings, this.body.right + gap, area.centerY() - word / 2.0f, room, word);
        } else {
            put(this.settings, area.centerX() - room / 2.0f, this.body.bottom + gap, room, word);
        }
        ink();
        this.sheet.setPadding(Math.round(area.left), Math.round(area.top), 0, 0);
        this.shell.invalidate();
    }

    /** The whole player at its real proportions. */
    private void whole(RectF area, boolean wide) {
        // The last touch model can lie on its side; everything else stays upright.
        boolean turned = wide && this.style.controls == PodStyle.HOME;
        float tall = turned ? 1.0f / this.style.ratio : this.style.ratio;
        float w = Math.min(area.width(), area.height() / tall);
        float h = w * tall;
        float left = area.centerX() - w / 2.0f;
        float top = area.top + (area.height() - h) / 2.0f;
        this.body.set(left, top, left + w, top + h);
        this.unit = turned ? h : w;
        float u = this.unit;
        float sw = snap(this.style.screenW * u);
        float sh = sw * this.style.vh / this.style.vw;
        if (turned) {
            float x = left + this.style.screenTop * u;
            float y = top + (h - sw) / 2.0f;
            this.screen.set(x, y, x + sh, y + sw);
            this.wheelX = left + this.style.wheelY * u;
            this.wheelY = top + h / 2.0f;
        } else {
            float x = left + (w - sw) / 2.0f;
            float y = top + this.style.screenTop * u;
            this.screen.set(x, y, x + sw, y + sh);
            this.wheelX = left + w / 2.0f;
            this.wheelY = top + this.style.wheelY * u;
        }
        this.wheelR = this.style.wheelD * u / 2.0f;
        this.buttonR = this.style.buttonD * u / 2.0f;
        this.keyR = 0.088f * u;
        this.keyY = top + 0.815f * u;
        float[] across = {0.17f, 0.39f, 0.61f, 0.83f};
        for (int i = 0; i < 4; i++) {
            this.keyX[i] = left + across[i] * w;
        }
    }

    /** Sideways: the same screen and wheel next to each other on one case, so both stay big enough to use. */
    private void besides(RectF area, float dp) {
        this.body.set(area);
        float w = area.width();
        float h = area.height();
        this.unit = h;
        float edge = (this.style.frame + 0.05f) * h;
        float sh = h - 2 * edge;
        float sw = snap(Math.min(sh * this.style.vw / this.style.vh, w * 0.56f));
        sh = sw * this.style.vh / this.style.vw;
        float room = separateButtons() ? 0.6f : 0.76f;
        this.wheelR = Math.min(h * room, w * 0.36f) / 2.0f;
        this.buttonR = this.wheelR * this.style.buttonD / this.style.wheelD;
        // Share the spare width out evenly around the screen and the wheel.
        float gap = (w - sw - 2 * this.wheelR) / 3.0f;
        float x = area.left + gap;
        float y = area.top + (h - sh) / 2.0f;
        this.screen.set(x, y, x + sw, y + sh);
        this.wheelX = area.right - gap - this.wheelR;
        this.wheelY = area.centerY();
        if (separateButtons()) {
            this.keyR = h * 0.075f;
            this.keyY = area.top + h * 0.13f;
            this.wheelY = area.top + h * 0.24f + this.wheelR + h * 0.03f;
            for (int i = 0; i < 4; i++) {
                this.keyX[i] = this.wheelX + (i - 1.5f) * this.keyR * 2.5f;
            }
        }
    }

    /** Black and white screens get a whole number of pixels per dot, so the lettering stays sharp. */
    private float snap(float width) {
        if (this.style.kind != PodStyle.MONO) {
            return width;
        }
        return Math.max(1.0f, (float) Math.floor(width / this.style.vw)) * this.style.vw;
    }

    private void placeWheel() {
        TextView select = this.act.findViewById(R.id.wheelSelect);
        float r = this.wheelR;
        float b = this.buttonR;
        float left = this.wheelX - r;
        float top = this.wheelY - r;
        float right = this.wheelX + r;
        if (separateButtons()) {
            left = Math.min(left, this.keyX[0] - this.keyR);
            right = Math.max(right, this.keyX[3] + this.keyR);
            top = this.keyY - this.keyR;
            int[] keys = {R.id.wheelPrevious, R.id.wheelMenu, R.id.wheelPlay, R.id.wheelNext};
            for (int i = 0; i < 4; i++) {
                put(this.act.findViewById(keys[i]), this.keyX[i] - this.keyR - left, 0.0f, this.keyR * 2, this.keyR * 2);
            }
        }
        put(this.wheel, left, top, right - left, this.wheelY + r - top);
        put(select, this.wheelX - b - left, this.wheelY - b - top, b * 2, b * 2);
    }
}
