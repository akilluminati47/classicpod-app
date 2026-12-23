package com.akilluminati47.upod;

import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.ServiceConnection;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.media.MediaPlayer;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.ColorUtils;
import androidx.core.view.ViewCompat;
import com.akilluminati47.upod.MusicPlaybackService;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import kotlin.Lazy;
import kotlin.LazyKt;
import kotlin.Pair;
import kotlin.Unit;
import kotlin.collections.CollectionsKt;
import kotlin.jvm.functions.Function0;
import kotlin.jvm.functions.Function1;
import kotlin.jvm.internal.Intrinsics;
import kotlin.jvm.internal.Ref;
import kotlin.ranges.RangesKt;
import kotlin.text.StringsKt;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public final class MainActivity extends AppCompatActivity implements MediaPlayer.OnCompletionListener, MediaPlayer.OnErrorListener, View.OnLongClickListener, View.OnTouchListener {
    private final ActivityResultLauncher<Uri> folderPicker;
    private float lastWheelAngle;
    private View mainBackground;
    private Uri musicFolderUri;
    MusicPlaybackService musicService;
    /** The chosen iPod style, or null while uPod's own look is used. */
    Pod pod;
    private Search search;
    /** Details of the playing song, or null until they have been read. */
    private SongInfo songInfo;
    private LinearLayout nowPlayingLayout;
    private TextView npArtist;
    private ImageView npArtwork;
    private TextView npDuration;
    private TextView npElapsed;
    private SeekBar npProgress;
    private TextView npSongTitle;
    private final BroadcastReceiver playbackReceiver;
    private boolean receiverRegistered;
    private TextView screenFooter;
    private TextView screenMenu;
    private View screenPanel;
    private TextView screenTitle;
    private int selectedIndex;
    private String selectedPlaylistName;
    private boolean serviceBound;
    private boolean playerStarted;
    private final ServiceConnection serviceConnection;
    private TextView statusText;
    private float tapX;
    private float tapY;
    private boolean userSeeking;
    private int vidIndex;
    private int vidPos;
    private String vidUri;
    private VideoView videoView;
    private ArrayList videos;
    private View wheelContainer;
    private TextView wheelMenuText;
    private TextView wheelNextText;
    private TextView wheelPlayText;
    private TextView wheelPreviousText;
    private float wheelRotationAccumulator;
    private TextView wheelSelectText;
    private boolean wheelTracking;
    private String currentMenu = "Music";
    private List<Song> songs = new ArrayList<>();
    private List<String> songTitles = new ArrayList<>();
    /** What the screen says instead of rows. */
    private String emptyText = "";
    // The rows of Add / Remove Songs, kept until the playlist or the library changes.
    private List<String> addRows;
    private List<Song> addRowsOf;
    private String addRowsFor;
    private int addRowsCount;
    private boolean unreadable;
    /** The full player that was last mentioned, so it is said once and not every time the folder is read. */
    private static String toldFull;
    /** The music folder is being chosen again to turn Individual Storage on. */
    private static boolean wantsIndividual;
    // How the wheel is being spun, for jumping by letter.
    private long stepAt;
    private int stepWay;
    private int fastSteps;
    private TextView letterView;
    private Toast skipped;
    private int songIndex = -1;
    private final LinkedHashMap<String, List<Song>> playlists = new LinkedHashMap<>();
    private List<Song> activeQueue = CollectionsKt.emptyList();
    private int activeQueueIndex = -1;
    private final float wheelDegreesPerStep = 25.0f;
    /** Steps closer together than this count as a fast spin. */
    private static final long FAST_STEP_MS = 75;
    /** About one turn of the wheel. */
    private static final int FAST_STEPS = 14;
    private static final int LONG_LIST = 60;
    private static final long LETTER_MS = 700;
    /** Rows put in the list on each side of the selected one. More than fit on any screen. */
    private static final int ROWS_AROUND = 24;
    private int currentBrightness = 213;
    final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable progressUpdater = new Runnable() {
        @Override
        public void run() {
            if (Intrinsics.areEqual(MainActivity.this.currentMenu, "Now Playing")) {
                MainActivity.this.refreshProgress();
            }
            MainActivity.this.handler.postDelayed(this, 250L);
        }
    };
    private final OnBackPressedCallback backCallback = new OnBackPressedCallback(false) {
        @Override
        public void handleOnBackPressed() {
            goBack();
        }
    };
    private final Noisy noisy = new Noisy(new Runnable() {
        @Override
        public void run() {
            VideoView videoView = MainActivity.this.videoView;
            if (videoView != null && videoView.getVisibility() == View.VISIBLE && videoView.isPlaying()) {
                videoView.pause();
            }
        }
    });
    private final Lazy prefs = LazyKt.lazy(new Function0() {
        @Override
        public final Object invoke() {
            return MainActivity.this.getSharedPreferences("uPodSettings", 0);
        }
    });
    private final Library.Listener libraryListener = new Library.Listener() {
        @Override
        public void onSongs(List<Song> songs, boolean complete) {
            showLibrary(songs, complete);
        }

        @Override
        public void onSearching(int found) {
            libraryStatus("Looking for music: " + found + " songs");
        }

        @Override
        public void onUnreadable() {
            unreadable = true;
            showLibrary(new ArrayList<Song>(), true);
        }

        @Override
        public void onTags() {
            refill(new Runnable() {
                @Override
                public void run() {
                    Meta.changed();
                }
            });
        }
    };
    private final Runnable letterGone = new Runnable() {
        @Override
        public void run() {
            letterView.setVisibility(View.GONE);
        }
    };

    private final boolean handleWheelRotation(MotionEvent event, View wheel, View center) {
        float x = event.getX() - (center.getLeft() + (center.getWidth() / 2.0f));
        float y = event.getY() - (center.getTop() + (center.getHeight() / 2.0f));
        if (((float) Math.sqrt((x * x) + (y * y))) < (center.getWidth() / 2.0f) + 8.0f) {
            this.wheelTracking = false;
            this.wheelRotationAccumulator = 0.0f;
            return false;
        }
        if (this.pod != null && event.getActionMasked() == MotionEvent.ACTION_DOWN && this.pod.offWheel((float) Math.sqrt((x * x) + (y * y)))) {
            return false;
        }
        switch (event.getActionMasked()) {
            case 0:
                this.lastWheelAngle = (float) Math.toDegrees(Math.atan2(y, x));
                this.wheelRotationAccumulator = 0.0f;
                this.wheelTracking = true;
                this.tapX = event.getX();
                this.tapY = event.getY();
                return true;
            case 1:
                boolean z = this.wheelTracking;
                this.wheelTracking = false;
                this.wheelRotationAccumulator = 0.0f;
                if (z && (this.pod == null || !this.pod.separateButtons())) {
                    float x2 = event.getX() - this.tapX;
                    float y2 = event.getY() - this.tapY;
                    float f = (x2 * x2) + (y2 * y2);
                    float width = center.getWidth() / 8.0f;
                    if (f <= width * width) {
                        if (Math.abs(y) > Math.abs(x)) {
                            if (pad()) {
                                volume(y < 0.0f ? 1 : -1);
                            } else if (y < 0.0f) {
                                goBack();
                            } else {
                                togglePlayback();
                            }
                        } else if (x < 0.0f) {
                            onCreate$lambda$1(this, wheel);
                        } else {
                            onCreate$lambda$2(this, wheel);
                        }
                    }
                }
                wheel.performClick();
                return true;
            case 2:
                if (pad()) {
                    // This one doesn't turn.
                    return true;
                }
                if (!this.wheelTracking) {
                    this.lastWheelAngle = (float) Math.toDegrees(Math.atan2(y, x));
                    this.wheelRotationAccumulator = 0.0f;
                    this.wheelTracking = true;
                    this.tapX = -1.0E9f;
                    return true;
                }
                float degrees = (float) Math.toDegrees(Math.atan2(y, x));
                float f2 = degrees - this.lastWheelAngle;
                if (f2 > 180.0f) {
                    f2 -= 360.0f;
                }
                if (f2 < -180.0f) {
                    f2 += 360.0f;
                }
                this.wheelRotationAccumulator += f2;
                this.lastWheelAngle = degrees;
                while (true) {
                    float f3 = this.wheelRotationAccumulator;
                    Objects.requireNonNull(this);
                    if (f3 >= 25.0f) {
                        moveSelection(1);
                        this.tapX = -1.0E9f;
                        float f4 = this.wheelRotationAccumulator;
                        Objects.requireNonNull(this);
                        this.wheelRotationAccumulator = f4 - 25.0f;
                    } else {
                        while (true) {
                            float f5 = this.wheelRotationAccumulator;
                            Objects.requireNonNull(this);
                            if (f5 > -25.0f) {
                                return true;
                            }
                            moveSelection(-1);
                            this.tapX = -1.0E9f;
                            float f6 = this.wheelRotationAccumulator;
                            Objects.requireNonNull(this);
                            this.wheelRotationAccumulator = f6 + 25.0f;
                        }
                    }
                }
            case 3:
                this.wheelTracking = false;
                this.wheelRotationAccumulator = 0.0f;
                return true;
            default:
                return this.wheelTracking;
        }
    }

    private final void metaOpen(int i) {
        ArrayList arrayListCats = Meta.cats(i, this.songs);
        int i2 = this.selectedIndex;
        if (i2 < 0 || i2 >= arrayListCats.size()) {
            return;
        }
        String str = (String) arrayListCats.get(i2);
        Meta.kind = i;
        Meta.key = str;
        Meta.backIdx = i2;
        showMenu("MetaList");
        TextView textView = this.screenTitle;
        if (textView != null) {
            textView.setText(str);
        }
    }

    private final void metaPlay() {
        ArrayList arrayListSongsFor = Meta.songsFor(Meta.kind, Meta.key, this.songs);
        int i = this.selectedIndex;
        if (i < 0 || i >= arrayListSongsFor.size()) {
            return;
        }
        startQueue(arrayListSongsFor, i);
        this.selectedPlaylistName = null;
        showMenu("Now Playing");
    }

    private final void nowPlayingShuffle() {
        Snd.toggleShuffle(this);
        MusicPlaybackService musicPlaybackService = this.musicService;
        if (musicPlaybackService != null) {
            musicPlaybackService.reshuffle();
        }
        Toast.makeText(this, Snd.slabel(this), 0).show();
    }

    private final void npSeek(int i) {
        Fit.seek(this, i);
    }

    static final void renderItems$lambda$1(MainActivity mainActivity, List list) {
        TextView textView = mainActivity.screenMenu;
        if (textView != null) {
            Skin.scroll(textView, list, mainActivity.selectedIndex);
        }
    }

    private final void resumeState(Bundle bundle) {
        int i;
        TextView textView;
        String string = "Music";
        showMenu("Music");
        try {
            SharedPreferences sharedPreferences = getSharedPreferences("uPodSettings", 0);
            String string2 = sharedPreferences.getString("navMenu", null);
            if (string2 != null) {
                int i2 = sharedPreferences.getInt("navIdx", 0);
                if (string2.equals("VideoPlay")) {
                    string = "Videos";
                    i = sharedPreferences.getInt("navVid", 0);
                } else {
                    if (string2.equals("AddSongs")) {
                        string2 = "PlaylistDetail";
                        i2 = 0;
                    }
                    if (string2.equals("Main")) {
                        string2 = "Music";
                        i2 = 0;
                    }
                    if (string2.equals("Now Playing") && bundle == null) {
                        openHome("Now Playing");
                        return;
                    }
                    if (string2.equals("Search")) {
                        String typed = bundle == null ? null : bundle.getString("search");
                        if (typed == null) {
                            openHome("Search");
                            return;
                        }
                        showMenu("Search");
                        this.search.restore(typed, i2);
                        return;
                    }
                    if (string2.equals("PlaylistDetail")) {
                        String string22 = sharedPreferences.getString("navPl", null);
                        if (string22 != null && this.playlists.containsKey(string22)) {
                            this.selectedPlaylistName = string22;
                        } else {
                            i2 = 0;
                            string2 = "Playlists";
                        }
                    }
                    if (string2.equals("MetaList")) {
                        String string3 = sharedPreferences.getString("navKey", null);
                        if (string3 == null) {
                            i = 0;
                        } else {
                            Meta.key = string3;
                            Meta.kind = sharedPreferences.getInt("navKind", 0);
                            Meta.backIdx = sharedPreferences.getInt("navBack", 0);
                        }
                    }
                    string = string2;
                    i = i2;
                }
                showMenu(string);
                this.selectedIndex = i;
                if (string.equals("MetaList") && (textView = this.screenTitle) != null) {
                    textView.setText(Meta.key);
                }
                renderItems();
            }
        } catch (Throwable th) {
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("search", this.search.typed());
    }

    /** Goes to the first menu with one of its rows selected. */
    private void openHome(String row) {
        showMenu("Music");
        this.selectedIndex = Math.max(0, menuItems().indexOf(row));
        renderItems();
    }

    private final void saveNav() {
        try {
            String str = this.currentMenu;
            if (str != null) {
                SharedPreferences.Editor editorEdit = getSharedPreferences("uPodSettings", 0).edit();
                editorEdit.putString("navMenu", str);
                editorEdit.putInt("navIdx", this.selectedIndex);
                editorEdit.putString("navPl", this.selectedPlaylistName);
                editorEdit.putString("navKey", Meta.key);
                editorEdit.putInt("navKind", Meta.kind);
                editorEdit.putInt("navBack", Meta.backIdx);
                editorEdit.putInt("navVid", this.vidIndex);
                editorEdit.apply();
            }
        } catch (Throwable th) {
        }
    }

    private final VideoView vidEnsureView() {
        VideoView videoView = this.videoView;
        if (videoView != null) {
            return videoView;
        }
        VideoView videoView2 = new AwakeVideoView(this);
        ((ViewGroup) this.screenMenu.getParent()).addView(videoView2, new FrameLayout.LayoutParams(-1, -1, 17));
        videoView2.setOnTouchListener(this);
        videoView2.setOnCompletionListener(this);
        videoView2.setOnErrorListener(this);
        this.videoView = videoView2;
        return videoView2;
    }

    private final void vidFolderChosen(Uri uri) {
        try {
            getContentResolver().takePersistableUriPermission(uri, 1);
        } catch (Exception e) {
        }
        getPrefs().edit().putString("videoFolderUri", uri.toString()).apply();
        vidShow();
    }

    private final void vidFullscreen() {
        String str;
        VideoView videoView = this.videoView;
        if (videoView == null || (str = this.vidUri) == null) {
            return;
        }
        int currentPosition = videoView.getCurrentPosition();
        videoView.pause();
        Intent intent = new Intent(this, (Class<?>) VideoActivity.class);
        intent.setData(Uri.parse(str));
        intent.addFlags(1);
        intent.putExtra("pos", currentPosition);
        startActivity(intent);
    }

    private final boolean vidHandleSelect() {
        int i;
        String str = this.currentMenu;
        if (str.equals("Now Playing")) {
            nowPlayingShuffle();
            return true;
        }
        if (str.equals("Style")) {
            Pod.choose(this, this.selectedIndex);
            return true;
        }
        if (str.equals("Search")) {
            if (this.selectedIndex >= 0 && this.selectedIndex < this.search.songs().size()) {
                startQueue(this.search.songs(), this.selectedIndex);
                showMenu("Now Playing");
            } else {
                this.search.edit();
            }
            return true;
        }
        if (!str.equals("Music") && !str.equals("Settings")) {
            if (str.equals("Videos")) {
                ArrayList arrayList = this.videos;
                if (arrayList == null || (i = this.selectedIndex) < 0 || i >= arrayList.size()) {
                    return true;
                }
                String[] strArr = (String[]) arrayList.get(i);
                this.vidIndex = i;
                vidPlay(strArr[1], strArr[0]);
                return true;
            }
            int i2 = 1;
            if (!"Artists".equals(str)) {
                i2 = 2;
                if (!"Albums".equals(str)) {
                    i2 = 3;
                    if (!"Genres".equals(str)) {
                        if ("MetaList".equals(str)) {
                            metaPlay();
                            return true;
                        }
                        if (!str.equals("VideoPlay")) {
                            return false;
                        }
                        vidToggle();
                        return true;
                    }
                }
            }
            metaOpen(i2);
            return true;
        }
        List<String> listVidMenuItems = vidMenuItems();
        int i3 = this.selectedIndex;
        if (i3 < 0 || i3 >= listVidMenuItems.size()) {
            return false;
        }
        String str2 = listVidMenuItems.get(i3);
        if ("Videos".equals(str2)) {
            vidShow();
            return true;
        }
        if (str2.startsWith("Style: ")) {
            showMenu("Style");
            this.selectedIndex = Math.max(0, Arrays.asList(PodStyle.ALL).indexOf(Pod.chosen(this)) + 1);
            renderItems();
            return true;
        }
        if (str2.startsWith("Body Color: ") && this.pod != null) {
            this.pod.nextFinish();
            renderItems();
            playerChanged();
            return true;
        }
        if ("Search".equals(str2)) {
            showMenu("Search");
            this.search.begin();
            return true;
        }
        if (str2.startsWith("Classic Limits: ")) {
            Store.nextLimit(this);
            renderItems();
            if (this.musicFolderUri != null) {
                loadSongs(false);
            }
            return true;
        }
        if (str2.startsWith("Individual Storage: ")) {
            toggleIndividual();
            return true;
        }
        if ("Transfer Music".equals(str2)) {
            if (this.musicFolderUri != null && Store.canWrite(this, this.musicFolderUri)) {
                Transfer.choose(this, this.musicFolderUri);
            } else {
                askForFolders();
            }
            return true;
        }
        if (str2.startsWith("Repeat: ")) {
            Snd.nextRepeat(this);
            renderItems();
            return true;
        }
        if ("Settings".equals(str2)) {
            showMenu("Settings");
            return true;
        }
        if ("Choose Music Folder".equals(str2)) {
            chooseMusicFolder();
            return true;
        }
        if ("Background Color".equals(str2)) {
            openBackgroundColorPicker();
            return true;
        }
        if (str2.startsWith("Selector")) {
            SelPicker.show(this);
            renderItems();
            return true;
        }
        if (str2.startsWith("Sound")) {
            Snd.cycle(this);
            renderItems();
            return true;
        }
        if (str2.startsWith("Haptics")) {
            Snd.toggleHaptics(this);
            renderItems();
            return true;
        }
        if (str2.startsWith("Shuffle")) {
            Snd.toggleShuffle(this);
            MusicPlaybackService musicPlaybackService = this.musicService;
            if (musicPlaybackService != null) {
                musicPlaybackService.reshuffle();
            }
            renderItems();
            return true;
        }
        if (str2.startsWith("Battery")) {
            Bat.toggle(this);
            renderItems();
            return true;
        }
        if (str2.startsWith("Theme")) {
            Pat.toggle(this);
            tintStatusText(getPrefs().getInt("backgroundColor", -15724528));
            renderItems();
            return true;
        }
        if (!"Choose Video Folder".equals(str2)) {
            return false;
        }
        vidPickFolder();
        return true;
    }

    private final void vidLeave() {
        VideoView videoView = this.videoView;
        if (videoView == null || videoView.getVisibility() != 0) {
            return;
        }
        videoView.stopPlayback();
        videoView.setVisibility(8);
    }

    /* JADX WARN: Can't fix incorrect switch cases order, some code will duplicate */
    private final List<String> vidMenuItems() {
        char c;
        String menu = this.currentMenu;
        if ("Style".equals(menu)) {
            return Pod.names(this);
        }
        if ("Search".equals(menu)) {
            return this.search.rows();
        }
        List<String> items = new ArrayList<>();
        switch (menu.hashCode()) {
            case -1732810888:
                if (menu.equals("Videos")) {
                    c = 3;
                    break;
                }
                c = 65535;
                break;
            case -958169553:
                if (menu.equals("VideoPlay")) {
                    c = 2;
                    break;
                }
                c = 65535;
                break;
            case -386067357:
                if (menu.equals("MetaList")) {
                    c = 7;
                    break;
                }
                c = 65535;
                break;
            case 74710533:
                if (menu.equals("Music")) {
                    c = 0;
                    break;
                }
                c = 65535;
                break;
            case 932291052:
                if (menu.equals("Artists")) {
                    c = 4;
                    break;
                }
                c = 65535;
                break;
            case 1499275331:
                if (menu.equals("Settings")) {
                    c = 1;
                    break;
                }
                c = 65535;
                break;
            case 1963670532:
                if (menu.equals("Albums")) {
                    c = 5;
                    break;
                }
                c = 65535;
                break;
            case 2129335152:
                if (menu.equals("Genres")) {
                    c = 6;
                    break;
                }
                c = 65535;
                break;
            default:
                c = 65535;
                break;
        }
        switch (c) {
            case 0:
                items.add("Playlists");
                items.add("Artists");
                items.add("Albums");
                items.add("Songs");
                items.add("Genres");
                items.add("Search");
                items.add("Videos");
                items.add("Now Playing");
                items.add("Settings");
                return items;
            case 1:
                items.add(Pod.styleLabel(this));
                if (Pod.finishLabel(this) != null) {
                    items.add(Pod.finishLabel(this));
                }
                items.add("Choose Music Folder");
                items.add("Choose Video Folder");
                if (Store.limitLabel(this) != null) {
                    items.add(Store.limitLabel(this));
                }
                items.add(Store.individualLabel(this));
                if (Store.individual(this)) {
                    items.add("Transfer Music");
                }
                items.add(Snd.label(this));
                items.add(Snd.hlabel(this));
                items.add(Snd.slabel(this));
                items.add(Snd.repeatLabel(this));
                items.add("Background Color");
                // The iPod styles bring their own selection bar and battery.
                boolean ownLook = Pod.chosen(this) == null;
                if (ownLook) {
                    items.add("Selector Color");
                }
                items.add(Pat.label(this));
                if (ownLook) {
                    items.add(Bat.label(this));
                }
                return items;
            case 2:
                items.add("Playing");
                return items;
            case 3:
                if (this.videos != null) {
                    Iterator it = this.videos.iterator();
                    while (it.hasNext()) {
                        Object v = it.next();
                        items.add(((String[]) v)[0]);
                    }
                }
                if (items.isEmpty()) {
                    items.add(this.videos == null && getPrefs().contains("videoFolderUri") ? "Loading\u2026" : "No videos found");
                }
                return items;
            case 4:
                return Meta.cats(1, this.songs);
            case 5:
                return Meta.cats(2, this.songs);
            case 6:
                return Meta.cats(3, this.songs);
            case 7:
                return Meta.titles(Meta.songsFor(Meta.kind, Meta.key, this.songs));
            default:
                return null;
        }
    }

    private final void vidPickFolder() {
        startActivityForResult(new Intent("android.intent.action.OPEN_DOCUMENT_TREE"), 22017);
    }

    private final void vidPlay(String str, String str2) {
        MusicPlaybackService musicPlaybackService = this.musicService;
        if (musicPlaybackService != null) {
            musicPlaybackService.pausePlayback();
        }
        VideoActivity.lastPos = -1;
        this.vidPos = 0;
        this.vidUri = str;
        showMenu("VideoPlay");
        TextView textView = this.screenTitle;
        if (textView != null) {
            textView.setText(str2);
        }
        TextView textView2 = this.screenMenu;
        if (textView2 != null) {
            textView2.setVisibility(8);
        }
        TextView textView3 = this.screenFooter;
        if (textView3 != null) {
            textView3.setText("MENU       PLAY / PAUSE       HOLD: FULL");
        }
        VideoView videoViewVidEnsureView = vidEnsureView();
        videoViewVidEnsureView.setVisibility(0);
        try {
            videoViewVidEnsureView.setVideoURI(Uri.parse(str));
            videoViewVidEnsureView.start();
        } catch (Throwable th) {
            goBack();
            problem("Can't play this video");
        }
    }

    private final void vidRestore() {
        VideoView videoView = this.videoView;
        if (videoView == null || videoView.getVisibility() != 0) {
            return;
        }
        int i = VideoActivity.lastPos;
        if (i < 0) {
            i = this.vidPos;
        }
        VideoActivity.lastPos = -1;
        videoView.seekTo(i);
        videoView.start();
    }

    private final void vidSaveState() {
        VideoView videoView = this.videoView;
        if (videoView == null || videoView.getVisibility() != 0) {
            return;
        }
        this.vidPos = videoView.getCurrentPosition();
        videoView.pause();
    }

    private final void vidSeek(int deltaMs) {
        VideoView videoView = this.videoView;
        if (videoView == null) {
            return;
        }
        int pos = Math.max(videoView.getCurrentPosition() + deltaMs, 0);
        int duration = videoView.getDuration();
        int max = duration - 500;
        if (duration > 0 && max >= 0 && pos > max) {
            pos = max;
        }
        videoView.seekTo(pos);
    }

    private final void vidShow() {
        ArrayList arrayList;
        String string = getPrefs().getString("videoFolderUri", null);
        if (string == null) {
            vidStatus("Choose a video folder first");
            return;
        }
        if (!string.equals(VideoStore.cacheUri) || (arrayList = VideoStore.cache) == null) {
            this.videos = null;
        } else {
            this.videos = arrayList;
        }
        showMenu("Videos");
        VidScan.start(this);
    }

    private void problem(String text) {
        Toast.makeText(this, text, Toast.LENGTH_LONG).show();
    }

    private final void vidStatus(String str) {
        TextView textView = this.statusText;
        if (textView != null) {
            textView.setText(str);
        }
    }

    private final void vidStep(int i) {
        int size;
        ArrayList arrayList = this.videos;
        if (arrayList == null || (size = arrayList.size()) <= 0) {
            return;
        }
        int i2 = this.vidIndex + i;
        if (i2 < 0) {
            i2 += size;
        }
        int i3 = i2 % size;
        this.vidIndex = i3;
        String[] strArr = (String[]) arrayList.get(i3);
        vidPlay(strArr[1], strArr[0]);
    }

    private final void vidToggle() {
        VideoView videoView = this.videoView;
        if (videoView == null) {
            return;
        }
        if (videoView.isPlaying()) {
            videoView.pause();
        } else {
            videoView.start();
        }
    }

    /** Changes what the lists are made of, then finds the row that was selected again. */
    private void refill(Runnable change) {
        List<String> before = menuItems();
        String row = this.selectedIndex >= 0 && this.selectedIndex < before.size() ? before.get(this.selectedIndex) : null;
        change.run();
        if ("Now Playing".equals(this.currentMenu) || "VideoPlay".equals(this.currentMenu)) {
            return;
        }
        if ("Search".equals(this.currentMenu)) {
            this.search.look(this.selectedIndex);
            return;
        }
        List<String> after = menuItems();
        if (row != null) {
            // Several songs can have the same name, so take the nearest.
            for (int away = 0; away < after.size() + before.size(); away++) {
                int up = this.selectedIndex - away;
                int down = this.selectedIndex + away;
                if (up >= 0 && up < after.size() && row.equals(after.get(up))) {
                    this.selectedIndex = up;
                    break;
                }
                if (down < after.size() && row.equals(after.get(down))) {
                    this.selectedIndex = down;
                    break;
                }
            }
        }
        renderItems();
    }

    private void showLibrary(final List<Song> found, boolean complete) {
        final boolean first = this.songs.isEmpty();
        if (found != this.songs) {
            refill(new Runnable() {
                @Override
                public void run() {
                    MainActivity.this.songs = found;
                    MainActivity.this.songTitles = Meta.titles(found);
                    Meta.changed();
                }
            });
        }
        if (first) {
            syncSongIndexFromService();
            if ("Songs".equals(this.currentMenu) || "Now Playing".equals(this.currentMenu)) {
                renderCurrent();
            }
        }
        if (this.unreadable) {
            problem("Unable to read music folder");
        } else if (complete && Library.left() > 0) {
            String full = "Full: " + Library.left() + (Library.left() == 1 ? " song doesn't" : " songs don't") + " fit in " + Store.amount(Store.limit(this, Store.player(this)));
            String where = Store.name(Store.player(this)) + full;
            if (!where.equals(toldFull)) {
                Toast.makeText(this, full, Toast.LENGTH_LONG).show();
            }
            toldFull = where;
        } else if (!found.isEmpty()) {
            long limit = Store.limit(this, Store.player(this));
            libraryStatus(found.size() + (found.size() == 1 ? " song" : " songs") + (complete && limit > 0 ? ", " + Store.amount(Library.used()) + " of " + Store.amount(limit) : " available"));
        } else if (complete) {
            libraryStatus(Store.individual(this) ? "No music on this player yet" : "No music found in selected folder");
        }
    }

    /** With Individual Storage another colour is another player, with music and playlists of its own. */
    private void playerChanged() {
        if (Store.individual(this)) {
            storageChanged();
        } else if (this.musicFolderUri != null) {
            loadSongs(false);
        }
    }

    /** Starts over with the music and playlists of the player as it is set up now. */
    void storageChanged() {
        loadPlaylists();
        this.songs = new ArrayList<>();
        this.songTitles = new ArrayList<>();
        Meta.changed();
        renderItems();
        if (this.musicFolderUri != null) {
            loadSongs(true);
        }
    }

    private void toggleIndividual() {
        if (Store.individual(this)) {
            Store.individual(this, false);
            storageChanged();
            return;
        }
        if (this.musicFolderUri != null && Store.canWrite(this, this.musicFolderUri)) {
            startIndividual();
            return;
        }
        askForFolders();
    }

    private void askForFolders() {
        new AlertDialog.Builder(this).setTitle("Individual Storage")
            .setMessage("Every generation and color gets a folder of its own inside your music folder. For that, choose your music folder once more and allow access. Your music stays where it is.")
            .setPositiveButton("Choose Folder", (dialog, which) -> {
                wantsIndividual = true;
                chooseMusicFolder();
            }).setNegativeButton("Cancel", null).show();
    }

    private void startIndividual() {
        Store.individual(this, true);
        storageChanged();
        Transfer.prepare(this, this.musicFolderUri);
    }

    private void renderCurrent() {
        if ("Now Playing".equals(this.currentMenu)) {
            updateNowPlaying();
        } else {
            renderItems();
        }
    }

    /** Writes about the library under the wheel, unless a song is loaded and that line is telling about it. */
    private void libraryStatus(String text) {
        if ((this.musicService == null || this.musicService.getSongUri() == null) && !"VideoPlay".equals(this.currentMenu)) {
            this.statusText.setText(text);
        }
    }

    /** The words in the Search menu changed. */
    void searchTyped() {
        if ("Search".equals(this.currentMenu)) {
            this.screenTitle.setText(this.search.title());
            renderItems();
        }
    }

    void searchFound(int row) {
        if ("Search".equals(this.currentMenu)) {
            this.selectedIndex = row;
            renderItems();
        }
    }

    /** Brings the keyboard back when the player's screen is tapped in the Search menu. */
    void editSearch() {
        if ("Search".equals(this.currentMenu)) {
            this.search.edit();
        }
    }

    // ---- Jumping by letter ----

    /** True once the wheel has been spun quickly for a full turn in a long list that is in alphabetical order. */
    private boolean spinningFast(int direction, int rows) {
        long now = SystemClock.uptimeMillis();
        boolean fast = now - this.stepAt < FAST_STEP_MS && direction == this.stepWay;
        this.stepAt = now;
        this.stepWay = direction;
        this.fastSteps = fast ? this.fastSteps + 1 : 0;
        return this.fastSteps >= FAST_STEPS && rows >= LONG_LIST && "|Songs|Artists|Albums|Genres|AddSongs|".contains("|" + this.currentMenu + "|");
    }

    private static String letterOf(String row) {
        int i = 0;
        while (i < row.length() && (row.charAt(i) == ' ' || row.charAt(i) == '\u2713')) {
            i++;
        }
        if (i >= row.length()) {
            return "#";
        }
        int code = Character.toUpperCase(row.codePointAt(i));
        return Character.isLetter(code) ? new String(Character.toChars(code)) : "#";
    }

    /** The row where the next letter starts, or going up, where this letter or the one before it starts. */
    private static int nextLetter(List<String> rows, int from, int direction) {
        String letter = letterOf(rows.get(from));
        int i = from;
        if (direction > 0) {
            while (i < rows.size() - 1 && letterOf(rows.get(i)).equals(letter)) {
                i++;
            }
            return i;
        }
        if (i > 0 && !letterOf(rows.get(i - 1)).equals(letter)) {
            i--;
            letter = letterOf(rows.get(i));
        }
        while (i > 0 && letterOf(rows.get(i - 1)).equals(letter)) {
            i--;
        }
        return i;
    }

    private void showLetter(String letter) {
        if (this.pod != null) {
            this.pod.letter(letter);
            return;
        }
        if (this.letterView == null) {
            float dp = getResources().getDisplayMetrics().density;
            this.letterView = new TextView(this);
            this.letterView.setTextSize(48.0f);
            this.letterView.setTypeface(Typeface.DEFAULT_BOLD);
            this.letterView.setTextColor(Color.WHITE);
            this.letterView.setGravity(Gravity.CENTER);
            GradientDrawable back = new GradientDrawable();
            back.setColor(0xC0202226);
            back.setCornerRadius(14 * dp);
            this.letterView.setBackground(back);
            int size = Math.round(88 * dp);
            ((ViewGroup) this.screenMenu.getParent()).addView(this.letterView, new FrameLayout.LayoutParams(size, size, Gravity.CENTER));
        }
        this.letterView.setText(letter);
        this.letterView.setVisibility(View.VISIBLE);
        this.letterView.bringToFront();
        this.handler.removeCallbacks(this.letterGone);
        this.handler.postDelayed(this.letterGone, LETTER_MS);
    }

    @Override
    protected void onActivityResult(int i, int i2, Intent intent) {
        Uri data;
        super.onActivityResult(i, i2, intent);
        if (i != 22017 || i2 != -1 || intent == null || (data = intent.getData()) == null) {
            return;
        }
        vidFolderChosen(data);
    }

    @Override
    public void onCompletion(MediaPlayer mediaPlayer) {
        goBack();
    }

    @Override
    public boolean onError(MediaPlayer mediaPlayer, int i, int i2) {
        if ("VideoPlay".equals(this.currentMenu)) {
            goBack();
        }
        problem("Can't play this video");
        return true;
    }

    @Override
    public boolean onLongClick(View view) {
        if (!this.currentMenu.equals("VideoPlay")) {
            return false;
        }
        vidFullscreen();
        return true;
    }

    /** One step up (1) or down (-1). */
    final boolean volume(int direction) {
        Snd.click(this);
        ((AudioManager) getSystemService(AUDIO_SERVICE)).adjustStreamVolume(AudioManager.STREAM_MUSIC,
            direction > 0 ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI);
        return true;
    }

    private boolean pad() {
        return this.pod != null && this.pod.pad();
    }

    @Override
    protected void onPause() {
        super.onPause();
        Foc.ui(this, false);
        Bat.stop(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        startPlayer();
        Foc.ui(this, true);
        Bat.start(this);
        Transfer.attach(this);
    }

    @Override
    public boolean onTouch(View view, MotionEvent motionEvent) {
        if (motionEvent.getAction() == 1) {
            vidFullscreen();
        }
        return true;
    }

    public final void selRefresh() {
        renderItems();
    }

    final List<Song> library() {
        return this.songs;
    }

    final void goHome() {
        Snd.click(this);
        if (!"Music".equals(this.currentMenu)) {
            showMenu("Music");
        }
    }

    /** Opens a row that was tapped, on the styles with a touch screen. */
    final void openSettings() {
        Snd.click(this);
        showMenu("Settings");
    }

    final void selectItem(int index) {
        this.selectedIndex = index;
        selectItem();
    }

    final void skip(int direction) {
        if (direction < 0) {
            onCreate$lambda$1(this, null);
        } else {
            onCreate$lambda$2(this, null);
        }
    }

    /** Shows the list or the song, unless an iPod style is drawing them itself. */
    private void showMenuViews() {
        boolean song = "Now Playing".equals(this.currentMenu);
        this.screenMenu.setVisibility(song || this.pod != null ? View.GONE : View.VISIBLE);
        this.nowPlayingLayout.setVisibility(song && this.pod == null ? View.VISIBLE : View.GONE);
    }

    /** Hands the current menu and song to the drawn screen, if there is one. */
    private void podRefresh() {
        if (this.pod == null) {
            return;
        }
        PodState state = new PodState();
        state.menu = this.currentMenu;
        if ("Music".equals(state.menu)) {
            state.title = "uPod";
        } else if ("MetaList".equals(state.menu) && Meta.key != null) {
            state.title = Meta.key;
        } else {
            state.title = this.screenTitle.getText().toString();
        }
        if (!"Now Playing".equals(state.menu) && !"VideoPlay".equals(state.menu)) {
            state.items = menuItems();
            state.empty = state.items.isEmpty() ? this.emptyText : "";
            state.selected = this.selectedIndex;
        }
        state.chevrons = "|Main|Music|Playlists|Artists|Albums|Genres|".contains("|" + state.menu + "|");
        state.song = "Nothing playing";
        MusicPlaybackService service = this.musicService;
        if (service != null && service.getSongUri() != null) {
            state.song = this.npSongTitle.getText().toString();
            if (this.songInfo != null) {
                state.artist = artistName(this.songInfo);
                state.album = this.songInfo.album.isEmpty() ? "Unknown Album" : this.songInfo.album;
                state.art = this.songInfo.art;
            }
            state.shuffle = Snd.shuffle(this);
            state.repeat = Snd.repeat(this);
            state.index = service.getQueueIndex();
            state.count = service.getQueueSize();
            state.position = Fit.pend >= 0 ? Fit.pend : service.positionMs();
            state.duration = service.durationMs();
            state.playing = service.isStarting() || service.isPlaying();
            state.paused = !state.playing && service.isReady();
        }
        this.pod.show(state);
    }

    public final void vidApply(ArrayList arrayList) {
        this.videos = arrayList;
        if ("Videos".equals(this.currentMenu)) {
            int size = arrayList.size();
            if (this.selectedIndex >= size) {
                int i = size - 1;
                if (i < 0) {
                    i = 0;
                }
                this.selectedIndex = i;
            }
            renderItems();
        }
    }

    public MainActivity() {
        ActivityResultLauncher<Uri> activityResultLauncherRegisterForActivityResult = registerForActivityResult(new ActivityResultContracts.OpenDocumentTree(), new ActivityResultCallback() {
            @Override
            public final void onActivityResult(Object obj) {
                MainActivity.folderPicker$lambda$0(MainActivity.this, (Uri) obj);
            }
        });
        Intrinsics.checkNotNullExpressionValue(activityResultLauncherRegisterForActivityResult, "registerForActivityResult(...)");
        this.folderPicker = activityResultLauncherRegisterForActivityResult;
        this.serviceConnection = new ServiceConnection() {
            @Override
            public void onServiceConnected(ComponentName name, IBinder binder) {
                MusicPlaybackService.LocalBinder localBinder = binder instanceof MusicPlaybackService.LocalBinder ? (MusicPlaybackService.LocalBinder) binder : null;
                MainActivity.this.musicService = localBinder != null ? localBinder.getService() : null;
                MainActivity.this.serviceBound = MainActivity.this.musicService != null;
                MainActivity.this.syncSongIndexFromService();
                if (Intrinsics.areEqual(MainActivity.this.currentMenu, "Now Playing") || MainActivity.this.pod != null && MainActivity.this.musicService.getSongUri() != null) {
                    MainActivity.this.updateNowPlaying();
                } else {
                    MainActivity.this.showPlayState();
                }
            }

            @Override
            public void onServiceDisconnected(ComponentName name) {
                MainActivity.this.musicService = null;
                MainActivity.this.serviceBound = false;
            }
        };
        this.playbackReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                String action = intent != null ? intent.getAction() : null;
                if (action != null) {
                    switch (action) {
                        case MusicPlaybackService.ACTION_NEXT:
                            MainActivity.this.playNextSong();
                            break;
                        case MusicPlaybackService.ACTION_PREVIOUS:
                            MainActivity.this.playPreviousSong();
                            break;
                        case MusicPlaybackService.ACTION_TRACK_CHANGED:
                            MainActivity.this.syncSongIndexFromService();
                            if (Intrinsics.areEqual(MainActivity.this.currentMenu, "Songs")) {
                                MainActivity.this.selectedIndex = RangesKt.coerceAtLeast(MainActivity.this.songIndex, 0);
                                MainActivity.this.renderItems();
                            }
                            MainActivity.this.updateNowPlaying();
                            break;
                        case MusicPlaybackService.ACTION_SKIPPED:
                            showSkipped(intent.getStringExtra("title"), intent.getBooleanExtra("stopped", false));
                            break;
                        case MusicPlaybackService.ACTION_STATE_CHANGED:
                            MainActivity.this.showPlayState();
                            podRefresh();
                            break;
                    }
                }
            }
        };
    }

    private final SharedPreferences getPrefs() {
        return (SharedPreferences) this.prefs.getValue();
    }

    static final void folderPicker$lambda$0(MainActivity this$0, Uri uri) {
        TextView textView = null;
        boolean individual = wantsIndividual;
        wantsIndividual = false;
        if (uri == null) {
            TextView textView2 = this$0.statusText;
            if (textView2 == null) {
                Intrinsics.throwUninitializedPropertyAccessException("statusText");
            } else {
                textView = textView2;
            }
            textView.setText("No folder selected");
            return;
        }
        try {
            // Reading is enough to play. Folders for each player and moving music between them need writing too.
            this$0.getContentResolver().takePersistableUriPermission(uri, individual || Store.individual(this$0) ? 3 : 1);
            this$0.musicFolderUri = uri;
            this$0.getPrefs().edit().putString("musicFolderUri", uri.toString()).apply();
            if (individual || Store.individual(this$0)) {
                this$0.startIndividual();
                return;
            }
            this$0.loadSongs(true);
            this$0.showMenu("Music");
        } catch (Exception e) {
            this$0.problem("Could not access that folder");
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        TextView textView;
        super.onCreate(savedInstanceState);
        Crash.install(this);
        VidScan.start(this);
        // Recent apps puts this color behind the icon; the theme's own is purple.
        setTaskDescription(new ActivityManager.TaskDescription(getString(R.string.app_name), null, 0xFFFFFFFF));
        setContentView(R.layout.activity_main);
        // The new layout starts with the default artwork, so the saved theme has to be put back.
        Pat.applied = -1;
        getOnBackPressedDispatcher().addCallback(this, this.backCallback);
        View viewFindViewById = findViewById(R.id.mainBackground);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById, "findViewById(...)");
        this.mainBackground = viewFindViewById;
        View viewFindViewById2 = findViewById(R.id.screenPanel);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById2, "findViewById(...)");
        this.screenPanel = viewFindViewById2;
        View viewFindViewById3 = findViewById(R.id.screenTitle);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById3, "findViewById(...)");
        this.screenTitle = (TextView) viewFindViewById3;
        View viewFindViewById4 = findViewById(R.id.screenMenu);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById4, "findViewById(...)");
        this.screenMenu = (TextView) viewFindViewById4;
        View viewFindViewById5 = findViewById(R.id.screenFooter);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById5, "findViewById(...)");
        this.screenFooter = (TextView) viewFindViewById5;
        View viewFindViewById6 = findViewById(R.id.statusText);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById6, "findViewById(...)");
        this.statusText = (TextView) viewFindViewById6;
        View viewFindViewById7 = findViewById(R.id.wheelContainer);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById7, "findViewById(...)");
        this.wheelContainer = viewFindViewById7;
        View viewFindViewById8 = findViewById(R.id.wheelMenu);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById8, "findViewById(...)");
        this.wheelMenuText = (TextView) viewFindViewById8;
        View viewFindViewById9 = findViewById(R.id.wheelPrevious);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById9, "findViewById(...)");
        this.wheelPreviousText = (TextView) viewFindViewById9;
        View viewFindViewById10 = findViewById(R.id.wheelNext);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById10, "findViewById(...)");
        this.wheelNextText = (TextView) viewFindViewById10;
        View viewFindViewById11 = findViewById(R.id.wheelPlay);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById11, "findViewById(...)");
        this.wheelPlayText = (TextView) viewFindViewById11;
        View viewFindViewById12 = findViewById(R.id.wheelSelect);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById12, "findViewById(...)");
        this.wheelSelectText = (TextView) viewFindViewById12;
        View viewFindViewById13 = findViewById(R.id.nowPlayingLayout);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById13, "findViewById(...)");
        this.nowPlayingLayout = (LinearLayout) viewFindViewById13;
        View viewFindViewById14 = findViewById(R.id.npArtwork);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById14, "findViewById(...)");
        this.npArtwork = (ImageView) viewFindViewById14;
        View viewFindViewById15 = findViewById(R.id.npSongTitle);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById15, "findViewById(...)");
        this.npSongTitle = (TextView) viewFindViewById15;
        View viewFindViewById16 = findViewById(R.id.npArtist);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById16, "findViewById(...)");
        this.npArtist = (TextView) viewFindViewById16;
        View viewFindViewById17 = findViewById(R.id.npProgress);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById17, "findViewById(...)");
        this.npProgress = (SeekBar) viewFindViewById17;
        View viewFindViewById18 = findViewById(R.id.npElapsed);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById18, "findViewById(...)");
        this.npElapsed = (TextView) viewFindViewById18;
        View viewFindViewById19 = findViewById(R.id.npDuration);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById19, "findViewById(...)");
        this.npDuration = (TextView) viewFindViewById19;
        SeekBar seekBar = this.npProgress;
        if (seekBar == null) {
            Intrinsics.throwUninitializedPropertyAccessException("npProgress");
            seekBar = null;
        }
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar2, int progress, boolean fromUser) {
                if (fromUser) {
                    MusicPlaybackService musicPlaybackService = MainActivity.this.musicService;
                    int duration = musicPlaybackService != null ? musicPlaybackService.durationMs() : 0;
                    TextView textView2 = MainActivity.this.npElapsed;
                    if (textView2 == null) {
                        Intrinsics.throwUninitializedPropertyAccessException("npElapsed");
                        textView2 = null;
                    }
                    textView2.setText(MainActivity.this.formatTime((duration * progress) / 1000));
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar2) {
                MainActivity.this.userSeeking = true;
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar2) {
                MusicPlaybackService musicPlaybackService = MainActivity.this.musicService;
                int duration = musicPlaybackService != null ? musicPlaybackService.durationMs() : 0;
                int target = ((seekBar2 != null ? seekBar2.getProgress() : 0) * duration) / 1000;
                MusicPlaybackService musicPlaybackService2 = MainActivity.this.musicService;
                if (musicPlaybackService2 != null) {
                    musicPlaybackService2.seekTo(target);
                }
                MainActivity.this.userSeeking = false;
                MainActivity.this.refreshProgress();
            }
        });
        int savedColor = getPrefs().getInt("backgroundColor", -15724528);
        applyMetallicBackground(savedColor);
        this.currentBrightness = getPrefs().getInt("themeBrightness", 213);
        applyBrightnessTheme(this.currentBrightness);
        this.search = new Search(this);
        this.screenPanel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                editSearch();
            }
        });
        Library.listen(this.libraryListener);
        loadPlaylists();
        String savedFolder = getPrefs().getString("musicFolderUri", null);
        if (savedFolder != null) {
            this.musicFolderUri = Uri.parse(savedFolder);
            // Turning the phone or changing the style starts over here, and the songs are still in memory then.
            loadSongs(savedInstanceState == null);
        }
        getWindow().getDecorView().setSystemUiVisibility(5894);
        findViewById(R.id.wheelMenu).setOnClickListener(new View.OnClickListener() {
            @Override
            public final void onClick(View view) {
                MainActivity.this.goBack();
            }
        });
        findViewById(R.id.wheelPrevious).setOnClickListener(new View.OnClickListener() {
            @Override
            public final void onClick(View view) {
                MainActivity.onCreate$lambda$1(MainActivity.this, view);
            }
        });
        findViewById(R.id.wheelNext).setOnClickListener(new View.OnClickListener() {
            @Override
            public final void onClick(View view) {
                MainActivity.onCreate$lambda$2(MainActivity.this, view);
            }
        });
        View viewFindViewById20 = findViewById(R.id.wheelSelect);
        viewFindViewById20.setOnClickListener(new View.OnClickListener() {
            @Override
            public final void onClick(View view) {
                if (pad()) {
                    boolean nothing = songs.isEmpty() && !Library.loading() && (musicService == null || musicService.getSongUri() == null);
                    if (nothing) {
                        // There is no screen to say so on. The music folder is chosen in Settings.
                        openSettings();
                    } else {
                        togglePlayback();
                    }
                    return;
                }
                MainActivity.this.selectItem();
            }
        });
        viewFindViewById20.setOnLongClickListener(this);
        findViewById(R.id.wheelPlay).setOnClickListener(new View.OnClickListener() {
            @Override
            public final void onClick(View view) {
                MainActivity.this.togglePlayback();
            }
        });
        final View wheelCenter = findViewById(R.id.wheelSelect);
        Object parent = wheelCenter.getParent();
        Intrinsics.checkNotNull(parent, "null cannot be cast to non-null type android.view.View");
        View clickWheel = (View) parent;
        clickWheel.setClickable(true);
        clickWheel.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public final boolean onTouch(View view, MotionEvent motionEvent) {
                return MainActivity.onCreate$lambda$5(MainActivity.this, wheelCenter, view, motionEvent);
            }
        });
        resumeState(savedInstanceState);
        if (savedFolder == null && savedInstanceState == null) {
            // Only when the app is opened. Turning the phone or changing the style also comes through here.
            this.screenMenu.post(new Runnable() {
                @Override
                public final void run() {
                    MainActivity.this.folderPicker.launch(null);
                }
            });
        }
        this.pod = Pod.attach(this);
        if (pad()) {
            showMenu("Now Playing");
        }
        if (this.pod != null) {
            showMenuViews();
            renderItems();
        }
        Fit.attach(this);
    }

    static final void onCreate$lambda$1(MainActivity this$0, View it) {
        Snd.click(this$0);
        if (this$0.currentMenu.equals("VideoPlay")) {
            this$0.vidStep(-1);
            return;
        }
        MusicPlaybackService musicPlaybackService = this$0.musicService;
        if (musicPlaybackService == null || musicPlaybackService.getSongUri() == null) {
            return;
        }
        this$0.playPreviousSong();
    }

    static final void onCreate$lambda$2(MainActivity this$0, View it) {
        Snd.click(this$0);
        if (this$0.currentMenu.equals("VideoPlay")) {
            this$0.vidStep(1);
            return;
        }
        MusicPlaybackService musicPlaybackService = this$0.musicService;
        if (musicPlaybackService == null || musicPlaybackService.getSongUri() == null) {
            return;
        }
        this$0.playNextSong();
    }

    static final boolean onCreate$lambda$5(MainActivity this$0, View $wheelCenter, View wheel, MotionEvent event) {
        Intrinsics.checkNotNull(event);
        Intrinsics.checkNotNull(wheel);
        Intrinsics.checkNotNull($wheelCenter);
        return this$0.handleWheelRotation(event, wheel, $wheelCenter);
    }

    private static final int applyMetallicBackground$adjust(int channel, float factor) {
        return RangesKt.coerceIn((int) (channel * factor), 0, 255);
    }

    private static final int applyMetallicBackground$brighten(int channel, int amount) {
        return RangesKt.coerceIn(channel + amount, 0, 255);
    }

    private final void applyMetallicBackground(int color) {
        Pat.tint(this, color);
        int r = Color.red(color);
        int g = Color.green(color);
        int b = Color.blue(color);
        int topHighlight = Color.rgb(applyMetallicBackground$brighten(r, 42), applyMetallicBackground$brighten(g, 42), applyMetallicBackground$brighten(b, 42));
        int lighter = Color.rgb(applyMetallicBackground$adjust(r, 1.28f), applyMetallicBackground$adjust(g, 1.28f), applyMetallicBackground$adjust(b, 1.28f));
        int darker = Color.rgb(applyMetallicBackground$adjust(r, 0.48f), applyMetallicBackground$adjust(g, 0.48f), applyMetallicBackground$adjust(b, 0.48f));
        int deep = Color.rgb(applyMetallicBackground$adjust(r, 0.28f), applyMetallicBackground$adjust(g, 0.28f), applyMetallicBackground$adjust(b, 0.28f));
        GradientDrawable base = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{topHighlight, lighter, color, darker, lighter, deep});
        GradientDrawable shine = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{Color.argb(45, 255, 255, 255), 0, Color.argb(12, 255, 255, 255), 0});
        View view = this.mainBackground;
        if (view == null) {
            Intrinsics.throwUninitializedPropertyAccessException("mainBackground");
            view = null;
        }
        view.setBackground(new LayerDrawable(new GradientDrawable[]{base, shine}));
        tintStatusText(color);
    }

    /** Picks light or dark text for the line under the wheel, whichever reads better on the background. */
    private void tintStatusText(int background) {
        int solid = background | Color.BLACK;
        boolean light = Pat.on(this) || ColorUtils.calculateContrast(Color.WHITE, solid) >= ColorUtils.calculateContrast(Color.BLACK, solid);
        this.statusText.setTextColor(light ? 0xFFF2F2F2 : 0xFF111111);
        float glow = 3.0f * getResources().getDisplayMetrics().density;
        this.statusText.setShadowLayer(glow, 0.0f, 0.0f, light ? Color.BLACK : Color.WHITE);
    }

    private final void applyBrightnessTheme(int brightness) {
        int barValue;
        this.currentBrightness = RangesKt.coerceIn(brightness, 0, 255);
        int backgroundColor = Color.rgb(this.currentBrightness, this.currentBrightness, this.currentBrightness);
        int i = this.currentBrightness;
        int i2 = this.currentBrightness;
        if (i >= 128) {
            barValue = RangesKt.coerceAtLeast(i2 - 28, 0);
        } else {
            barValue = RangesKt.coerceAtMost(i2 + 28, 255);
        }
        int barColor = Color.rgb(barValue, barValue, barValue);
        int foregroundColor = this.currentBrightness < 128 ? -1 : ViewCompat.MEASURED_STATE_MASK;
        View view = this.screenPanel;
        TextView textView = null;
        if (view == null) {
            Intrinsics.throwUninitializedPropertyAccessException("screenPanel");
            view = null;
        }
        Drawable background = view.getBackground();
        if (background instanceof GradientDrawable) {
            ((GradientDrawable) background).setColor(backgroundColor);
        } else {
            view.setBackgroundColor(backgroundColor);
        }
        TextView textView2 = this.screenTitle;
        if (textView2 == null) {
            Intrinsics.throwUninitializedPropertyAccessException("screenTitle");
            textView2 = null;
        }
        Skin.title(textView2, barColor);
        TextView textView3 = this.screenFooter;
        if (textView3 == null) {
            Intrinsics.throwUninitializedPropertyAccessException("screenFooter");
            textView3 = null;
        }
        textView3.setBackgroundColor(barColor);
        TextView textView4 = this.screenTitle;
        if (textView4 == null) {
            Intrinsics.throwUninitializedPropertyAccessException("screenTitle");
            textView4 = null;
        }
        textView4.setTextColor(foregroundColor);
        TextView textView5 = this.screenMenu;
        if (textView5 == null) {
            Intrinsics.throwUninitializedPropertyAccessException("screenMenu");
            textView5 = null;
        }
        textView5.setTextColor(foregroundColor);
        TextView textView6 = this.screenFooter;
        if (textView6 == null) {
            Intrinsics.throwUninitializedPropertyAccessException("screenFooter");
            textView6 = null;
        }
        textView6.setTextColor(foregroundColor);
        TextView textView7 = this.npSongTitle;
        if (textView7 == null) {
            Intrinsics.throwUninitializedPropertyAccessException("npSongTitle");
            textView7 = null;
        }
        textView7.setTextColor(foregroundColor);
        TextView textView8 = this.npArtist;
        if (textView8 == null) {
            Intrinsics.throwUninitializedPropertyAccessException("npArtist");
            textView8 = null;
        }
        textView8.setTextColor(foregroundColor);
        TextView textView9 = this.npElapsed;
        if (textView9 == null) {
            Intrinsics.throwUninitializedPropertyAccessException("npElapsed");
            textView9 = null;
        }
        textView9.setTextColor(foregroundColor);
        TextView textView10 = this.npDuration;
        if (textView10 == null) {
            Intrinsics.throwUninitializedPropertyAccessException("npDuration");
            textView10 = null;
        }
        textView10.setTextColor(foregroundColor);
        TextView[] textViewArr = new TextView[5];
        TextView textView12 = this.wheelMenuText;
        if (textView12 == null) {
            Intrinsics.throwUninitializedPropertyAccessException("wheelMenuText");
            textView12 = null;
        }
        textViewArr[0] = textView12;
        TextView textView13 = this.wheelPreviousText;
        if (textView13 == null) {
            Intrinsics.throwUninitializedPropertyAccessException("wheelPreviousText");
            textView13 = null;
        }
        textViewArr[1] = textView13;
        TextView textView14 = this.wheelNextText;
        if (textView14 == null) {
            Intrinsics.throwUninitializedPropertyAccessException("wheelNextText");
            textView14 = null;
        }
        textViewArr[2] = textView14;
        TextView textView15 = this.wheelPlayText;
        if (textView15 == null) {
            Intrinsics.throwUninitializedPropertyAccessException("wheelPlayText");
            textView15 = null;
        }
        textViewArr[3] = textView15;
        TextView textView16 = this.wheelSelectText;
        if (textView16 == null) {
            Intrinsics.throwUninitializedPropertyAccessException("wheelSelectText");
            textView16 = null;
        }
        textViewArr[4] = textView16;
        Iterator it = CollectionsKt.listOf((Object[]) textViewArr).iterator();
        while (it.hasNext()) {
            ((TextView) it.next()).setTextColor(foregroundColor);
            textView16 = textView16;
        }
        View view2 = this.wheelContainer;
        if (view2 == null) {
            Intrinsics.throwUninitializedPropertyAccessException("wheelContainer");
            view2 = null;
        }
        tintDrawable(view2.getBackground(), backgroundColor);
        TextView textView17 = this.wheelSelectText;
        if (textView17 == null) {
            Intrinsics.throwUninitializedPropertyAccessException("wheelSelectText");
        } else {
            textView = textView17;
        }
        tintDrawable(textView.getBackground(), barColor);
    }

    private final void tintDrawable(Drawable drawable, int color) {
        Drawable drawableMutate;
        if (drawable != null && (drawableMutate = drawable.mutate()) != null) {
            drawableMutate.setColorFilter(new PorterDuffColorFilter(color, PorterDuff.Mode.MULTIPLY));
        }
    }

    /** Keeps the player going after this screen closes. Android refuses that while the phone's screen is off, so onResume tries again. */
    private void startPlayer() {
        if (this.playerStarted) {
            return;
        }
        try {
            startService(new Intent(this, MusicPlaybackService.class));
            this.playerStarted = true;
        } catch (IllegalStateException e) {
            // Tried again once the app is really on screen.
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        vidRestore();
        Intent serviceIntent = new Intent(this, (Class<?>) MusicPlaybackService.class);
        startPlayer();
        bindService(serviceIntent, this.serviceConnection, 1);
        IntentFilter filter = new IntentFilter();
        filter.addAction(MusicPlaybackService.ACTION_NEXT);
        filter.addAction(MusicPlaybackService.ACTION_PREVIOUS);
        filter.addAction(MusicPlaybackService.ACTION_TRACK_CHANGED);
        filter.addAction(MusicPlaybackService.ACTION_STATE_CHANGED);
        filter.addAction(MusicPlaybackService.ACTION_SKIPPED);
        int i = Build.VERSION.SDK_INT;
        BroadcastReceiver mainActivity$playbackReceiver$1 = this.playbackReceiver;
        if (i >= 33) {
            registerReceiver(mainActivity$playbackReceiver$1, filter, 4);
        } else {
            registerReceiver(mainActivity$playbackReceiver$1, filter);
        }
        this.receiverRegistered = true;
        this.noisy.start(this);
        this.handler.removeCallbacks(this.progressUpdater);
        this.handler.post(this.progressUpdater);
    }

    @Override
    protected void onStop() {
        this.playerStarted = false;
        vidSaveState();
        saveNav();
        this.handler.removeCallbacks(this.progressUpdater);
        if (this.receiverRegistered) {
            unregisterReceiver(this.playbackReceiver);
            this.noisy.stop(this);
            this.receiverRegistered = false;
        }
        if (this.serviceBound) {
            unbindService(this.serviceConnection);
            this.serviceBound = false;
            this.musicService = null;
        }
        super.onStop();
    }

    public final void syncSongIndexFromService() {
        String uri;
        int i;
        MusicPlaybackService service = this.musicService;
        if (service == null || (uri = service.getSongUri()) == null) {
            return;
        }
        int i2 = 0;
        Iterator<Song> it = this.songs.iterator();
        while (true) {
            i = -1;
            if (it.hasNext()) {
                if (Intrinsics.areEqual(it.next().getUri().toString(), uri)) {
                    break;
                } else {
                    i2++;
                }
            } else {
                i2 = -1;
                break;
            }
        }
        this.songIndex = i2;
        int i3 = 0;
        Iterator<Song> it2 = this.activeQueue.iterator();
        while (true) {
            if (!it2.hasNext()) {
                break;
            }
            if (Intrinsics.areEqual(it2.next().getUri().toString(), uri)) {
                i = i3;
                break;
            }
            i3++;
        }
        this.activeQueueIndex = i;
        if (this.songIndex < 0 || !Intrinsics.areEqual(this.currentMenu, "Songs")) {
            return;
        }
        this.selectedIndex = this.songIndex;
    }

    /** Builds the list of rows for whichever menu is showing. */
    private final List<String> menuItems() {
        List<String> special = vidMenuItems();
        if (special != null) {
            return special;
        }
        List<String> items = new ArrayList<>();
        switch (this.currentMenu) {
            case "Main":
                items.add("Music");
                items.add("Now Playing");
                return items;
            case "Songs":
                return this.songTitles;
            case "Playlists":
                items.add("All Songs");
                items.add("Create Playlist");
                items.addAll(this.playlists.keySet());
                return items;
            case "PlaylistDetail":
                items.add("Play Playlist");
                items.add("Add / Remove Songs");
                items.add("Delete Playlist");
                for (Song song : selectedPlaylistSongs()) {
                    items.add(song.getTitle());
                }
                return items;
            case "AddSongs": {
                List<Song> chosen = selectedPlaylistSongs();
                if (this.addRows != null && this.addRowsOf == this.songs && this.addRowsCount == chosen.size() && Objects.equals(this.addRowsFor, this.selectedPlaylistName)) {
                    return this.addRows;
                }
                // Fixed: the original APK looped forever here once a playlist had a song in it.
                Set<Uri> inPlaylist = new HashSet<>();
                for (Song song : chosen) {
                    inPlaylist.add(song.getUri());
                }
                items.add("Done Adding Songs");
                for (Song song : this.songs) {
                    items.add((inPlaylist.contains(song.getUri()) ? "\u2713 " : "  ") + song.getTitle());
                }
                this.addRows = items;
                this.addRowsOf = this.songs;
                this.addRowsFor = this.selectedPlaylistName;
                this.addRowsCount = chosen.size();
                return items;
            }
            default:
                items.add("Music");
                items.add("Choose Music Folder");
                return items;
        }
    }

    private List<Song> selectedPlaylistSongs() {
        String name = this.selectedPlaylistName;
        List<Song> list = name != null ? this.playlists.get(name) : null;
        return list != null ? list : new ArrayList<Song>();
    }

    /* JADX WARN: Can't fix incorrect switch cases order, some code will duplicate */
    private final void showMenu(String menu) {
        char c;
        String title;
        String str;
        Skin.hideOv();
        vidLeave();
        boolean leavingVideo = "VideoPlay".equals(this.currentMenu) && !"VideoPlay".equals(menu);
        if (!"Search".equals(menu)) {
            this.search.close();
        }
        this.screenPanel.setClickable("Search".equals(menu));
        this.currentMenu = menu;
        this.backCallback.setEnabled(!"Music".equals(menu) && !(pad() && "Now Playing".equals(menu)));
        if (leavingVideo) {
            this.statusText.setText("Choose a song to begin");
            showPlayState();
        }
        this.selectedIndex = 0;
        switch (menu.hashCode()) {
            case -1182407171:
                if (menu.equals("AddSongs")) {
                    c = 0;
                    break;
                }
                c = 65535;
                break;
            case 2390489:
                if (menu.equals("Main")) {
                    c = 1;
                    break;
                }
                c = 65535;
                break;
            case 2052336867:
                if (menu.equals("PlaylistDetail")) {
                    c = 2;
                    break;
                }
                c = 65535;
                break;
            default:
                c = 65535;
                break;
        }
        switch (c) {
            case 0:
                title = "Add / Remove Songs";
                break;
            case 1:
                title = "uPod";
                break;
            case 2:
                String title2 = this.selectedPlaylistName;
                if (title2 == null) {
                    title = "Playlist";
                    break;
                } else {
                    title = this.selectedPlaylistName;
                    break;
                }
            default:
                title = menu;
                break;
        }
        this.screenTitle.setText(title);
        boolean isNowPlaying = "Now Playing".equals(menu);
        showMenuViews();
        TextView textView = this.screenFooter;
        if (isNowPlaying) {
            str = "PREVIOUS       PLAY       NEXT";
        } else {
            str = "MENU                         SELECT";
        }
        textView.setText(str);
        if (isNowPlaying) {
            updateNowPlaying();
        } else {
            renderItems();
        }
    }

    final void renderItems() {
        String empty;
        final List<String> items = menuItems();
        if (items.isEmpty()) {
            // The selected row is kept: it may be there again once the songs have loaded.
            if (Library.loading() && !"Search".equals(this.currentMenu)) {
                empty = "Loading\u2026";
            } else if ("Songs".equals(this.currentMenu)) {
                empty = Store.individual(this) ? "No music on this player" : "No music found";
            } else if ("Playlists".equals(this.currentMenu)) {
                empty = "No playlists yet";
            } else if ("Search".equals(this.currentMenu)) {
                empty = this.search.empty();
            } else {
                empty = "No songs found";
            }
            Skin.hideOv();
            ((MenuText) this.screenMenu).part(0, 1, 1);
            this.emptyText = empty;
            // In line with where the rows start.
            this.screenMenu.setText("   " + empty.replace("\n", "\n   "));
            this.screenMenu.scrollTo(0, 0);
            podRefresh();
            return;
        }
        this.selectedIndex = Math.min(Math.max(this.selectedIndex, 0), items.size() - 1);
        if (this.pod != null) {
            podRefresh();
            return;
        }
        final TextView menuView = this.screenMenu;
        Skin.tv = menuView;
        // Thousands of rows take too long to lay out for every step of the wheel, so only the ones near the selected row go in.
        final int first = Math.max(0, this.selectedIndex - ROWS_AROUND);
        final List<String> near = items.subList(first, Math.min(items.size(), this.selectedIndex + ROWS_AROUND + 1));
        final int selected = this.selectedIndex - first;
        ((MenuText) menuView).part(first, near.size(), items.size());
        menuView.setText(Skin.build(this, near, selected, this.currentMenu));
        Skin.scroll(menuView, near, selected);
        menuView.post(new Runnable() {
            @Override
            public void run() {
                if (MainActivity.this.selectedIndex - first == selected) {
                    Skin.scroll(menuView, near, selected);
                }
            }
        });
    }

    private final void moveSelection(int direction) {
        int iCoerceIn;
        if (this.currentMenu.equals("VideoPlay")) {
            vidSeek(direction * 5000);
            return;
        }
        if (this.currentMenu.equals("Now Playing")) {
            npSeek(direction * 5000);
            return;
        }
        List<String> items = menuItems();
        if (items.isEmpty()) {
            return;
        }
        if (spinningFast(direction, items.size())) {
            if (this.fastSteps % 2 == 1) {
                // A letter for every second step, or the alphabet goes by too fast to follow.
                return;
            }
            iCoerceIn = nextLetter(items, RangesKt.coerceIn(this.selectedIndex, 0, items.size() - 1), direction);
            showLetter(letterOf(items.get(iCoerceIn)));
        } else {
            iCoerceIn = RangesKt.coerceIn(this.selectedIndex + direction, 0, items.size() - 1);
        }
        if (iCoerceIn == this.selectedIndex) {
            return;
        }
        Snd.tick(this);
        this.selectedIndex = iCoerceIn;
        renderItems();
    }

    /* JADX WARN: Can't fix incorrect switch cases order, some code will duplicate */
    public final void selectItem() {
        char c;
        char c2;
        Snd.click(this);
        if (vidHandleSelect()) {
            return;
        }
        List<String> items = menuItems();
        if (this.selectedIndex < 0 || this.selectedIndex >= items.size()) {
            return;
        }
        String selected = items.get(this.selectedIndex);
        String str = this.currentMenu;
        switch (str.hashCode()) {
            case -1182407171:
                if (str.equals("AddSongs")) {
                    c = 5;
                    break;
                }
                c = 65535;
                break;
            case 2390489:
                if (str.equals("Main")) {
                    c = 0;
                    break;
                }
                c = 65535;
                break;
            case 74710533:
                if (str.equals("Music")) {
                    c = 1;
                    break;
                }
                c = 65535;
                break;
            case 80068062:
                if (str.equals("Songs")) {
                    c = 2;
                    break;
                }
                c = 65535;
                break;
            case 138139841:
                if (str.equals("Playlists")) {
                    c = 3;
                    break;
                }
                c = 65535;
                break;
            case 932291052:
                if (str.equals("Artists")) {
                    c = 6;
                    break;
                }
                c = 65535;
                break;
            case 1963670532:
                if (str.equals("Albums")) {
                    c = 7;
                    break;
                }
                c = 65535;
                break;
            case 2052336867:
                if (str.equals("PlaylistDetail")) {
                    c = 4;
                    break;
                }
                c = 65535;
                break;
            case 2129335152:
                if (str.equals("Genres")) {
                    c = '\b';
                    break;
                }
                c = 65535;
                break;
            default:
                c = 65535;
                break;
        }
        switch (c) {
            case 0:
                showMenu(selected);
                break;
            case 1:
                switch (selected.hashCode()) {
                    case -639184399:
                        if (selected.equals("Background Color")) {
                            c2 = 0;
                            break;
                        }
                        c2 = 65535;
                        break;
                    case -237661614:
                        if (selected.equals("Choose Music Folder")) {
                            c2 = 1;
                            break;
                        }
                        c2 = 65535;
                        break;
                    case 80068062:
                        if (selected.equals("Songs")) {
                            c2 = 2;
                            break;
                        }
                        c2 = 65535;
                        break;
                    case 138139841:
                        if (selected.equals("Playlists")) {
                            c2 = 3;
                            break;
                        }
                        c2 = 65535;
                        break;
                    case 932291052:
                        if (selected.equals("Artists")) {
                            c2 = 4;
                            break;
                        }
                        c2 = 65535;
                        break;
                    case 1963670532:
                        if (selected.equals("Albums")) {
                            c2 = 5;
                            break;
                        }
                        c2 = 65535;
                        break;
                    case 2001281188:
                        if (selected.equals("Now Playing")) {
                            c2 = 6;
                            break;
                        }
                        c2 = 65535;
                        break;
                    case 2129335152:
                        if (selected.equals("Genres")) {
                            c2 = 7;
                            break;
                        }
                        c2 = 65535;
                        break;
                    default:
                        c2 = 65535;
                        break;
                }
                switch (c2) {
                    case 0:
                        openBackgroundColorPicker();
                        break;
                    case 1:
                        chooseMusicFolder();
                        break;
                    case 2:
                    case 3:
                    case 4:
                    case 5:
                    case 6:
                    case 7:
                        showMenu(selected);
                        break;
                }
                break;
            case 2:
                this.songIndex = this.selectedIndex;
                startLibraryQueue(this.songIndex);
                showMenu("Now Playing");
                break;
            case 3:
                if ("All Songs".equals(selected)) {
                    showMenu("Songs");
                    break;
                } else if ("Create Playlist".equals(selected)) {
                    promptCreatePlaylist();
                    break;
                } else {
                    this.selectedPlaylistName = selected;
                    showMenu("PlaylistDetail");
                    break;
                }
            case 4:
                selectPlaylistDetailItem(this.selectedIndex);
                break;
            case 5:
                selectAddSongsItem(this.selectedIndex);
                break;
            case 6:
            case 7:
            case '\b':
                if (!this.songs.isEmpty()) {
                    showMenu("Songs");
                    break;
                } else {
                    this.statusText.setText("Choose a music folder first");
                    break;
                }
            default:
                showMenu("Music");
                break;
        }
    }

    private final void selectPlaylistDetailItem(int index) {
        List list;
        String name = this.selectedPlaylistName;
        if (name == null || (list = this.playlists.get(name)) == null) {
            return;
        }
        boolean z = false;
        switch (index) {
            case 0:
                if (list.isEmpty()) {
                    break;
                } else {
                    startPlaylistQueue(name, 0);
                    showMenu("Now Playing");
                    break;
                }
            case 1:
                if (this.songs.isEmpty()) {
                    chooseMusicFolder();
                    break;
                } else {
                    showMenu("AddSongs");
                    break;
                }
            case 2:
                confirmDeletePlaylist(name);
                break;
            default:
                int trackIndex = index - 3;
                if (trackIndex >= 0 && trackIndex < list.size()) {
                    z = true;
                }
                if (z) {
                    startPlaylistQueue(name, trackIndex);
                    showMenu("Now Playing");
                    break;
                }
                break;
        }
    }

    private final void selectAddSongsItem(int index) {
        List list;
        String name = this.selectedPlaylistName;
        if (name == null || (list = this.playlists.get(name)) == null) {
            return;
        }
        if (index == 0) {
            savePlaylists();
            showMenu("PlaylistDetail");
            return;
        }
        Song song = (Song) CollectionsKt.getOrNull(this.songs, index - 1);
        if (song == null) {
            return;
        }
        int existingIndex = 0;
        Iterator<Song> it = list.iterator();
        while (true) {
            if (it.hasNext()) {
                if (Intrinsics.areEqual(it.next().getUri(), song.getUri())) {
                    break;
                } else {
                    existingIndex++;
                }
            } else {
                existingIndex = -1;
                break;
            }
        }
        if (existingIndex >= 0) {
            list.remove(existingIndex);
        } else {
            list.add(song);
        }
        savePlaylists();
        renderItems();
    }

    private final void promptCreatePlaylist() {
        final EditText editText = new EditText(this);
        editText.setInputType(16385);
        editText.setSingleLine(true);
        final AlertDialog dialog = new AlertDialog.Builder(this).setTitle("Create Playlist").setView(editText).setNegativeButton("Cancel", (DialogInterface.OnClickListener) null).setPositiveButton("Create", (DialogInterface.OnClickListener) null).create();
        dialog.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override
            public final void onShow(DialogInterface dialogInterface) {
                MainActivity.promptCreatePlaylist$lambda$1(editText, dialog, MainActivity.this, dialogInterface);
            }
        });
        dialog.show();
        Window window = dialog.getWindow();
        if (window != null) {
            window.setSoftInputMode(5);
        }
    }

    static final void promptCreatePlaylist$lambda$1(final EditText $input, final AlertDialog $dialog, final MainActivity this$0, DialogInterface it) {
        $input.requestFocus();
        Window window = $dialog.getWindow();
        if (window != null) {
            window.setSoftInputMode(5);
        }
        $dialog.getButton(-1).setOnClickListener(new View.OnClickListener() {
            @Override
            public final void onClick(View view) {
                MainActivity.promptCreatePlaylist$lambda$1$0($input, this$0, $dialog, view);
            }
        });
    }

    public static final void promptCreatePlaylist$lambda$1$0(EditText $input, MainActivity this$0, AlertDialog $dialog, View it) {
        String name = StringsKt.trim((CharSequence) $input.getText().toString()).toString();
        boolean z = true;
        if (name.length() != 0) {
            if (StringsKt.equals(name, "All Songs", true) || StringsKt.equals(name, "Create Playlist", true)) {
                $input.setError("Choose a different name");
                return;
            }
            Iterable iterableKeySet = this$0.playlists.keySet();
            Intrinsics.checkNotNullExpressionValue(iterableKeySet, "<get-keys>(...)");
            if (!(iterableKeySet instanceof Collection) || !((Collection) iterableKeySet).isEmpty()) {
                Iterator it2 = iterableKeySet.iterator();
                while (true) {
                    if (it2.hasNext()) {
                        if (StringsKt.equals((String) it2.next(), name, true)) {
                            break;
                        }
                    } else {
                        z = false;
                        break;
                    }
                }
            } else {
                z = false;
            }
            if (z) {
                $input.setError("A playlist with that name already exists");
                return;
            }
            this$0.playlists.put(name, new ArrayList());
            this$0.selectedPlaylistName = name;
            this$0.savePlaylists();
            $dialog.dismiss();
            this$0.showMenu("PlaylistDetail");
            return;
        }
        $input.setError("Enter a playlist name");
    }

    private final void confirmDeletePlaylist(final String name) {
        new AlertDialog.Builder(this).setTitle("Delete playlist?").setMessage("Delete \"" + name + "\"? This will not delete your music files.").setNegativeButton("Cancel", (DialogInterface.OnClickListener) null).setPositiveButton("Delete", new DialogInterface.OnClickListener() {
            @Override
            public final void onClick(DialogInterface dialogInterface, int i) {
                MainActivity.confirmDeletePlaylist$lambda$0(MainActivity.this, name, dialogInterface, i);
            }
        }).show();
    }

    static final void confirmDeletePlaylist$lambda$0(MainActivity this$0, String $name, DialogInterface dialogInterface, int i) {
        this$0.playlists.remove($name);
        this$0.savePlaylists();
        this$0.selectedPlaylistName = null;
        this$0.showMenu("Playlists");
    }

    private final void savePlaylists() {
        JSONArray jSONArray = new JSONArray();
        try {
            for (Map.Entry<String, List<Song>> entry : this.playlists.entrySet()) {
                JSONObject obj = new JSONObject();
                obj.put("name", entry.getKey());
                JSONArray songArray = new JSONArray();
                for (Song song : entry.getValue()) {
                    songArray.put(new JSONObject().put("title", song.getTitle()).put("uri", song.getUri().toString()));
                }
                obj.put("songs", songArray);
                jSONArray.put(obj);
            }
            getPrefs().edit().putString(Store.playlistsKey(this), jSONArray.toString()).apply();
        } catch (JSONException e) {
            throw new RuntimeException(e);
        }
    }

    private final void loadPlaylists() {
        this.playlists.clear();
        String json = getPrefs().getString(Store.playlistsKey(this), null);
        if (json == null) {
            return;
        }
        try {
            JSONArray array = new JSONArray(json);
            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.getJSONObject(i);
                String name = obj.optString("name").trim();
                if (!name.isEmpty()) {
                    JSONArray songArray = obj.optJSONArray("songs");
                    if (songArray == null) {
                        songArray = new JSONArray();
                    }
                    List<Song> list = new ArrayList<>();
                    for (int j = 0; j < songArray.length(); j++) {
                        JSONObject s = songArray.getJSONObject(j);
                        String title = s.optString("title");
                        String uri = s.optString("uri");
                        if (!title.trim().isEmpty() && !uri.trim().isEmpty()) {
                            list.add(new Song(title, Uri.parse(uri)));
                        }
                    }
                    this.playlists.put(name, list);
                }
            }
        } catch (Exception e) {
            Toast.makeText(this, "Some saved playlists could not be loaded", 0).show();
        }
    }

    /* JADX WARN: Can't fix incorrect switch cases order, some code will duplicate */
    public final void goBack() {
        char c;
        Snd.click(this);
        String str = this.currentMenu;
        if ("Style".equals(str)) {
            showMenu("Settings");
            return;
        }
        if (pad()) {
            showMenu("Now Playing");
            return;
        }
        if ("Search".equals(str)) {
            openHome("Search");
            return;
        }
        switch (str.hashCode()) {
            case -1732810888:
                if (str.equals("Videos")) {
                    c = 1;
                    break;
                }
                c = 65535;
                break;
            case -1182407171:
                if (str.equals("AddSongs")) {
                    c = 3;
                    break;
                }
                c = 65535;
                break;
            case -958169553:
                if (str.equals("VideoPlay")) {
                    c = 2;
                    break;
                }
                c = 65535;
                break;
            case -386067357:
                if (str.equals("MetaList")) {
                    c = 11;
                    break;
                }
                c = 65535;
                break;
            case 74710533:
                if (str.equals("Music")) {
                    c = '\f';
                    break;
                }
                c = 65535;
                break;
            case 80068062:
                if (str.equals("Songs")) {
                    c = 5;
                    break;
                }
                c = 65535;
                break;
            case 138139841:
                if (str.equals("Playlists")) {
                    c = 6;
                    break;
                }
                c = 65535;
                break;
            case 932291052:
                if (str.equals("Artists")) {
                    c = 7;
                    break;
                }
                c = 65535;
                break;
            case 1499275331:
                if (str.equals("Settings")) {
                    c = 0;
                    break;
                }
                c = 65535;
                break;
            case 1963670532:
                if (str.equals("Albums")) {
                    c = '\b';
                    break;
                }
                c = 65535;
                break;
            case 2001281188:
                if (str.equals("Now Playing")) {
                    c = '\t';
                    break;
                }
                c = 65535;
                break;
            case 2052336867:
                if (str.equals("PlaylistDetail")) {
                    c = 4;
                    break;
                }
                c = 65535;
                break;
            case 2129335152:
                if (str.equals("Genres")) {
                    c = '\n';
                    break;
                }
                c = 65535;
                break;
            default:
                c = 65535;
                break;
        }
        switch (c) {
            case 0:
                openHome("Settings");
                break;
            case 1:
                openHome("Videos");
                break;
            case 2:
                showMenu("Videos");
                this.selectedIndex = this.vidIndex;
                renderItems();
                break;
            case 3:
                showMenu("PlaylistDetail");
                break;
            case 4:
                showMenu("Playlists");
                break;
            case 5:
            case 6:
            case 7:
            case '\b':
            case '\t':
            case '\n':
                showMenu("Music");
                break;
            case 11:
                showMenu(Meta.catName(Meta.kind));
                this.selectedIndex = Meta.backIdx;
                renderItems();
                break;
            case '\f':
                break;
            default:
                showMenu("Music");
                break;
        }
    }

    private final void chooseMusicFolder() {
        this.folderPicker.launch(this.musicFolderUri);
    }

    private void loadSongs(boolean refresh) {
        this.unreadable = false;
        libraryStatus("Loading your music\u2026");
        Library.open(this, Store.here(this, this.musicFolderUri), refresh);
    }

    private final void startLibraryQueue(int index) {
        if (this.songs.isEmpty()) {
            this.statusText.setText("No songs available");
            return;
        }
        if (index < 0 || index >= this.songs.size()) {
            return;
        }
        MusicPlaybackService service = this.musicService;
        if (service == null) {
            this.statusText.setText("Player is starting. Try again shortly.");
            return;
        }
        this.activeQueue = new ArrayList(this.songs);
        this.activeQueueIndex = index;
        this.songIndex = index;
        service.setQueue(toQueue(this.activeQueue), index);
        Song song = this.activeQueue.get(index);
        service.play(song.getUri().toString(), song.getTitle());
        updateNowPlaying();
    }

    private static List<Pair<String, String>> toQueue(List<Song> list) {
        List<Pair<String, String>> queue = new ArrayList<>(list.size());
        for (Song s : list) {
            queue.add(new Pair<>(s.getUri().toString(), s.getTitle()));
        }
        return queue;
    }

    private final void startPlaylistQueue(String name, int index) {
        this.selectedPlaylistName = name;
        startQueue(this.playlists.get(name), index);
    }

    /** Plays a list of songs from the one at "index". */
    private void startQueue(List<Song> tracks, int index) {
        if (tracks == null || index < 0 || index >= tracks.size()) {
            return;
        }
        MusicPlaybackService service = this.musicService;
        if (service == null) {
            this.statusText.setText("Player is starting. Try again shortly.");
            return;
        }
        this.activeQueue = new ArrayList<>(tracks);
        this.activeQueueIndex = index;
        Song song = this.activeQueue.get(index);
        this.songIndex = this.songs.indexOf(song);
        service.setQueue(toQueue(this.activeQueue), index);
        service.play(song.getUri().toString(), song.getTitle());
        updateNowPlaying();
    }

    public final void playNextSong() {
        MusicPlaybackService service = this.musicService;
        if (service != null && (service.getSongUri() != null || !this.activeQueue.isEmpty())) {
            service.playNext();
            return;
        }
        if (this.songs.isEmpty()) {
            return;
        }
        int next = this.songIndex < 0 ? 0 : (this.songIndex + 1) % this.songs.size();
        startLibraryQueue(next);
        if (Intrinsics.areEqual(this.currentMenu, "Songs")) {
            this.selectedIndex = next;
            renderItems();
        }
        if (Intrinsics.areEqual(this.currentMenu, "Now Playing")) {
            updateNowPlaying();
        }
    }

    public final void playPreviousSong() {
        MusicPlaybackService service = this.musicService;
        if (service != null && (service.getSongUri() != null || !this.activeQueue.isEmpty())) {
            service.playPrevious();
            return;
        }
        if (this.songs.isEmpty()) {
            return;
        }
        int previous = this.songIndex <= 0 ? CollectionsKt.getLastIndex(this.songs) : this.songIndex - 1;
        startLibraryQueue(previous);
        if (Intrinsics.areEqual(this.currentMenu, "Songs")) {
            this.selectedIndex = previous;
            renderItems();
        }
        if (Intrinsics.areEqual(this.currentMenu, "Now Playing")) {
            updateNowPlaying();
        }
    }

    public final void togglePlayback() {
        Snd.click(this);
        if (this.currentMenu.equals("VideoPlay")) {
            vidToggle();
            return;
        }
        MusicPlaybackService service = this.musicService;
        TextView textView = null;
        if (service == null) {
            TextView textView2 = this.statusText;
            if (textView2 == null) {
                Intrinsics.throwUninitializedPropertyAccessException("statusText");
            } else {
                textView = textView2;
            }
            textView.setText("Player is starting. Try again shortly.");
            return;
        }
        if (service.getSongUri() != null) {
            service.togglePlayback();
            updateNowPlaying();
            return;
        }
        if (Library.loading()) {
            this.statusText.setText("Loading your music\u2026");
            return;
        }
        if (this.songs.isEmpty() && this.activeQueue.isEmpty()) {
            TextView textView3 = this.statusText;
            if (textView3 == null) {
                Intrinsics.throwUninitializedPropertyAccessException("statusText");
            } else {
                textView = textView3;
            }
            textView.setText("Choose a folder containing music");
            return;
        }
        if (this.activeQueue.isEmpty()) {
            if (!this.songs.isEmpty()) {
                startLibraryQueue(0);
                showMenu("Now Playing");
                return;
            }
            TextView textView4 = this.statusText;
            if (textView4 == null) {
                Intrinsics.throwUninitializedPropertyAccessException("statusText");
            } else {
                textView = textView4;
            }
            textView.setText("Choose a folder containing music");
            return;
        }
        service.togglePlayback();
        updateNowPlaying();
    }

    public final void updateNowPlaying() {
        syncSongIndexFromService();
        MusicPlaybackService service = this.musicService;
        String currentUri = service != null ? service.getSongUri() : null;
        Song song = null;
        for (Song queued : this.activeQueue) {
            if (queued.getUri().toString().equals(currentUri)) {
                song = queued;
                break;
            }
        }
        if (song == null) {
            song = CollectionsKt.getOrNull(this.songs, this.songIndex);
        }
        String title = song != null ? song.getTitle() : null;
        if (title == null) {
            title = service != null ? service.getSongTitle() : "Nothing playing";
        }
        this.npSongTitle.setText(title);
        showSongInfo(currentUri == null ? null : SongInfo.known(currentUri));
        if (currentUri != null && this.songInfo == null) {
            loadSongInfo(currentUri);
        }
        if (service != null && service.getSongUri() != null) {
            showPlayState();
        } else if (song != null) {
            this.statusText.setText("Selected: " + song.getTitle());
        } else {
            this.statusText.setText("Choose a song to begin");
        }
        refreshProgress();
        podRefresh();
    }

    private void showSkipped(String title, boolean stopped) {
        // Only the newest matters when several in a row can't be played.
        if (this.skipped != null) {
            this.skipped.cancel();
        }
        this.skipped = Toast.makeText(this, (stopped ? "Can't play " : "Skipped, can't play: ") + title, Toast.LENGTH_SHORT);
        this.skipped.show();
    }

    /** Writes the line under the wheel: whether the loaded song is playing, paused or only selected. */
    final void showPlayState() {
        MusicPlaybackService service = this.musicService;
        if (service == null || service.getSongUri() == null || "VideoPlay".equals(this.currentMenu)) {
            return;
        }
        String state = "Selected: ";
        if (service.isStarting() || service.isPlaying()) {
            state = "Playing: ";
        } else if (service.isReady()) {
            state = "Paused: ";
        }
        this.statusText.setText(state + service.getSongTitle());
    }

    private void loadSongInfo(final String uri) {
        SongInfo.load(this, uri, new SongInfo.Ready() {
            @Override
            public void onReady(SongInfo info) {
                MusicPlaybackService service = MainActivity.this.musicService;
                if (service != null && uri.equals(service.getSongUri())) {
                    showSongInfo(info);
                    podRefresh();
                }
            }
        });
    }

    private static String artistName(SongInfo info) {
        return info.artist.isEmpty() ? "Unknown Artist" : info.artist;
    }

    private void showSongInfo(SongInfo info) {
        this.songInfo = info;
        this.npArtist.setText(info == null ? "" : artistName(info));
        if (info == null || info.art == null) {
            this.npArtwork.setImageResource(android.R.drawable.ic_media_play);
        } else {
            this.npArtwork.setImageBitmap(info.art);
        }
    }

    public final void refreshProgress() {
        MusicPlaybackService service = this.musicService;
        int duration = service != null ? service.durationMs() : 0;
        int position = service != null ? service.positionMs() : 0;
        int i = Fit.pend;
        if (i >= 0) {
            position = i;
        }
        TextView textView = null;
        if (!this.userSeeking) {
            SeekBar seekBar = this.npProgress;
            if (seekBar == null) {
                Intrinsics.throwUninitializedPropertyAccessException("npProgress");
                seekBar = null;
            }
            seekBar.setProgress(duration > 0 ? RangesKt.coerceIn((position * 1000) / duration, 0, 1000) : 0);
            TextView textView2 = this.npElapsed;
            if (textView2 == null) {
                Intrinsics.throwUninitializedPropertyAccessException("npElapsed");
                textView2 = null;
            }
            textView2.setText(formatTime(position));
        }
        TextView textView22 = this.npDuration;
        if (textView22 == null) {
            Intrinsics.throwUninitializedPropertyAccessException("npDuration");
        } else {
            textView = textView22;
        }
        textView.setText(formatTime(duration));
        if (this.pod != null) {
            this.pod.progress(position, duration);
        }
    }

    public final String formatTime(int milliseconds) {
        int totalSeconds = RangesKt.coerceAtLeast(milliseconds / 1000, 0);
        return (totalSeconds / 60) + ":" + StringsKt.padStart(String.valueOf(totalSeconds % 60), 2, '0');
    }

    private final void openBackgroundColorPicker() {
        int initialColor = getPrefs().getInt("backgroundColor", -15724528);
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(1);
        container.setPadding(40, 24, 40, 12);
        View preview = new View(this);
        preview.setBackground(metallicDrawable(initialColor));
        container.addView(preview, new LinearLayout.LayoutParams(-1, 100));
        final Ref.IntRef red = new Ref.IntRef();
        red.element = Color.red(initialColor);
        final Ref.IntRef green = new Ref.IntRef();
        green.element = Color.green(initialColor);
        final Ref.IntRef blue = new Ref.IntRef();
        blue.element = Color.blue(initialColor);
        final Ref.IntRef brightness = new Ref.IntRef();
        brightness.element = this.currentBrightness;
        openBackgroundColorPicker$addColorSlider(this, container, preview, red, green, blue, "Red", red.element, new Function1() {
            @Override
            public final Object invoke(Object obj) {
                return MainActivity.openBackgroundColorPicker$lambda$4(red, ((Integer) obj).intValue());
            }
        });
        openBackgroundColorPicker$addColorSlider(this, container, preview, red, green, blue, "Green", green.element, new Function1() {
            @Override
            public final Object invoke(Object obj) {
                return MainActivity.openBackgroundColorPicker$lambda$5(green, ((Integer) obj).intValue());
            }
        });
        openBackgroundColorPicker$addColorSlider(this, container, preview, red, green, blue, "Blue", blue.element, new Function1() {
            @Override
            public final Object invoke(Object obj) {
                return MainActivity.openBackgroundColorPicker$lambda$6(blue, ((Integer) obj).intValue());
            }
        });
        openBackgroundColorPicker$addColorSlider(this, container, preview, red, green, blue, "Black to White", brightness.element, new Function1() {
            @Override
            public final Object invoke(Object obj) {
                return MainActivity.openBackgroundColorPicker$lambda$7(brightness, MainActivity.this, ((Integer) obj).intValue());
            }
        });
        new AlertDialog.Builder(this).setTitle("Background Color").setView(container).setPositiveButton("Apply", new DialogInterface.OnClickListener() {
            @Override
            public final void onClick(DialogInterface dialogInterface, int i) {
                MainActivity.openBackgroundColorPicker$lambda$8(red, green, blue, MainActivity.this, brightness, dialogInterface, i);
            }
        }).setNegativeButton("Cancel", new DialogInterface.OnClickListener() {
            @Override
            public final void onClick(DialogInterface dialogInterface, int i) {
                MainActivity.openBackgroundColorPicker$lambda$9(MainActivity.this, dialogInterface, i);
            }
        }).show();
    }

    public static final void openBackgroundColorPicker$updatePreview(View preview, MainActivity this$0, Ref.IntRef red, Ref.IntRef green, Ref.IntRef blue) {
        preview.setBackground(this$0.metallicDrawable(Color.rgb(red.element, green.element, blue.element)));
    }

    private static final void openBackgroundColorPicker$addColorSlider(final MainActivity this$0, LinearLayout container, final View preview, final Ref.IntRef red, final Ref.IntRef green, final Ref.IntRef blue, final String label, int initialValue, final Function1<? super Integer, Unit> function1) {
        final TextView textView = new TextView(this$0);
        textView.setText(label + ": " + initialValue);
        textView.setTextSize(16.0f);
        textView.setTextColor(ViewCompat.MEASURED_STATE_MASK);
        textView.setPadding(0, 16, 0, 0);
        SeekBar seekBar = new SeekBar(this$0);
        seekBar.setMax(255);
        seekBar.setProgress(initialValue);
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar2, int progress, boolean fromUser) {
                textView.setText(label + ": " + progress);
                function1.invoke(Integer.valueOf(progress));
                MainActivity.openBackgroundColorPicker$updatePreview(preview, this$0, red, green, blue);
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar2) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar2) {
            }
        });
        container.addView(textView);
        container.addView(seekBar);
    }

    static final Unit openBackgroundColorPicker$lambda$4(Ref.IntRef $red, int it) {
        $red.element = it;
        return Unit.INSTANCE;
    }

    static final Unit openBackgroundColorPicker$lambda$5(Ref.IntRef $green, int it) {
        $green.element = it;
        return Unit.INSTANCE;
    }

    static final Unit openBackgroundColorPicker$lambda$6(Ref.IntRef $blue, int it) {
        $blue.element = it;
        return Unit.INSTANCE;
    }

    static final Unit openBackgroundColorPicker$lambda$7(Ref.IntRef $brightness, MainActivity this$0, int it) {
        $brightness.element = it;
        this$0.applyBrightnessTheme($brightness.element);
        return Unit.INSTANCE;
    }

    static final void openBackgroundColorPicker$lambda$8(Ref.IntRef $red, Ref.IntRef $green, Ref.IntRef $blue, MainActivity this$0, Ref.IntRef $brightness, DialogInterface dialogInterface, int i) {
        int color = Color.rgb($red.element, $green.element, $blue.element);
        this$0.applyMetallicBackground(color);
        this$0.currentBrightness = $brightness.element;
        this$0.getPrefs().edit().putInt("backgroundColor", color).putInt("themeBrightness", $brightness.element).apply();
        this$0.applyBrightnessTheme($brightness.element);
    }

    static final void openBackgroundColorPicker$lambda$9(MainActivity this$0, DialogInterface dialogInterface, int i) {
        int oldColor = this$0.getPrefs().getInt("backgroundColor", -15724528);
        this$0.applyMetallicBackground(oldColor);
        this$0.currentBrightness = this$0.getPrefs().getInt("themeBrightness", 213);
        this$0.applyBrightnessTheme(this$0.currentBrightness);
    }

    private static final int metallicDrawable$scale(int value, float factor) {
        return RangesKt.coerceIn((int) (value * factor), 0, 255);
    }

    private static final int metallicDrawable$lift(int value, int amount) {
        return RangesKt.coerceIn(value + amount, 0, 255);
    }

    private final Drawable metallicDrawable(int color) {
        int r = Color.red(color);
        int g = Color.green(color);
        int b = Color.blue(color);
        int[] colors = {Color.rgb(metallicDrawable$lift(r, 42), metallicDrawable$lift(g, 42), metallicDrawable$lift(b, 42)), Color.rgb(metallicDrawable$scale(r, 1.28f), metallicDrawable$scale(g, 1.28f), metallicDrawable$scale(b, 1.28f)), color, Color.rgb(metallicDrawable$scale(r, 0.48f), metallicDrawable$scale(g, 0.48f), metallicDrawable$scale(b, 0.48f)), Color.rgb(metallicDrawable$scale(r, 1.12f), metallicDrawable$scale(g, 1.12f), metallicDrawable$scale(b, 1.12f)), Color.rgb(metallicDrawable$scale(r, 0.28f), metallicDrawable$scale(g, 0.28f), metallicDrawable$scale(b, 0.28f))};
        GradientDrawable base = new GradientDrawable(GradientDrawable.Orientation.TL_BR, colors);
        GradientDrawable shine = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{Color.argb(45, 255, 255, 255), 0, Color.argb(12, 255, 255, 255), 0});
        return new LayerDrawable(new GradientDrawable[]{base, shine});
    }

    @Override
    protected void onDestroy() {
        this.handler.removeCallbacks(this.progressUpdater);
        Library.unlisten(this.libraryListener);
        Transfer.detach(this);
        super.onDestroy();
    }
}
