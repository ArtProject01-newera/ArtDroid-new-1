package com.alfadesk.artdroid.model;

import android.content.pm.ApplicationInfo;

public class AppEntry {
    public String label;
    public String originalLabel;
    public String packageName;
    public String activityName;
    public ApplicationInfo applicationInfo;
    public boolean isBuiltin;
    public String builtinKey;
    public int launchCount;
    public int notificationCount;

    public AppEntry(String label, String packageName, String activityName) {
        this.label = label;
        this.originalLabel = label;
        this.packageName = packageName;
        this.activityName = activityName;
        this.isBuiltin = false;
    }

    public static AppEntry builtin(String label, String builtinKey) {
        AppEntry entry = new AppEntry(label, "com.alfadesk.artdroid", builtinKey);
        entry.isBuiltin = true;
        entry.builtinKey = builtinKey;
        return entry;
    }

    public String getUniqueKey() {
        return isBuiltin ? ("builtin:" + builtinKey) : (packageName + "/" + activityName);
    }
}
