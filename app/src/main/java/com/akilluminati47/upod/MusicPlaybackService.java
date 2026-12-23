package com.akilluminati47.upod;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.MediaMetadata;
import android.media.MediaPlayer;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.net.Uri;
import android.os.Binder;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.Process;
import android.os.SystemClock;
import android.support.v4.media.MediaMetadataCompat;
import androidx.core.app.NotificationCompat;
import androidx.core.app.ServiceCompat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import kotlin.Pair;

public final class MusicPlaybackService extends Service {
    public static final String ACTION_NEXT = "com.akilluminati47.upod.NEXT";
    public static final String ACTION_PAUSE = "com.akilluminati47.upod.PAUSE";
    public static final String ACTION_PLAY = "com.akilluminati47.upod.PLAY";
    public static final String ACTION_PREVIOUS = "com.akilluminati47.upod.PREVIOUS";
    public static final String ACTION_REPOST = "com.akilluminati47.upod.REPOST";
    /** Sent when a song can't be played. Extras: its "title", and "stopped" if no other song was tried. */
    public static final String ACTION_SKIPPED = "com.akilluminati47.upod.SKIPPED";
    /** Sent whenever playback starts, pauses or fails. */
    public static final String ACTION_STATE_CHANGED = "com.akilluminati47.upod.STATE_CHANGED";
    public static final String ACTION_STOP = "com.akilluminati47.upod.STOP";
    public static final String ACTION_TRACK_CHANGED = "com.akilluminati47.upod.TRACK_CHANGED";
    public static final String CHANNEL_ID = "upod_music";
    public static final int NOTIFICATION_ID = 1001;
    private static final int PENDING_FLAGS = 201326592;
    /** Stop looking for a playable song after this many failures in a row. */
    private static final int MAX_FAILURES = 50;
    private static final long PLAYED_MS = 5000;
    private static final long LOADING_WAKE_MS = 15000;
    private boolean isPrepared;
    private boolean starting;
    /** False if the song was paused again before it had finished loading. */
    private boolean startWhenReady;
    /** The way to go on from a song that can't be played: 1 for the next one, -1 for the one before. */
    private int step = 1;
    private int failures;
    private long startedAt;
    private PowerManager.WakeLock loading;
    private List<Pair<String, String>> orig;
    private MediaPlayer player;
    private MediaSession session;
    private String songUri;
    private String songTitle = "uPod";
    private final List<Pair<String, String>> queue = new ArrayList();
    private int queueIndex = -1;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final LocalBinder binder = new LocalBinder();
    private final Noisy noisy = new Noisy(new Runnable() {
        @Override
        public void run() {
            Foc.forgetResume();
            if (isPlaying() || isStarting()) {
                pausePlayback();
            }
        }
    });

    public final class LocalBinder extends Binder {
        public LocalBinder() {
        }

        public MusicPlaybackService getService() {
            return MusicPlaybackService.this;
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return this.binder;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
        this.noisy.start(this);
        try {
            MediaSession s = new MediaSession(this, "uPod");
            s.setCallback(new Sess(this));
            s.setFlags(3);
            this.session = s;
        } catch (Throwable th) {
        }
        PowerManager power = (PowerManager) getSystemService(POWER_SERVICE);
        this.loading = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "uPod:loading");
        this.loading.setReferenceCounted(false);
        Dbg.log(this, "service created");
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent != null ? intent.getAction() : null;
        if (action != null) {
            switch (action) {
                case ACTION_REPOST:
                    if (isPlaying()) {
                        showNotification(true);
                    }
                    break;
                case ACTION_STOP:
                    stopPlayback();
                    stopSelf();
                    break;
                case ACTION_NEXT:
                    playNext();
                    break;
                case ACTION_PLAY:
                    resumePlayback();
                    break;
                case ACTION_PREVIOUS:
                    playPrevious();
                    break;
                case ACTION_PAUSE:
                    pausePlayback();
                    break;
            }
        }
        return START_NOT_STICKY;
    }

    @Override
    public void onTaskRemoved(Intent intent) {
        super.onTaskRemoved(intent);
        Dbg.log(this, "TASK REMOVED (app swiped away)");
        stopPlayback();
        stopSelf();
        Process.killProcess(Process.myPid());
    }

