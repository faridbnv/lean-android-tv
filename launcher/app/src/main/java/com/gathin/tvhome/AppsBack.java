package com.gathin.tvhome;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Notices an app the owner had switched off that is on again: Android switches a system app back on whenever an update
 * replaces it. Home keeps the names of what is off and compares; it can only say so, switching off takes adb.
 */
final class AppsBack {
    private static final String KEY = "apps";
    private final SharedPreferences store;
    /** What is off now: remembered once the owner has seen what came back. */
    private final Set<String> off = new HashSet<>();
    /** The names people see, of the apps that came back; their packages, in the same order. */
    final List<String> labels = new ArrayList<>(), packages;

    /** Asks PackageManager for every app (tens of milliseconds): worker thread only. */
    AppsBack(Context context) {
        store = context.getSharedPreferences("switched_off", Context.MODE_PRIVATE);
        PackageManager pm = context.getPackageManager();
        Set<String> on = new HashSet<>();
        for (ApplicationInfo app : pm.getInstalledApplications(PackageManager.MATCH_DISABLED_COMPONENTS)) {
            if (app.enabled) on.add(app.packageName);
            else if (pm.getApplicationEnabledSetting(app.packageName) == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER) off.add(app.packageName);
        }
        packages = back(store.getStringSet(KEY, Collections.emptySet()), on);
        for (String name : packages) {
            String label = name;
            try { label = pm.getApplicationLabel(pm.getApplicationInfo(name, 0)).toString(); }
            catch (PackageManager.NameNotFoundException gone) { /* its package name will do */ }
            labels.add(label);
        }
        if (packages.isEmpty()) seen();
    }

    /** Off when last seen and on now. An app that is no longer installed did not come back. */
    static List<String> back(Set<String> wasOff, Set<String> on) {
        List<String> back = new ArrayList<>(wasOff);
        back.retainAll(on);
        Collections.sort(back);
        return back;
    }

    /** The owner knows: each return is told once. */
    void seen() {
        store.edit().putStringSet(KEY, off).apply();
    }
}
