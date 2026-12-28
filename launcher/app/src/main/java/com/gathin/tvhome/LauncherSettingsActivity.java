package com.gathin.tvhome;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Remote-friendly settings owned by the launcher, in the design's settings layout (screens 18 to 22): a live preview
 * on the left, pages on the right. System settings stay one row away, marked as leaving Home.
 */
public final class LauncherSettingsActivity extends Activity {
    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LauncherLocale.wrap(base));   // locale
    }

    static final String EXTRA_REORDER = "com.gathin.tvhome.extra.REORDER_FROM_SETTINGS";
    static final String EXTRA_EDIT_DOCK = "com.gathin.tvhome.extra.EDIT_DOCK_FROM_SETTINGS";
    static final String EXTRA_SOURCES = "com.gathin.tvhome.extra.SOURCES_FROM_SETTINGS";
    private static final int[] COLUMNS = {4, 5, 6, 7}, ROWS = {0, 1, 2, 3}, TOTALS = {3, 6, 9, 12}, PER_ROW = {2, 3, 4, 5};

    private SharedPreferences choices;
    private Config config;
    private SettingsSheet sheet;
    private int columns, rowsBelowDock;
    private boolean animations, advancedEffects;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        choices = getSharedPreferences(Config.SETTINGS_NAME, MODE_PRIVATE);
        config = Config.load(this);
        columns = config.columns;
        rowsBelowDock = config.rowsBelowDock;
        animations = config.animations;
        advancedEffects = config.animations && config.advancedEffects;
        sheet = new SettingsSheet(this, config.reducedMotion, this::finish);
        setContentView(sheet);
        sheet.open(root());
    }

    @Override
    public void onBackPressed() {
        sheet.back();
    }

    // ---- pages -------------------------------------------------------------------------------------

    private SettingsSheet.Page root() {
        return new SettingsSheet.Page(getString(R.string.launcher_settings)) {
            @Override void rows(SettingsSheet s) {
                s.row(getString(R.string.settings_dock_and_apps), null, getString(R.string.settings_per_row, columns),
                        SettingsSheet.Mark.NEXT, () -> s.open(dock()));
                s.row(getString(R.string.settings_for_you), null, forYouSummary(), SettingsSheet.Mark.NEXT, () -> s.open(forYou()));
                if (ShelfReader.enabled(LauncherSettingsActivity.this)) {
                    String apps = ShelfReader.chosenApps(LauncherSettingsActivity.this);
                    s.row(getString(R.string.settings_sources), apps.isEmpty() ? getString(R.string.settings_sources_none) : apps, null,
                            SettingsSheet.Mark.NEXT, () -> finishWith(EXTRA_SOURCES));
                }
                s.row(getString(R.string.settings_now_playing), null, onOff(NowPlaying.enabled(LauncherSettingsActivity.this)),
                        SettingsSheet.Mark.NONE, () -> {
                            choices.edit().putBoolean(NowPlaying.ENABLED_KEY, !NowPlaying.enabled(LauncherSettingsActivity.this)).commit();
                            changed(); s.refresh();
                        });
                s.row(getString(R.string.settings_appearance), null, wallpaperLabel(HomeChoices.wallpaper(choices)),
                        SettingsSheet.Mark.NEXT, () -> s.open(appearance()));
                s.row(getString(R.string.settings_dates), null, datesSummary(), SettingsSheet.Mark.NEXT, () -> s.open(dates()));
                s.row(getString(R.string.settings_start_and_home), null, null, SettingsSheet.Mark.NEXT, () -> s.open(start()));
                s.section(getString(R.string.settings_reset));
                s.row(getString(R.string.follow_theme), hasOnTvChoices() ? null : getString(R.string.settings_follow_theme_now),
                        null, SettingsSheet.Mark.NONE, hasOnTvChoices() ? () -> { followTheme(); s.refresh(); } : null);
                s.section(getString(R.string.settings_leaves_home));
                s.row(getString(R.string.tv_settings), null, null, SettingsSheet.Mark.LEAVES,
                        () -> open(SystemSettings.intent(LauncherSettingsActivity.this, Settings.ACTION_SETTINGS)));
            }
            @Override View visual(SettingsSheet s) { return preview(); }
            @Override String caption() { return previewCaption(); }
        };
    }

    private SettingsSheet.Page dock() {
        return new SettingsSheet.Page(getString(R.string.settings_dock_and_apps)) {
            @Override void rows(SettingsSheet s) {
                s.row(getString(R.string.columns_label), null, String.valueOf(columns), SettingsSheet.Mark.NEXT, () ->
                        s.choice(getString(R.string.columns_label), labels(COLUMNS), HomeChoices.indexOf(COLUMNS, columns), i -> {
                            columns = COLUMNS[i];
                            choices.edit().putInt("columns", columns).apply();
                            changed();
                        }));
                s.row(getString(R.string.settings_rows_below), null, String.valueOf(rowsBelowDock), SettingsSheet.Mark.NEXT, () ->
                        s.choice(getString(R.string.settings_rows_below), labels(ROWS), HomeChoices.indexOf(ROWS, rowsBelowDock), i -> {
                            rowsBelowDock = ROWS[i];
                            choices.edit().putInt(Config.ROWS_BELOW_DOCK_KEY, rowsBelowDock).apply();
                            changed();
                        }));
                s.section(getString(R.string.settings_editing));
                if (config.dockRow) s.row(getString(R.string.dock_edit), getString(R.string.settings_edit_dock_detail), null,
                        SettingsSheet.Mark.NEXT, () -> finishWith(EXTRA_EDIT_DOCK));
                s.row(getString(R.string.reorder), getString(R.string.settings_reorder_detail), null, SettingsSheet.Mark.NEXT,
                        () -> finishWith(EXTRA_REORDER));
            }
            @Override View visual(SettingsSheet s) { return preview(); }
            @Override String caption() { return getString(R.string.settings_per_row, columns); }
        };
    }

    private SettingsSheet.Page forYou() {
        return new SettingsSheet.Page(getString(R.string.settings_for_you)) {
            @Override void rows(SettingsSheet s) {
                boolean on = ShelfReader.enabled(LauncherSettingsActivity.this);
                s.row(getString(R.string.settings_for_you), null, onOff(on), SettingsSheet.Mark.NONE, () -> {
                    ShelfReader.prefs(LauncherSettingsActivity.this).edit().putBoolean(ShelfReader.ENABLED, !on).commit();
                    changed(); s.refresh();
                });
                if (!on) return;
                s.section(getString(R.string.settings_layout));
                int total = ShelfReader.total(LauncherSettingsActivity.this), perRow = ShelfReader.perRow(LauncherSettingsActivity.this);
                s.row(getString(R.string.settings_suggestions), null, String.valueOf(total), SettingsSheet.Mark.NEXT, () ->
                        s.choice(getString(R.string.settings_suggestions), labels(TOTALS), HomeChoices.indexOf(TOTALS, total), i -> {
                            ShelfReader.prefs(LauncherSettingsActivity.this).edit().putInt(ShelfReader.TOTAL, TOTALS[i]).commit();
                            changed();
                        }));
                s.row(getString(R.string.settings_cards_per_row), null, String.valueOf(perRow), SettingsSheet.Mark.NEXT, () ->
                        s.choice(getString(R.string.settings_cards_per_row), labels(PER_ROW), HomeChoices.indexOf(PER_ROW, perRow), i -> {
                            ShelfReader.prefs(LauncherSettingsActivity.this).edit().putInt(ShelfReader.PER_ROW, PER_ROW[i]).commit();
                            changed();
                        }));
                s.section(getString(R.string.settings_what_it_shows));
                boolean recent = ShelfReader.recentOn(LauncherSettingsActivity.this);
                s.row(getString(R.string.settings_recently_opened), getString(R.string.settings_recently_opened_detail), onOff(recent),
                        SettingsSheet.Mark.NONE, () -> {
                            ShelfReader.prefs(LauncherSettingsActivity.this).edit().putBoolean(ShelfReader.RECENT_ON, !recent).commit();
                            changed(); s.refresh();
                        });
                s.note(getString(R.string.settings_for_you_note));
            }
            @Override View visual(SettingsSheet s) { return preview(); }
            @Override String caption() { return previewCaption(); }
        };
    }

    private SettingsSheet.Page appearance() {
        return new SettingsSheet.Page(getString(R.string.settings_appearance)) {
            @Override void rows(SettingsSheet s) {
                String style = HomeChoices.wallpaper(choices);
                s.row(getString(R.string.wallpaper_label), getString(R.string.settings_wallpaper_detail), wallpaperLabel(style),
                        SettingsSheet.Mark.NEXT, () -> {
                    String[] labels = new String[HomeChoices.WALLPAPERS.length];
                    for (int i = 0; i < labels.length; i++) labels[i] = wallpaperLabel(HomeChoices.WALLPAPERS[i]);
                    s.choice(getString(R.string.wallpaper_label), labels, HomeChoices.indexOf(HomeChoices.WALLPAPERS, style), i -> {
                        choices.edit().putString(HomeChoices.WALLPAPER_KEY, HomeChoices.WALLPAPERS[i]).apply();
                        changed();
                    });
                });
                s.section(getString(R.string.settings_motion));
                s.row(getString(R.string.settings_animations), null, onOff(animations), SettingsSheet.Mark.NONE, () -> {
                    animations = !animations;
                    if (!animations) advancedEffects = false;
                    choices.edit().putBoolean("animations", animations).putBoolean("advanced_effects", advancedEffects).apply();
                    changed(); s.refresh();
                });
                s.row(getString(R.string.advanced_effects), getString(R.string.advanced_effects_warning), onOff(advancedEffects),
                        SettingsSheet.Mark.NONE, animations ? () -> {
                            advancedEffects = !advancedEffects;
                            choices.edit().putBoolean("advanced_effects", advancedEffects).apply();
                            changed(); s.refresh();
                        } : null);
            }
            @Override View visual(SettingsSheet s) { return preview(); }
            @Override String caption() { return wallpaperLabel(HomeChoices.wallpaper(choices)); }
        };
    }

    /** Which calendars show, for Home and for the screensaver apart; both live in the preview beside them. */
    private SettingsSheet.Page dates() {
        return new SettingsSheet.Page(getString(R.string.settings_dates)) {
            @Override void rows(SettingsSheet s) {
                for (String place : HomeChoices.DATE_PLACES) {
                    s.section(getString(HomeChoices.HOME.equals(place) ? R.string.settings_on_home : R.string.settings_on_screensaver));
                    for (boolean persian : new boolean[]{false, true}) {
                        boolean on = date(place, persian);
                        s.row(getString(persian ? R.string.settings_persian : R.string.settings_gregorian), null, onOff(on),
                                SettingsSheet.Mark.NONE, () -> {
                                    choices.edit().putBoolean(HomeChoices.dateKey(place, persian), !on).apply();
                                    changed(); s.refresh();
                                });
                    }
                }
            }
            @Override View visual(SettingsSheet s) {
                return new DatePreview(LauncherSettingsActivity.this, date(HomeChoices.HOME, false), date(HomeChoices.HOME, true),
                        date(HomeChoices.SCREENSAVER, false), date(HomeChoices.SCREENSAVER, true));
            }
        };
    }

    private SettingsSheet.Page start() {
        return new SettingsSheet.Page(getString(R.string.settings_start_and_home)) {
            @Override void rows(SettingsSheet s) {
                // Android's own value, read and written in place: with Google's ambient app disabled, the TV's own
                // "When to start" page is gone, and this row is the only place left to set it.
                long timeout = Settings.System.getLong(getContentResolver(), Settings.System.SCREEN_OFF_TIMEOUT, 600_000L);
                boolean writable = Settings.System.canWrite(LauncherSettingsActivity.this);
                String[] timeouts = new String[ScreensaverTimeout.CHOICES.length];
                for (int i = 0; i < timeouts.length; i++) timeouts[i] = timeoutLabel(ScreensaverTimeout.CHOICES[i]);
                s.row(getString(R.string.settings_screensaver_after),
                        getString(writable ? R.string.settings_screensaver_after_detail : R.string.settings_screensaver_after_locked),
                        timeoutLabel(timeout), writable ? SettingsSheet.Mark.NEXT : SettingsSheet.Mark.NONE,
                        !writable ? null : () -> s.choice(getString(R.string.settings_screensaver_after), timeouts,
                                ScreensaverTimeout.choice(timeout), i -> {
                                    try {
                                        Settings.System.putInt(getContentResolver(), Settings.System.SCREEN_OFF_TIMEOUT,
                                                (int) ScreensaverTimeout.CHOICES[i]);
                                    } catch (SecurityException | IllegalArgumentException refused) {
                                        Toast.makeText(LauncherSettingsActivity.this, R.string.not_available, Toast.LENGTH_SHORT).show();
                                    }
                                }));
                if (config.openOnStartChoice) s.row(getString(R.string.open_on_start_label), null, openOnStartLabel(),
                        SettingsSheet.Mark.NEXT, () -> openOnStart(s));
                s.section(getString(R.string.settings_leaves_home));
                s.row(getString(R.string.settings_default_home), null, null, SettingsSheet.Mark.LEAVES, () -> {
                    Toast.makeText(LauncherSettingsActivity.this, R.string.home_settings_help, Toast.LENGTH_LONG).show();
                    open(new Intent(Settings.ACTION_HOME_SETTINGS));
                });
            }
            @Override View visual(SettingsSheet s) { return s.icon(R.drawable.ic_home_settings); }
        };
    }

    /** Off, then every app with a TV entry point by name. Saved at once; it is read on the next boot. */
    private void openOnStart(SettingsSheet s) {
        PackageManager pm = getPackageManager();
        List<String[]> apps = new ArrayList<>();
        Intent tv = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
        for (ResolveInfo r : pm.queryIntentActivities(tv, 0)) {
            String pkg = r.activityInfo.packageName;
            if (pkg.equals(getPackageName())) continue;
            boolean seen = false;
            for (String[] a : apps) seen |= a[1].equals(pkg);
            if (!seen) apps.add(new String[]{r.loadLabel(pm).toString(), pkg});
        }
        Collections.sort(apps, (a, b) -> a[0].compareToIgnoreCase(b[0]));
        String[] labels = new String[apps.size() + 1];
        labels[0] = getString(R.string.off);
        String current = choices.getString(OpenOnStart.KEY, "");
        int checked = 0;
        for (int i = 0; i < apps.size(); i++) {
            labels[i + 1] = apps.get(i)[0];
            if (apps.get(i)[1].equals(current)) checked = i + 1;
        }
        s.choice(getString(R.string.open_on_start_label), labels, checked, which -> {
            if (which == 0) choices.edit().remove(OpenOnStart.KEY).apply();
            else {
                OpenOnStart.skipThisBoot(this);
                choices.edit().putString(OpenOnStart.KEY, apps.get(which - 1)[1]).apply();
            }
        });
    }

    // ---- values ------------------------------------------------------------------------------------

    private HomePreview preview() {
        return new HomePreview(this).set(columns, ShelfReader.perRow(this), rowsBelowDock, ShelfReader.enabled(this),
                HomeChoices.wallpaper(choices));
    }

    /** "6 suggestions, 3 at a time, 2 groups", or what For you being off means. */
    private String previewCaption() {
        if (!ShelfReader.enabled(this)) return getString(R.string.settings_for_you_off);
        int total = ShelfReader.total(this), perRow = ShelfReader.perRow(this);
        int groups = (total + perRow - 1) / perRow;
        return groups > 1 ? getString(R.string.settings_for_you_caption, total, perRow, groups)
                : getString(R.string.settings_for_you_summary, total, perRow);
    }

    private String forYouSummary() {
        if (!ShelfReader.enabled(this)) return getString(R.string.off);
        return getString(R.string.settings_for_you_summary, ShelfReader.total(this), ShelfReader.perRow(this));
    }

    private boolean date(String place, boolean persian) {
        return HomeChoices.date(choices, place, persian, config.shamsiDate);
    }

    /** The calendars in use, or nothing when Home and the screensaver differ: the page itself shows that. */
    private String datesSummary() {
        boolean gregorian = date(HomeChoices.HOME, false), persian = date(HomeChoices.HOME, true);
        if (gregorian != date(HomeChoices.SCREENSAVER, false) || persian != date(HomeChoices.SCREENSAVER, true)) return null;
        return getString(gregorian && persian ? R.string.settings_dates_both : gregorian ? R.string.settings_dates_gregorian
                : persian ? R.string.settings_dates_persian : R.string.off);
    }

    private String wallpaperLabel(String style) {
        return getString(HomeChoices.SOFT.equals(style) ? R.string.settings_wallpaper_soft
                : HomeChoices.PLAIN.equals(style) ? R.string.settings_wallpaper_plain : R.string.settings_wallpaper_art);
    }


    private String onOff(boolean on) {
        return getString(on ? R.string.on : R.string.off);
    }

    private static String[] labels(int[] values) {
        String[] out = new String[values.length];
        for (int i = 0; i < values.length; i++) out[i] = String.valueOf(values[i]);
        return out;
    }

    /** The picked app's name, its package when it is gone, or Off. */
    private String openOnStartLabel() {
        String pkg = choices.getString(OpenOnStart.KEY, "");
        if (pkg.isEmpty()) return getString(R.string.off);
        try {
            PackageManager pm = getPackageManager();
            return pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
        } catch (PackageManager.NameNotFoundException e) {
            return pkg;
        }
    }

    // ---- saving ------------------------------------------------------------------------------------

    /**
     * A choice was saved. Home rebuilds when it next resumes because the change count moved, whether these
     * settings are left with Back or with the remote's Home button (which cancels the activity result).
     */
    private void changed() {
        setResult(RESULT_OK);
        choices.edit().putLong(Config.SETTINGS_REVISION_KEY,
                choices.getLong(Config.SETTINGS_REVISION_KEY, 0) + 1).apply();
    }

    /** Leaves with an action for Home: edit the dock, reorder, or open Apps in For you. */
    /** "10 minutes", "1 hour" or "Never"; a value set elsewhere shows as its minutes. */
    private String timeoutLabel(long ms) {
        if (ScreensaverTimeout.never(ms)) return getString(R.string.settings_never);
        long minutes = ScreensaverTimeout.minutes(ms);
        return minutes == 60 ? getString(R.string.settings_one_hour) : getString(R.string.settings_minutes, minutes);
    }

    private void finishWith(String extra) {
        setResult(RESULT_OK, new Intent().putExtra(extra, true));
        finish();
    }

    private void followTheme() {
        SharedPreferences.Editor edit = choices.edit();
        for (String place : HomeChoices.DATE_PLACES)
            edit.remove(HomeChoices.dateKey(place, false)).remove(HomeChoices.dateKey(place, true));
        edit.remove("columns").remove(Config.ROWS_BELOW_DOCK_KEY).remove("animations")
                .remove("advanced_effects").remove(Config.WALLPAPER_CHOICE_KEY).remove(Config.DOCK_OPACITY_KEY)
                .remove(OpenOnStart.KEY).remove(HomeChoices.WALLPAPER_KEY).remove(HomeChoices.OLD_IDLE_CLOCK_KEY).commit();
        config = Config.load(this);
        columns = config.columns;
        rowsBelowDock = config.rowsBelowDock;
        animations = config.animations;
        advancedEffects = config.animations && config.advancedEffects;
        changed();
    }

    private boolean hasOnTvChoices() {
        for (String place : HomeChoices.DATE_PLACES)
            if (choices.contains(HomeChoices.dateKey(place, false)) || choices.contains(HomeChoices.dateKey(place, true))) return true;
        return choices.contains("columns") || choices.contains(Config.ROWS_BELOW_DOCK_KEY)
                || choices.contains("animations") || choices.contains("advanced_effects")
                || choices.contains(Config.WALLPAPER_CHOICE_KEY) || choices.contains(Config.DOCK_OPACITY_KEY)
                || choices.contains(OpenOnStart.KEY) || choices.contains(HomeChoices.WALLPAPER_KEY);
    }

    private void open(Intent intent) {
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this, R.string.not_available, Toast.LENGTH_LONG).show();
        }
    }
}
