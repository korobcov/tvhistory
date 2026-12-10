package com.nsof.tvhistory;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The apps the viewer can start from here: launchers of this box, once each, by name. */
final class AppList {

    static final class App {
        final String pkg;
        final String label;
        final Drawable icon;
        final Intent launch;

        App(String pkg, String label, Drawable icon, Intent launch) {
            this.pkg = pkg;
            this.label = label;
            this.icon = icon;
            this.launch = launch;
        }
    }

    private AppList() {}

    static List<App> launchers(Context ctx) {
        PackageManager pm = ctx.getPackageManager();
        Map<String, ResolveInfo> found = new LinkedHashMap<>();

        Intent tv = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
        for (ResolveInfo ri : pm.queryIntentActivities(tv, 0)) {
            found.put(ri.activityInfo.packageName, ri);
        }
        Intent phone = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        for (ResolveInfo ri : pm.queryIntentActivities(phone, 0)) {
            if (!found.containsKey(ri.activityInfo.packageName)) found.put(ri.activityInfo.packageName, ri);
        }

        List<App> apps = new ArrayList<>();
        for (Map.Entry<String, ResolveInfo> e : found.entrySet()) {
            String pkg = e.getKey();
            if (ctx.getPackageName().equals(pkg)) continue;
            ResolveInfo ri = e.getValue();
            CharSequence label = ri.loadLabel(pm);
            Intent launch = pm.getLaunchIntentForPackage(pkg);
            if (launch == null) launch = pm.getLeanbackLaunchIntentForPackage(pkg);
            if (launch == null) continue;
            apps.add(new App(pkg, label == null ? pkg : label.toString().trim(), ri.loadIcon(pm), launch));
        }
        Collections.sort(apps, new Comparator<App>() {
            @Override public int compare(App a, App b) { return a.label.compareToIgnoreCase(b.label); }
        });
        return apps;
    }
}
