package com.gathin.tvhome;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.ComponentName;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.net.Uri;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;

/** Explicit, shell-only, local read-only report; never opens the links it reads. */
public final class ResumeProbeReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        PendingResult pending = goAsync();
        new Thread(() -> {
            JSONObject report = new JSONObject();
            try {
                // Export only this launcher's own local settings for the owner's recovery archive.
                JSONObject backup = new JSONObject();
                backup.put("launcher_settings", new JSONObject(context.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE).getAll()));
                backup.put("for_you", new JSONObject(ShelfReader.prefs(context).getAll()));
                Order order = Order.load(Order.file(context));
                if (order != null) backup.put("order", Order.encode(order));
                Config cfg = Config.load(context);
                backup.put("columns", cfg.columns); backup.put("rows_below_dock", cfg.rowsBelowDock);
                backup.put("dock_apps", new JSONArray(cfg.dockApps));
                report.put("launcher_backup", backup);
                // The re-downloadable caches against their caps (CacheFiles rules): files, bytes and partial downloads.
                JSONObject caches = new JSONObject();
                java.io.File[] folders = context.getCacheDir().listFiles(java.io.File::isDirectory);
                if (folders != null) for (java.io.File folder : folders) {
                    long bytes = 0; int files = 0, partial = 0;
                    java.io.File[] entries = folder.listFiles();
                    if (entries != null) for (java.io.File entry : entries) {
                        files++; bytes += entry.length();
                        if (entry.getName().endsWith(CacheFiles.PARTIAL)) partial++;
                    }
                    caches.put(folder.getName(), new JSONObject().put("files", files).put("bytes", bytes).put("partial", partial));
                }
                report.put("caches", caches);
                boolean allowed = context.checkSelfPermission("android.permission.READ_TV_LISTINGS") == PackageManager.PERMISSION_GRANTED;
                report.put("tv_listings_permission", allowed);
                if (allowed) for (String table : new String[] {"watch_next_program", "preview_program", "channel"}) {
                    JSONArray rows = new JSONArray();
                    String[] projection = table.equals("channel")
                            ? new String[] {"_id", "package_name", "display_name", "browsable", "searchable"}
                            : table.equals("watch_next_program")
                            ? new String[] {"_id", "package_name", "title", "episode_title", "type", "watch_next_type", "last_engagement_time_utc_millis", "last_playback_position_millis", "duration_millis", "season_display_number", "episode_display_number", "intent_uri", "poster_art_uri", "browsable", "searchable"}
                            : new String[] {"_id", "package_name", "title", "episode_title", "type", "last_playback_position_millis", "duration_millis", "season_display_number", "episode_display_number", "intent_uri", "poster_art_uri", "channel_id", "browsable", "searchable"};
                    try (Cursor cursor = context.getContentResolver().query(Uri.parse("content://android.media.tv/" + table), projection, null, null, null)) {
                        if (cursor != null) {
                            report.put(table + "_total", cursor.getCount());
                            while (cursor.moveToNext() && rows.length() < 500) {
                                JSONObject row = new JSONObject();
                                // Public columns only. Do not inspect an app's internal_provider_data.
                                for (String key : new String[] {"_id", "package_name", "title", "display_name", "episode_title", "type", "watch_next_type", "last_engagement_time_utc_millis", "last_playback_position_millis", "duration_millis", "season_display_number", "episode_display_number", "intent_uri", "poster_art_uri", "channel_id", "browsable", "searchable"}) {
                                    int index = cursor.getColumnIndex(key);
                                    if (index >= 0 && !cursor.isNull(index)) row.put(key, cursor.getString(index));
                                }
                                rows.put(row);
                            }
                        }
                    } catch (Exception error) { report.put(table + "_error", error.getClass().getSimpleName()); }
                    report.put(table, rows);
                }
                JSONArray media = new JSONArray();
                if (NowPlaying.hasAccess(context)) {
                    MediaSessionManager manager = context.getSystemService(MediaSessionManager.class);
                    for (MediaController controller : manager.getActiveSessions(new ComponentName(context, MediaListener.class))) {
                        JSONObject row = new JSONObject();
                        row.put("package", controller.getPackageName());
                        row.put("has_session_activity", controller.getSessionActivity() != null);
                        if (controller.getPlaybackState() != null) row.put("state", controller.getPlaybackState().getState());
                        MediaMetadata data = controller.getMetadata();
                        if (data != null) {
                            row.put("keys", new JSONArray(data.keySet()));
                            JSONObject bitmaps = new JSONObject(), uris = new JSONObject();
                            for (String key : new String[] {MediaMetadata.METADATA_KEY_ALBUM_ART, MediaMetadata.METADATA_KEY_ART, MediaMetadata.METADATA_KEY_DISPLAY_ICON}) {
                                android.graphics.Bitmap bitmap = data.getBitmap(key);
                                if (bitmap != null) {
                                    JSONObject size = new JSONObject(); size.put("width", bitmap.getWidth()); size.put("height", bitmap.getHeight());
                                    bitmaps.put(key, size);
                                }
                            }
                            for (String key : new String[] {MediaMetadata.METADATA_KEY_ALBUM_ART_URI, MediaMetadata.METADATA_KEY_ART_URI, MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI}) {
                                String value = data.getString(key);
                                if (value != null && !value.isEmpty()) {
                                    Uri uri = Uri.parse(value); JSONObject source = new JSONObject();
                                    source.put("scheme", uri.getScheme()); source.put("host", uri.getHost());
                                    source.put("has_query", uri.getQuery() != null); uris.put(key, source);
                                }
                            }
                            // Report source kinds and bitmap sizes, never signed image URLs or auth queries.
                            row.put("artwork_bitmaps", bitmaps); row.put("artwork_uris", uris);
                            for (String key : new String[] {MediaMetadata.METADATA_KEY_TITLE, MediaMetadata.METADATA_KEY_MEDIA_ID, MediaMetadata.METADATA_KEY_MEDIA_URI, MediaMetadata.METADATA_KEY_DISPLAY_TITLE})
                                if (data.getText(key) != null) row.put(key, data.getText(key).toString());
                        }
                        media.put(row);
                    }
                }
                report.put("media_sessions", media);
            } catch (Exception error) {
                try { report.put("error", error.getClass().getSimpleName()); } catch (Exception ignored) { }
            }
            try (FileOutputStream out = new FileOutputStream(new File(context.getExternalFilesDir(null), "resume-probe.json"))) {
                out.write(report.toString(2).getBytes(StandardCharsets.UTF_8));
            } catch (Exception ignored) { }
            pending.finish();
        }, "ResumeProbe").start();
    }
}
