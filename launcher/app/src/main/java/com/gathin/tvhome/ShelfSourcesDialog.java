package com.gathin.tvhome;

import android.app.Dialog;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.view.KeyEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

/**
 * Apps in For you (screen 17, "sources" in the code) in the shared settings layout: every app that shares rows with the TV, off until switched on,
 * then how often each one's suggestions appear and, for an app with several categories (its preview channels and
 * the kinds of its Watch Next rows), which of them. Everything comes from what the apps publish (SourceCatalog). Full screen over Home; Back returns one page, then closes.
 */
final class ShelfSourcesDialog {
    private static final String[] WEIGHTS = {"Don’t show", "Show some", "Show more"};
    private static final String[] WEIGHT_HELP = {"Exclude this app’s suggestions.", "Include this app in the mix.", "A larger share, and up to three unfinished titles."};
    private final Context context;
    private final ShelfReader.Result data;
    private final Runnable changed, categoriesChanged, hide;
    private final Dialog dialog;
    private final SettingsSheet sheet;
    private final Map<String, Drawable> icons;

    ShelfSourcesDialog(Context c, ShelfReader.Result data, Map<String, Drawable> icons, boolean reducedMotion, Runnable changed, Runnable categoriesChanged, Runnable hide) {
        context = c; this.data = data; this.icons = icons; this.changed = changed; this.categoriesChanged = categoriesChanged; this.hide = hide;
        dialog = new Dialog(c, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        sheet = new SettingsSheet(c, reducedMotion, dialog::dismiss);
        dialog.setContentView(sheet);
        dialog.setOnKeyListener((d, code, event) -> {
            if (code != KeyEvent.KEYCODE_BACK && code != KeyEvent.KEYCODE_ESCAPE) return false;
            if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled()) sheet.back();
            return true;
        });
        Window window = dialog.getWindow();
        if (window != null) window.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT);
        sheet.open(root());
    }

    Dialog dialog() { return dialog; }

    private SettingsSheet.Page root() {
        return new SettingsSheet.Page(context.getString(R.string.settings_sources)) {
            @Override void rows(SettingsSheet s) {
                s.section("Apps");
                for (String owner : data.sources) {
                    List<SourceCatalog.Category> categories = data.categories(owner);
                    int on = 0, items = categories.isEmpty() ? 1 : 0;   // no channel known: its items came without one
                    for (SourceCatalog.Category category : categories) {
                        items += category.count;
                        if (ShelfReader.categoryOn(context, owner, category.id)) on++;
                    }
                    int weight = ShelfReader.weights(context).getOrDefault(owner, 0);
                    View row = s.row(ShelfReader.appName(context, owner), items == 0 ? SourceCatalog.items(0) : null,
                            SourceCatalog.summary(weight, on, categories.size(), Math.max(1, items)),
                            SettingsSheet.Mark.NEXT, () -> s.open(app(owner)));
                    s.lead(row, icon(owner), alpha(owner));
                }
                s.note(data.sources.isEmpty() ? "No apps are sharing suggestions yet. New sources appear here automatically."
                        : context.getString(R.string.sources_only_sharing));
                s.section("Row options");
                int hidden = ShelfReader.prefs(context).getStringSet("hidden", new HashSet<>()).size();
                if (hidden > 0) s.row("Restore hidden suggestions", hidden + (hidden == 1 ? " item hidden" : " items hidden"), null,
                        SettingsSheet.Mark.NONE, () -> {
                            ShelfReader.prefs(context).edit().remove("hidden").apply(); changed.run(); s.refresh();
                        });
                s.row("Hide the For you row", "Turn it back on in Launcher settings.", null, SettingsSheet.Mark.NONE,
                        () -> { dialog.dismiss(); hide.run(); });
                s.row("Done", null, null, SettingsSheet.Mark.NONE, dialog::dismiss);
            }
            /** The apps themselves, the ones left out faded. */
            @Override View visual(SettingsSheet s) {
                List<Drawable> shown = new ArrayList<>();
                List<Float> alphas = new ArrayList<>();
                for (String owner : data.sources) { shown.add(icon(owner)); alphas.add(alpha(owner)); }
                return shown.isEmpty() ? s.icon(R.drawable.ic_tune) : s.icons(shown, alphas);
            }
            @Override String caption() { return context.getString(R.string.sources_caption); }
        };
    }

    private SettingsSheet.Page app(String owner) {
        return new SettingsSheet.Page(ShelfReader.appName(context, owner)) {
            @Override void rows(SettingsSheet s) {
                int current = ShelfReader.weights(context).getOrDefault(owner, 0);
                for (int i = 0; i < WEIGHTS.length; i++) {
                    final int value = i;
                    s.row(WEIGHTS[i], WEIGHT_HELP[i], null, i == current ? SettingsSheet.Mark.CHECK : SettingsSheet.Mark.NONE, () -> {
                        ShelfReader.prefs(context).edit().putInt("weight_" + owner, value).apply(); changed.run(); s.back();
                    });
                }
                List<SourceCatalog.Category> categories = data.categories(owner);
                if (categories.size() < 2) return;   // one category is the app itself: its weight above decides
                s.section("Categories");
                for (SourceCatalog.Category category : categories) {
                    boolean on = ShelfReader.categoryOn(context, owner, category.id);
                    s.row(category.label, SourceCatalog.items(category.count), on ? null : "Off",
                            on ? SettingsSheet.Mark.CHECK : SettingsSheet.Mark.NONE, () -> {
                                ShelfReader.setCategory(context, owner, category.id, !on);
                                categoriesChanged.run();
                                s.refresh();
                            });
                }
            }
            @Override View visual(SettingsSheet s) {
                return s.icons(Collections.singletonList(icon(owner)), Collections.singletonList(1f));
            }
            @Override String caption() {
                List<SourceCatalog.Category> categories = data.categories(owner);
                if (categories.size() != 1) return context.getString(R.string.sources_app_caption);
                return categories.get(0).label + " · " + SourceCatalog.items(categories.get(0).count);
            }
        };
    }

    private float alpha(String owner) { return ShelfReader.weights(context).getOrDefault(owner, 0) > 0 ? 1f : 0.35f; }

    private Drawable icon(String owner) { return icons.computeIfAbsent(owner, pkg -> icon(context, pkg)); }

    /** Opens the app's resources (tens of milliseconds each): ForYouShelf calls it on a worker thread. */
    static Drawable icon(Context context, String owner) {
        try { return context.getPackageManager().getApplicationIcon(owner); }
        catch (PackageManager.NameNotFoundException gone) { return context.getPackageManager().getDefaultActivityIcon(); }
    }
}
