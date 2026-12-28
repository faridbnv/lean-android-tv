package com.gathin.tvhome;

import android.app.ActivityOptions;
import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.database.ContentObserver;
import android.graphics.Bitmap;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSession;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Build;
import android.os.Handler;
import android.os.SystemClock;
import android.provider.Settings;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Adapted from majnioui/CleanXiaomiTV NowPlaying.java, revision 5d371aff (MIT).
 * Copyright (c) 2026 Gathin. See licenses/Now-Playing-MIT.txt.
 * Event-driven local sessions, including native apps, Spotify Connect and Cast receivers.
 * No app filter, network, notification contents, polling or playback-history database.
 */
final class NowPlaying {
    interface Listener { void changed(Track track); }

    static final class Track {
        final String title, artist, artUri;
        final Bitmap art;
        final boolean playing;
        final long actions;
        final MediaController controller;

        Track(String title, String artist, Bitmap art, String artUri, boolean playing, long actions, MediaController controller) {
            this.title = title;
            this.artist = artist;
            this.art = art;
            this.artUri = artUri;
            this.playing = playing;
            this.actions = actions;
            this.controller = controller;
        }
    }

    private final Context context;
    private final Handler handler;
    private final Listener listener;
    private final ComponentName component;
    private final NowPlayingPolicy policy = new NowPlayingPolicy();
    private final List<MediaController> controllers = new ArrayList<>();
    private final Map<MediaSession.Token, MediaController.Callback> callbacks = new HashMap<>();
    private MediaSessionManager manager;
    private boolean visible;
    private String artKey;
    private Bitmap smallArt;
    private final int artMax;
    private final Runnable expiry = this::publish;
    private final MediaSessionManager.OnActiveSessionsChangedListener sessions = this::track;
    private final ContentObserver access = new ContentObserver(null) {
        @Override public void onChange(boolean selfChange) { handler.post(() -> { if (visible) refreshAccess(); }); }
    };

    NowPlaying(Context context, Handler handler, Listener listener) {
        this(context, handler, listener, 96);
    }

    /** artMax: the largest cover side kept, in px; only the screensaver asks for more than Home's 96. */
    NowPlaying(Context context, Handler handler, Listener listener, int artMax) {
        this.artMax = artMax;
        this.context = context;
        this.handler = handler;
        this.listener = listener;
        component = new ComponentName(context, MediaListener.class);
    }

    static final String ENABLED_KEY = "now_playing";

