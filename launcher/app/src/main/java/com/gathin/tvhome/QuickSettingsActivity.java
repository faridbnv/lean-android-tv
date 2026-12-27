package com.gathin.tvhome;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.Toast;

/**
 * The remote's Settings button over any app (HomeKeyService, settings_key_panel): the same ControlPanel that Home
 * opens, at the same place, with Now Playing, Launcher settings, Inputs, Wi-Fi and TV settings. On Home itself the
 * button opens Home's own panel instead (MainActivity.ACTION_PANEL), so there is one panel and one look. Translucent
 * and in a task of its own, so the app behind keeps running and Back returns to it; Settings again closes it.
 */
public final class QuickSettingsActivity extends Activity {
    private ControlPanel panel;
    private NowPlaying nowPlaying;

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LauncherLocale.wrap(base));   // locale
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        FrameLayout root = new FrameLayout(this);
        setContentView(root);
        panel = new ControlPanel(this, root, new ControlPanel.Host() {
            @Override public void close() { finish(); }
            // Inputs live on Home: VIEW_INPUTS brings Home forward with its list open (or nothing, with no inputs).
            @Override public void inputs(View anchor) {
                open(new Intent(QuickSettingsActivity.this, MainActivity.class).setAction(MainActivity.ACTION_VIEW_INPUTS));
            }
            @Override public void wifi() { open(SystemSettings.intent(QuickSettingsActivity.this, Settings.ACTION_WIFI_SETTINGS)); }
            @Override public void tvSettings() { open(SystemSettings.intent(QuickSettingsActivity.this, Settings.ACTION_SETTINGS)); }
            // Through Home, so it rebuilds with the new choices when Launcher settings closes.
            @Override public void launcherSettings() {
                open(new Intent(QuickSettingsActivity.this, MainActivity.class).setAction(MainActivity.ACTION_LAUNCHER_SETTINGS));
            }
            @Override public void launcherMenu(View anchor) { launcherSettings(); }
        });
        nowPlaying = new NowPlaying(this, new Handler(Looper.getMainLooper()), panel::bindPlayer);
        if (NowPlaying.enabled(this)) nowPlaying.start();
        panel.open();
    }

    /** Settings pressed again while the panel is up. */
    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        finish();
    }

    /** Anything else taking the screen (Home, an app, a screensaver) closes the panel. */
    @Override
    protected void onPause() {
        super.onPause();
        finish();
        overridePendingTransition(0, 0);
    }

    @Override
    protected void onDestroy() {
        nowPlaying.stop();
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        finish();
    }

    private void open(Intent target) {
        try {
            startActivity(target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this, R.string.not_available, Toast.LENGTH_SHORT).show();
        }
        finish();
    }
}