    public void onUiVisible(boolean visible) {
        if (visible) {
            try {
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE);
                ((NotificationManager) getSystemService(NotificationManager.class)).cancel(1001);
            } catch (Throwable th) {
            }
        } else {
            if (this.player == null) {
                return;
            }
            try {
                showNotification(isPlaying() || isStarting());
            } catch (Throwable th2) {
            }
        }
    }

    public void reshuffle() {
        if (!Snd.shuffle(this)) {
            List<Pair<String, String>> original = this.orig;
            int size = this.queue.size();
            if (original == null || size <= 0 || this.queueIndex < 0 || this.queueIndex >= size) {
                return;
            }
            Pair<String, String> current = this.queue.get(this.queueIndex);
            this.queue.clear();
            this.queue.addAll(original);
            this.queueIndex = Math.max(this.queue.indexOf(current), 0);
            return;
        }
        int size2 = this.queue.size();
        if (size2 < 2) {
            return;
        }
        int i = this.queueIndex;
        if (i < 0 || i >= size2) {
            i = 0;
        }
        Pair<String, String> current2 = this.queue.get(i);
        Collections.shuffle(this.queue);
        int idx = this.queue.indexOf(current2);
        if (idx >= 0) {
            Collections.swap(this.queue, 0, idx);
        }
        this.queueIndex = 0;
    }

    public void setQueue(List<Pair<String, String>> songs, int index) {
        this.queue.clear();
        this.queue.addAll(songs);
        int max = Math.max(this.queue.size() - 1, 0);
        this.queueIndex = Math.min(Math.max(index, 0), max);
        this.failures = 0;
        this.step = 1;
        this.orig = new ArrayList(this.queue);
        reshuffle();
    }

    public void playNext() {
        this.failures = 0;
        move(1);
    }

    public void playPrevious() {
        this.failures = 0;
        move(-1);
    }

    private void move(int direction) {
        int size = this.queue.size();
        if (size == 0) {
            return;
        }
        this.step = direction;
        this.queueIndex = this.queueIndex < 0 ? 0 : (this.queueIndex + direction + size) % size;
        playQueueItem();
    }

    private boolean atEnd() {
        return this.queueIndex >= this.queue.size() - 1;
    }

    /** Carries on after a song has played to its end, as the Repeat setting says. */
    private void songFinished(MediaPlayer finished) {
        Dbg.log(this, "song finished");
        if (finished != this.player) {
            return;
        }
        this.failures = 0;
        int repeat = Snd.repeat(this);
        if (repeat == Snd.REPEAT_ONE) {
            finished.start();
            showNotification(true);
        } else if (repeat == Snd.REPEAT_OFF && atEnd()) {
            // Wait at the start of the last song.
            finished.seekTo(0);
            showNotification(false);
        } else {
            move(1);
        }
    }

    /** Leaves a song that can't be played for the next one, unless there is nothing left to try. */
    private void songFailed(MediaPlayer failed) {
        if (failed != this.player) {
            return;
        }
        if (this.startedAt > 0 && SystemClock.elapsedRealtime() - this.startedAt > PLAYED_MS) {
            this.failures = 0;
        }
        this.isPrepared = false;
        this.starting = false;
        this.startedAt = 0;
        this.failures++;
        boolean ended = this.step > 0 && atEnd() && Snd.repeat(this) == Snd.REPEAT_OFF;
        boolean stop = ended || this.failures >= Math.min(this.queue.size(), MAX_FAILURES) || !this.startWhenReady;
        sendBroadcast(new Intent(ACTION_SKIPPED).setPackage(getPackageName()).putExtra("title", this.songTitle).putExtra("stopped", stop));
        if (stop) {
            this.failures = 0;
            this.loading.release();
            showNotification(false);
        } else {
            move(this.step);
        }
    }

    private void playQueueItem() {
        Foc.request(this);
        if (this.queueIndex >= 0 && this.queueIndex < this.queue.size()) {
            Pair<String, String> item = this.queue.get(this.queueIndex);
            play(item.getFirst(), item.getSecond());
            sendBroadcast(new Intent(ACTION_TRACK_CHANGED).setPackage(getPackageName()));
        }
    }

    public int getQueueSize() {
        return this.queue.size();
    }

    public int getQueueIndex() {
        return this.queueIndex;
    }

    public void play(final String uri, String title) {
        Foc.request(this);
        this.songUri = uri;
        this.songTitle = title;
        this.isPrepared = false;
        this.starting = true;
        this.startWhenReady = true;
        this.startedAt = 0;
        if (this.player != null) {
            this.player.release();
        }
        final MediaPlayer mp = new MediaPlayer();
        this.player = mp;
        // With the screen off, the phone could fall asleep before the song has loaded.
        this.loading.acquire(LOADING_WAKE_MS);
        try {
            mp.setAudioAttributes(new AudioAttributes.Builder().setUsage(1).setContentType(2).build());
            mp.setWakeMode(this, 1);
            mp.setDataSource(this, Uri.parse(uri));
            mp.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override
                public void onPrepared(MediaPlayer p) {
                    MusicPlaybackService.this.isPrepared = true;
                    MusicPlaybackService.this.starting = false;
                    if (MusicPlaybackService.this.startWhenReady) {
                        mp.start();
                        MusicPlaybackService.this.step = 1;
                        MusicPlaybackService.this.startedAt = SystemClock.elapsedRealtime();
                    }
                    MusicPlaybackService.this.loading.release();
                    MusicPlaybackService.this.showNotification(MusicPlaybackService.this.startWhenReady);
                }
            });
            mp.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override
                public void onCompletion(MediaPlayer p) {
                    MusicPlaybackService.this.songFinished(mp);
                }
            });
            mp.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override
                public boolean onError(MediaPlayer p, int what, int extra) {
                    Dbg.err(MusicPlaybackService.this, what, extra);
                    MusicPlaybackService.this.songFailed(mp);
                    return true;
                }
            });
            mp.prepareAsync();
        } catch (Exception e) {
            // The file is gone or can't be opened.
            this.handler.post(new Runnable() {
                @Override
                public void run() {
                    MusicPlaybackService.this.songFailed(mp);
                }
            });
        }
        showNotification(true);
        SongInfo.load(this, uri, new SongInfo.Ready() {
            @Override
            public void onReady(SongInfo info) {
                if (uri.equals(MusicPlaybackService.this.songUri)) {
                    MusicPlaybackService.this.showNotification(isStarting() || isPlaying());
                }
            }
        });
    }

    public int durationMs() {
        if (!this.isPrepared) {
            return 0;
        }
        try {
            if (this.player != null) {
                return this.player.getDuration();
            }
            return 0;
        } catch (IllegalStateException e) {
            return 0;
        }
    }

    public int positionMs() {
        if (!this.isPrepared) {
            return 0;
        }
        try {
            if (this.player != null) {
                return this.player.getCurrentPosition();
            }
            return 0;
        } catch (IllegalStateException e) {
            return 0;
        }
    }

    public void seekTo(int positionMs) {
        MediaPlayer current = this.player;
        if (current == null || !this.isPrepared) {
            return;
        }
        try {
            int pos = Math.min(Math.max(positionMs, 0), current.getDuration());
            if (Build.VERSION.SDK_INT >= 26) {
                current.seekTo(pos, 3);
            } else {
                current.seekTo(pos);
            }
            // Tell the lock screen too, or it keeps counting from the old position.
            updateSession(isPlaying());
        } catch (IllegalStateException e) {
        }
    }

    public String getSongUri() {
        return this.songUri;
    }

    public String getSongTitle() {
        return this.songTitle;
    }

    public void resumePlayback() {
        Foc.request(this);
        MediaPlayer current = this.player;
        this.startWhenReady = true;
        if (this.starting) {
            showNotification(true);
            return;
        }
        if (!this.isPrepared && this.songUri != null) {
            // It couldn't be played before. Try it again.
            this.failures = 0;
            play(this.songUri, this.songTitle);
            return;
        }
        if (current != null && this.isPrepared && !current.isPlaying()) {
            current.start();
            this.startedAt = SystemClock.elapsedRealtime();
        }
        showNotification(isPlaying());
    }

    public void pausePlayback() {
        MediaPlayer current = this.player;
        this.startWhenReady = false;
        if (current != null && this.isPrepared && current.isPlaying()) {
            current.pause();
        }
        showNotification(false);
    }

    public void togglePlayback() {
        if (!isPlaying() && !isStarting()) {
            resumePlayback();
        } else {
            pausePlayback();
        }
    }

    /** True while a song is loading and will play as soon as it is ready. */
    public boolean isStarting() {
        return this.starting && this.startWhenReady;
    }

    /** True once the song has loaded, whether it is playing or paused. */
    public boolean isReady() {
        return this.isPrepared;
    }

    public boolean isPlaying() {
        return this.player != null && this.player.isPlaying();
    }

    public void stopPlayback() {
        Foc.abandon(this);
        try {
            if (this.session != null) {
                this.session.setActive(false);
            }
        } catch (Throwable th) {
        }
        if (this.player != null) {
            this.player.release();
        }
        this.player = null;
        this.isPrepared = false;
        this.starting = false;
        this.songUri = null;
        this.loading.release();
        ((NotificationManager) getSystemService(NotificationManager.class)).cancel(1001);
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE);
    }

    private void updateSession(boolean playing) {
        try {
            MediaSession s = this.session;
            if (s == null) {
                return;
            }
            s.setActive(true);
            PlaybackState.Builder state = new PlaybackState.Builder();
            state.setActions(823L);
            state.setState(playing ? 3 : 2, positionMs(), 1.0f);
            s.setPlaybackState(state.build());
            MediaMetadata.Builder meta = new MediaMetadata.Builder();
            meta.putString(MediaMetadataCompat.METADATA_KEY_TITLE, this.songTitle);
            SongInfo info = SongInfo.known(this.songUri);
            if (info != null) {
                meta.putString(MediaMetadata.METADATA_KEY_ARTIST, info.artist);
                meta.putString(MediaMetadata.METADATA_KEY_ALBUM, info.album);
                if (info.art != null) {
                    meta.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, info.art);
                }
            }
            meta.putLong(MediaMetadataCompat.METADATA_KEY_DURATION, durationMs());
            s.setMetadata(meta.build());
        } catch (Throwable th) {
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void showNotification(boolean playing) {
        updateSession(playing);
        sendBroadcast(new Intent(ACTION_STATE_CHANGED).setPackage(getPackageName()));
        if (Foc.vis) {
            return;
        }
        SongInfo info = SongInfo.known(this.songUri);
        Intent openApp = new Intent(this, (Class<?>) MainActivity.class);
        PendingIntent openAppPending = PendingIntent.getActivity(this, 0, openApp, PENDING_FLAGS);
        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, CHANNEL_ID);
        int i = android.R.drawable.ic_media_play;
        NotificationCompat.Builder addAction = builder.setSmallIcon(android.R.drawable.ic_media_play).setContentTitle(this.songTitle).setContentText(info == null || info.artist.isEmpty() ? "uPod" : info.artist).setLargeIcon(info == null ? null : info.art).setContentIntent(openAppPending).setVisibility(1).setOngoing(playing).addAction(android.R.drawable.ic_media_previous, "Previous", actionIntent(ACTION_PREVIOUS, 1));
        if (playing) {
            i = android.R.drawable.ic_media_pause;
        }
        NotificationCompat.Builder builder2 = addAction.addAction(i, playing ? "Pause" : "Play", actionIntent(playing ? ACTION_PAUSE : ACTION_PLAY, 2)).addAction(android.R.drawable.ic_media_next, "Next", actionIntent(ACTION_NEXT, 3));
        // The system's own player card needs this. It stays while paused, so the music can be started again from there.
        builder2.setStyle(new androidx.media.app.NotificationCompat.MediaStyle().setShowActionsInCompactView(0, 1, 2));
        Notification notification = builder2.build();
        if (this.session != null) {
            notification.extras.putParcelable(androidx.core.app.NotificationCompat.EXTRA_MEDIA_SESSION, this.session.getSessionToken());
        }
        if (!playing) {
            notification.deleteIntent = actionIntent(ACTION_STOP, 10);
        } else {
            notification.deleteIntent = actionIntent(ACTION_REPOST, 9);
            notification.flags |= 34;
        }
        if (playing || this.songUri != null) {
            try {
                if (Build.VERSION.SDK_INT >= 29) {
                    startForeground(1001, notification, 2);
                } else {
                    startForeground(1001, notification);
                }
            } catch (Throwable t) {
                Dbg.fg(this, t);
                ((NotificationManager) getSystemService(NotificationManager.class)).notify(1001, notification);
            }
        }
    }

    private PendingIntent actionIntent(String action, int requestCode) {
        Intent intent = new Intent(this, (Class<?>) MusicPlaybackService.class);
        intent.setAction(action);
        return PendingIntent.getService(this, requestCode, intent, PENDING_FLAGS);
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID, "Music playback", 2);
            channel.setDescription("uPod playback controls");
            ((NotificationManager) getSystemService(NotificationManager.class)).createNotificationChannel(channel);
        }
    }

    @Override
    public void onDestroy() {
        Dbg.log(this, "SERVICE DESTROYED");
        this.noisy.stop(this);
        stopPlayback();
        try {
            if (this.session != null) {
                this.session.release();
            }
        } catch (Throwable th) {
        }
        if (this.player != null) {
            this.player.release();
        }
        this.player = null;
        this.isPrepared = false;
        super.onDestroy();
    }
}