    static boolean enabled(Context context) {
        return context.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE)
                .getBoolean(ENABLED_KEY, context.getResources().getBoolean(R.bool.now_playing));
    }

    static boolean hasAccess(Context context) {
        ComponentName name = new ComponentName(context, MediaListener.class);
        return NowPlayingPolicy.allowed(Settings.Secure.getString(context.getContentResolver(),
                "enabled_notification_listeners"), name.getPackageName(), name.getClassName());
    }

    void start() {
        if (visible) { refreshAccess(); return; }
        visible = true;
        context.getContentResolver().registerContentObserver(
                Settings.Secure.getUriFor("enabled_notification_listeners"), false, access);
        refreshAccess();
    }

    void stop() {
        if (!visible) return;
        visible = false;
        context.getContentResolver().unregisterContentObserver(access);
        stopSessions();
    }

    private void refreshAccess() {
        if (!hasAccess(context)) { stopSessions(); return; }
        if (manager != null) return;
        MediaSessionManager next = context.getSystemService(MediaSessionManager.class);
        if (next == null) return;
        manager = next;
        try {
            next.addOnActiveSessionsChangedListener(sessions, component, handler);
            track(next.getActiveSessions(component));
        } catch (RuntimeException unavailable) { stopSessions(); }
    }

    private void removeCallbacks() {
        for (MediaController controller : controllers) {
            MediaController.Callback callback = callbacks.get(controller.getSessionToken());
            if (callback != null) try { controller.unregisterCallback(callback); } catch (RuntimeException ignored) { }
        }
        callbacks.clear();
        controllers.clear();
    }

    private void stopSessions() {
        handler.removeCallbacks(expiry);
        if (manager != null) try { manager.removeOnActiveSessionsChangedListener(sessions); } catch (RuntimeException ignored) { }
        manager = null;
        removeCallbacks();
        smallArt = null;
        artKey = null;
        listener.changed(null);
    }

    private void track(List<MediaController> active) {
        if (!visible || manager == null) return;
        removeCallbacks();
        Set<MediaSession.Token> live = new HashSet<>();
        if (active != null) for (MediaController controller : active) {
            MediaController.Callback callback = new MediaController.Callback() {
                @Override public void onPlaybackStateChanged(PlaybackState state) { publish(); }
                @Override public void onMetadataChanged(MediaMetadata metadata) { publish(); }
                @Override public void onSessionDestroyed() {
                    controllers.remove(controller);
                    callbacks.remove(controller.getSessionToken());
                    policy.forget(controller.getSessionToken());
                    try { controller.unregisterCallback(this); } catch (RuntimeException ignored) { }
                    publish();
                }
            };
            try {
                controller.registerCallback(callback, handler);
                controllers.add(controller);
                callbacks.put(controller.getSessionToken(), callback);
                live.add(controller.getSessionToken());
            } catch (RuntimeException ended) { policy.forget(controller.getSessionToken()); }
        }
        policy.retain(live);
        publish();
    }

    private void publish() {
        handler.removeCallbacks(expiry);
        if (!visible || manager == null) return;
        if (!hasAccess(context)) { stopSessions(); return; }
        MediaController best = null;
        MediaMetadata metadata = null;
        PlaybackState state = null;
        int bestRank = 0;
        long now = SystemClock.elapsedRealtime();
        for (MediaController controller : new ArrayList<>(controllers)) {
            try {
                PlaybackState candidateState = controller.getPlaybackState();
                MediaMetadata candidate = controller.getMetadata();
                if (candidateState == null || candidate == null) continue;
                String title = first(candidate, MediaMetadata.METADATA_KEY_DISPLAY_TITLE, MediaMetadata.METADATA_KEY_TITLE);
                int rank = policy.rank(controller.getSessionToken(), candidateState.getState(), title,
                        candidateState.getLastPositionUpdateTime(), now);
                if (rank > bestRank) { best = controller; metadata = candidate; state = candidateState; bestRank = rank; }
            } catch (RuntimeException ended) { policy.forget(controller.getSessionToken()); }
        }
        if (best == null) { smallArt = null; artKey = null; listener.changed(null); return; }
        boolean playing = bestRank == 2;
        if (!playing) handler.postDelayed(expiry, policy.remaining(best.getSessionToken(), now) + 1);
        try {
            String title = first(metadata, MediaMetadata.METADATA_KEY_DISPLAY_TITLE, MediaMetadata.METADATA_KEY_TITLE);
            String artist = first(metadata, MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE,
                    MediaMetadata.METADATA_KEY_ARTIST, MediaMetadata.METADATA_KEY_ALBUM_ARTIST);
            Bitmap image = metadata.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
            if (image == null) image = metadata.getBitmap(MediaMetadata.METADATA_KEY_ART);
            if (image == null) image = metadata.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON);
            String key = image == null ? null : best.getPackageName() + title + artist + System.identityHashCode(image)
                    + ":" + image.getGenerationId();
            if (key == null) { smallArt = null; artKey = null; }
            else if (!key.equals(artKey)) {
                int[] size = NowPlayingPolicy.artSize(image.getWidth(), image.getHeight(), artMax);
                smallArt = Bitmap.createScaledBitmap(image, size[0], size[1], true);
                artKey = key;
            }
            String uri = first(metadata, MediaMetadata.METADATA_KEY_ALBUM_ART_URI,
                    MediaMetadata.METADATA_KEY_ART_URI, MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI);
            listener.changed(new Track(title, artist, smallArt, uri, playing, state.getActions(), best));
        } catch (RuntimeException unavailable) {
            smallArt = null; artKey = null; listener.changed(null);
        }
    }

    private static String first(MediaMetadata metadata, String... keys) {
        for (String key : keys) {
            CharSequence value = metadata.getText(key);
            if (value != null && !value.toString().trim().isEmpty()) return value.toString().trim();
        }
        return "";
    }

    static boolean control(Track track, int command) {
        if (track == null) return false;
        try {
            PlaybackState state = track.controller.getPlaybackState();
            if (state == null) return false;
            long actions = state.getActions();
            if (command == -1 && (actions & PlaybackState.ACTION_SKIP_TO_PREVIOUS) != 0)
                track.controller.getTransportControls().skipToPrevious();
            else if (command == -1 && (actions & PlaybackState.ACTION_REWIND) != 0)
                track.controller.getTransportControls().rewind();
            else if (command == 1 && (actions & PlaybackState.ACTION_SKIP_TO_NEXT) != 0)
                track.controller.getTransportControls().skipToNext();
            else if (command == 1 && (actions & PlaybackState.ACTION_FAST_FORWARD) != 0)
                track.controller.getTransportControls().fastForward();
            else if (command == 0 && NowPlayingPolicy.canToggle(
                    state.getState() == PlaybackState.STATE_PLAYING || state.getState() == PlaybackState.STATE_BUFFERING, actions)) {
                if (state.getState() == PlaybackState.STATE_PLAYING || state.getState() == PlaybackState.STATE_BUFFERING) track.controller.getTransportControls().pause();
                else track.controller.getTransportControls().play();
            } else return false;
            return true;
        } catch (RuntimeException ended) { return false; }
    }

    static boolean open(Context context, Track track) {
        if (track == null) return false;
        try {
            PendingIntent player = track.controller.getSessionActivity();
            if (player != null) try { send(player); return true; } catch (PendingIntent.CanceledException ignored) { }
            String pkg = track.controller.getPackageName();
            Intent intent = context.getPackageManager().getLeanbackLaunchIntentForPackage(pkg);
            if (intent == null) intent = context.getPackageManager().getLaunchIntentForPackage(pkg);
            if (intent != null) { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return true; }
        } catch (RuntimeException ended) { return false; }
        return false;
    }

    /** From Android 14 a player that is in the background only opens when the sender, Home on screen, lends it its right to. */
    private static void send(PendingIntent player) throws PendingIntent.CanceledException {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) { player.send(); return; }
        player.send(ActivityOptions.makeBasic().setPendingIntentBackgroundActivityStartMode(
                ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED).toBundle());
    }
}
