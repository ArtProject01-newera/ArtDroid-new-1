package com.alfadesk.artdroid;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.provider.Settings;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.alfadesk.artdroid.model.AppEntry;
import com.alfadesk.artdroid.service.ArtNotificationListenerService;
import com.alfadesk.artdroid.utils.ConfigManager;
import com.alfadesk.artdroid.utils.IconCache;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AppManager {
    public interface AppsLoadedCallback {
        void onAppsLoaded(List<AppEntry> apps);
    }

    private final Context context;
    private final ConfigManager config;
    private final IconCache iconCache;
    private final ExecutorService executor = Executors.newFixedThreadPool(2);
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final List<AppEntry> cachedApps = new ArrayList<>();
    private final Map<String, String> apkLabelCache = new ConcurrentHashMap<>();

    public AppManager(Context context) {
        this.context = context.getApplicationContext();
        this.config = new ConfigManager(this.context);
        this.iconCache = IconCache.getInstance(this.context);
    }

    public List<AppEntry> getBuiltinApps() {
        List<AppEntry> list = new ArrayList<>();
        list.add(AppEntry.builtin("File Manager", "file_manager"));
        list.add(AppEntry.builtin("Browser", "browser"));
        list.add(AppEntry.builtin("Calculator", "calculator"));
        list.add(AppEntry.builtin("Notes", "notes"));
        list.add(AppEntry.builtin("Calendar", "calendar"));
        list.add(AppEntry.builtin("Clock", "clock"));
        list.add(AppEntry.builtin("Photos", "photos"));
        list.add(AppEntry.builtin("Music Player", "music"));
        list.add(AppEntry.builtin("Video Player", "video"));
        list.add(AppEntry.builtin("PDF Viewer", "pdf"));
        list.add(AppEntry.builtin("Text Editor", "text_editor"));
        list.add(AppEntry.builtin("Web Apps", "webapp_manager"));
        list.add(AppEntry.builtin("System Info", "system_info"));
        list.add(AppEntry.builtin("Settings", "settings"));
        for (AppEntry e : list) {
            e.originalLabel = e.label;
            String custom = config.getCustomAppLabel(e.getUniqueKey());
            if (!custom.isEmpty()) e.label = custom;
        }
        return list;
    }

    public void loadInstalledAppsAsync(AppsLoadedCallback callback) {
        executor.execute(() -> {
            List<AppEntry> result = new ArrayList<>(getBuiltinApps());
            Set<String> seenKeys = new HashSet<>();
            PackageManager pm = context.getPackageManager();

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                try {
                    LauncherApps launcherApps = (LauncherApps) context.getSystemService(Context.LAUNCHER_APPS_SERVICE);
                    if (launcherApps != null) {
                        List<LauncherActivityInfo> activities = launcherApps.getActivityList(null, Process.myUserHandle());
                        if (activities != null) {
                            for (LauncherActivityInfo lai : activities) {
                                if (lai == null || lai.getComponentName() == null) continue;
                                String pkg = lai.getComponentName().getPackageName();
                                String act = lai.getComponentName().getClassName();
                                if (context.getPackageName().equals(pkg)) continue;

                                ApplicationInfo appInfo = lai.getApplicationInfo();
                                String appName = null;
                                if (appInfo != null) {
                                    CharSequence cs = pm.getApplicationLabel(appInfo);
                                    if (cs != null) appName = cs.toString().trim();
                                }
                                if (appName == null || appName.isEmpty()) {
                                    CharSequence lcs = lai.getLabel();
                                    appName = lcs != null ? lcs.toString().trim() : pkg;
                                }

                                AppEntry entry = new AppEntry(appName, pkg, act);
                                entry.applicationInfo = appInfo;
                                entry.originalLabel = appName;
                                String custom = config.getCustomAppLabel(entry.getUniqueKey());
                                if (!custom.isEmpty()) entry.label = custom;
                                entry.launchCount = config.getLaunchCount(entry.getUniqueKey());
                                entry.notificationCount = ArtNotificationListenerService.getBadgeCount(pkg);
                                if (seenKeys.add(entry.getUniqueKey())) {
                                    result.add(entry);
                                }
                            }
                        }
                    }
                } catch (Exception ignored) {
                }
            }

            Intent mainIntent = new Intent(Intent.ACTION_MAIN, null);
            mainIntent.addCategory(Intent.CATEGORY_LAUNCHER);

            List<ResolveInfo> infos = pm.queryIntentActivities(mainIntent, 0);
            if (infos != null) {
                for (ResolveInfo ri : infos) {
                    if (ri == null || ri.activityInfo == null) continue;
                    String pkg = ri.activityInfo.packageName;
                    String act = ri.activityInfo.name;
                    if (context.getPackageName().equals(pkg)) continue;
                    String uniqueKey = pkg + "/" + act;
                    if (seenKeys.contains(uniqueKey)) continue;

                    ApplicationInfo appInfo = ri.activityInfo.applicationInfo;
                    String appName = null;
                    if (appInfo != null) {
                        CharSequence cs = pm.getApplicationLabel(appInfo);
                        if (cs != null) appName = cs.toString().trim();
                    }
                    if (appName == null || appName.isEmpty()) {
                        CharSequence rcs = ri.loadLabel(pm);
                        appName = rcs != null ? rcs.toString().trim() : pkg;
                    }

                    AppEntry entry = new AppEntry(appName, pkg, act);
                    entry.applicationInfo = appInfo;
                    entry.originalLabel = appName;
                    String custom = config.getCustomAppLabel(uniqueKey);
                    if (!custom.isEmpty()) entry.label = custom;
                    entry.launchCount = config.getLaunchCount(uniqueKey);
                    entry.notificationCount = ArtNotificationListenerService.getBadgeCount(pkg);
                    if (seenKeys.add(uniqueKey)) {
                        result.add(entry);
                    }
                }
            }

            Collections.sort(result, new Comparator<AppEntry>() {
                @Override
                public int compare(AppEntry a, AppEntry b) {
                    return a.label.compareToIgnoreCase(b.label);
                }
            });

            synchronized (cachedApps) {
                cachedApps.clear();
                cachedApps.addAll(result);
            }
            mainHandler.post(() -> {
                if (callback != null) callback.onAppsLoaded(new ArrayList<>(result));
            });
        });
    }

    public List<AppEntry> getCachedApps() {
        synchronized (cachedApps) {
            if (cachedApps.isEmpty()) {
                return getBuiltinApps();
            }
            return new ArrayList<>(cachedApps);
        }
    }

    public List<AppEntry> searchApps(String query) {
        String q = query == null ? "" : query.trim().toLowerCase(Locale.US);
        List<AppEntry> all = getCachedApps();
        if (q.isEmpty()) return all;
        List<AppEntry> filtered = new ArrayList<>();
        for (AppEntry app : all) {
            if (app.label.toLowerCase(Locale.US).contains(q)
                    || app.packageName.toLowerCase(Locale.US).contains(q)) {
                filtered.add(app);
            }
        }
        return filtered;
    }

    public List<AppEntry> getRecommendedApps() {
        List<AppEntry> all = getCachedApps();
        for (AppEntry app : all) {
            app.launchCount = config.getLaunchCount(app.getUniqueKey());
        }
        Collections.sort(all, new Comparator<AppEntry>() {
            @Override
            public int compare(AppEntry a, AppEntry b) {
                return Integer.compare(b.launchCount, a.launchCount);
            }
        });
        return all.subList(0, Math.min(6, all.size()));
    }

    public AppEntry findByKey(String uniqueKey) {
        if (uniqueKey == null) return null;
        for (AppEntry app : getCachedApps()) {
            if (uniqueKey.equals(app.getUniqueKey())) {
                return app;
            }
        }
        return null;
    }

    public int getBuiltinIconRes(String builtinKey) {
        if ("file_manager".equals(builtinKey)) return R.drawable.ic_file_manager;
        if ("browser".equals(builtinKey)) return R.drawable.ic_browser;
        if ("calculator".equals(builtinKey)) return R.drawable.ic_calculator;
        if ("notes".equals(builtinKey)) return R.drawable.ic_notes;
        if ("calendar".equals(builtinKey)) return R.drawable.ic_calendar;
        if ("clock".equals(builtinKey)) return R.drawable.ic_clock;
        if ("photos".equals(builtinKey)) return R.drawable.ic_photos;
        if ("music".equals(builtinKey)) return R.drawable.ic_music;
        if ("video".equals(builtinKey)) return R.drawable.ic_video;
        if ("pdf".equals(builtinKey)) return R.drawable.ic_pdf;
        if ("text_editor".equals(builtinKey)) return R.drawable.ic_text_editor;
        if ("webapp_manager".equals(builtinKey)) return R.drawable.ic_webapp;
        if ("system_info".equals(builtinKey)) return R.drawable.ic_system_info;
        if ("settings".equals(builtinKey)) return R.drawable.ic_app_settings;
        return R.drawable.ic_folder;
    }

    public Drawable resolveOriginalDrawable(AppEntry app) {
        if (app == null) return null;
        PackageManager pm = context.getPackageManager();

        if (app.isBuiltin) {
            return ContextCompat.getDrawable(context, getBuiltinIconRes(app.builtinKey));
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP && app.packageName != null && !app.packageName.isEmpty()) {
            try {
                LauncherApps launcherApps = (LauncherApps) context.getSystemService(Context.LAUNCHER_APPS_SERVICE);
                if (launcherApps != null) {
                    List<LauncherActivityInfo> list = launcherApps.getActivityList(app.packageName, Process.myUserHandle());
                    if (list != null) {
                        for (LauncherActivityInfo lai : list) {
                            if (lai == null || lai.getComponentName() == null) continue;
                            if (app.activityName == null || app.activityName.isEmpty()
                                    || app.activityName.equals(lai.getComponentName().getClassName())) {
                                ApplicationInfo laiInfo = lai.getApplicationInfo();
                                if (app.applicationInfo == null && laiInfo != null) {
                                    app.applicationInfo = laiInfo;
                                }
                                Drawable appIcon = (laiInfo != null) ? pm.getApplicationIcon(laiInfo) : null;
                                if (appIcon != null) return appIcon;
                                Drawable badged = lai.getBadgedIcon(0);
                                if (badged != null) return badged;
                            }
                        }
                    }
                }
            } catch (Exception ignored) {
            }
        }

        try {
            ApplicationInfo appInfo = app.applicationInfo;
            if (appInfo == null && app.packageName != null && !app.packageName.isEmpty()) {
                appInfo = pm.getApplicationInfo(app.packageName, 0);
                app.applicationInfo = appInfo;
            }
            if (appInfo != null) {
                Drawable appIcon = pm.getApplicationIcon(appInfo);
                if (appIcon != null) return appIcon;
            }
        } catch (Exception ignored) {
        }

        if (app.packageName != null && !app.packageName.isEmpty()) {
            try {
                if (app.activityName != null && !app.activityName.isEmpty()) {
                    Intent intent = new Intent(Intent.ACTION_MAIN);
                    intent.addCategory(Intent.CATEGORY_LAUNCHER);
                    intent.setComponent(new ComponentName(app.packageName, app.activityName));
                    ResolveInfo ri = pm.resolveActivity(intent, 0);
                    if (ri != null) {
                        Drawable d = ri.loadIcon(pm);
                        if (d != null) return d;
                    }
                }
                Drawable d = pm.getApplicationIcon(app.packageName);
                if (d != null) return d;
            } catch (Exception ignored) {
            }
        }

        return pm.getDefaultActivityIcon();
    }

    public void bindAppIcon(ImageView target, AppEntry app) {
        if (target == null || app == null) return;
        target.setScaleType(ImageView.ScaleType.FIT_CENTER);
        target.setAdjustViewBounds(true);

        String requestKey = app.getUniqueKey();
        target.setTag(R.id.art_icon_tag, requestKey);

        String customUri = config.getCustomIconUri(requestKey);
        if (!customUri.isEmpty()) {
            Bitmap cachedCustom = iconCache.get("custom:" + customUri);
            if (cachedCustom != null) {
                target.setImageBitmap(cachedCustom);
                return;
            }
            target.setImageDrawable(null);
            executor.execute(() -> {
                Bitmap bmp = IconCache.loadBitmapFromUri(context, customUri, 256);
                if (bmp != null) {
                    iconCache.put("custom:" + customUri, bmp);
                    mainHandler.post(() -> {
                        if (requestKey.equals(target.getTag(R.id.art_icon_tag))) {
                            target.setImageBitmap(bmp);
                        }
                    });
                }
            });
            return;
        }

        if (app.isBuiltin) {
            target.setImageResource(getBuiltinIconRes(app.builtinKey));
            return;
        }

        Drawable cached = iconCache.getDrawable(context, requestKey);
        if (cached != null) {
            target.setImageDrawable(cached);
            return;
        }

        target.setImageDrawable(null);
        executor.execute(() -> {
            Drawable d = resolveOriginalDrawable(app);
            if (d != null) {
                iconCache.putDrawable(requestKey, d);
                mainHandler.post(() -> {
                    if (requestKey.equals(target.getTag(R.id.art_icon_tag))) {
                        Drawable fresh = iconCache.getDrawable(context, requestKey);
                        target.setImageDrawable(fresh != null ? fresh : d);
                    }
                });
            }
        });
    }

    public void bindIconByKey(ImageView target, String uniqueKey) {
        if (target == null || uniqueKey == null) return;
        target.setScaleType(ImageView.ScaleType.FIT_CENTER);
        target.setAdjustViewBounds(true);

        if (uniqueKey.startsWith("builtin:")) {
            String builtinKey = uniqueKey.substring("builtin:".length());
            target.setTag(R.id.art_icon_tag, uniqueKey);
            target.setImageResource(getBuiltinIconRes(builtinKey));
            return;
        }
        if (uniqueKey.startsWith("webapp:")) {
            target.setTag(R.id.art_icon_tag, uniqueKey);
            target.setImageResource(R.drawable.ic_webapp);
            return;
        }

        AppEntry found = findByKey(uniqueKey);
        if (found != null) {
            bindAppIcon(target, found);
            return;
        }

        int slash = uniqueKey.indexOf('/');
        String pkg = slash >= 0 ? uniqueKey.substring(0, slash) : uniqueKey;
        String act = slash >= 0 ? uniqueKey.substring(slash + 1) : "";
        AppEntry fallback = new AppEntry(pkg, pkg, act);
        bindAppIcon(target, fallback);
    }

    public void bindApkFileIcon(ImageView target, TextView metaTarget, String apkPath, String fallbackMeta) {
        if (target == null) return;
        target.setScaleType(ImageView.ScaleType.FIT_CENTER);
        target.setAdjustViewBounds(true);

        if (apkPath == null || apkPath.isEmpty()) {
            target.setTag(R.id.art_icon_tag, null);
            target.setImageResource(R.drawable.ic_apk);
            return;
        }

        String tagKey = "apk:" + apkPath;
        target.setTag(R.id.art_icon_tag, tagKey);
        if (metaTarget != null) {
            metaTarget.setTag(R.id.art_icon_tag, tagKey);
        }

        Drawable cached = iconCache.getDrawable(context, tagKey);
        if (cached != null) {
            target.setImageDrawable(cached);
            String cachedAppName = apkLabelCache.get(apkPath);
            if (metaTarget != null && cachedAppName != null && !cachedAppName.isEmpty()) {
                metaTarget.setText(fallbackMeta != null && !fallbackMeta.isEmpty()
                        ? (cachedAppName + " · " + fallbackMeta)
                        : cachedAppName);
            }
            return;
        }

        target.setImageResource(R.drawable.ic_apk);
        executor.execute(() -> {
            try {
                PackageManager pm = context.getPackageManager();
                PackageInfo pkgInfo = pm.getPackageArchiveInfo(apkPath, 0);
                if (pkgInfo != null && pkgInfo.applicationInfo != null) {
                    pkgInfo.applicationInfo.sourceDir = apkPath;
                    pkgInfo.applicationInfo.publicSourceDir = apkPath;
                    Drawable apkIcon = pm.getApplicationIcon(pkgInfo.applicationInfo);
                    CharSequence labelCs = pm.getApplicationLabel(pkgInfo.applicationInfo);
                    String appLabel = labelCs != null ? labelCs.toString().trim() : "";

                    if (apkIcon != null) {
                        iconCache.putDrawable(tagKey, apkIcon);
                    }
                    if (!appLabel.isEmpty()) {
                        apkLabelCache.put(apkPath, appLabel);
                    }

                    mainHandler.post(() -> {
                        if (tagKey.equals(target.getTag(R.id.art_icon_tag))) {
                            Drawable fresh = iconCache.getDrawable(context, tagKey);
                            if (fresh != null) {
                                target.setImageDrawable(fresh);
                            } else if (apkIcon != null) {
                                target.setImageDrawable(apkIcon);
                            }
                        }
                        if (metaTarget != null && !appLabel.isEmpty()
                                && tagKey.equals(metaTarget.getTag(R.id.art_icon_tag))) {
                            metaTarget.setText(fallbackMeta != null && !fallbackMeta.isEmpty()
                                    ? (appLabel + " · " + fallbackMeta)
                                    : appLabel);
                        }
                    });
                }
            } catch (Exception ignored) {
            }
        });
    }

    public void invalidatePackage(String packageName) {
        if (packageName == null || packageName.isEmpty()) return;
        iconCache.removeByPackage(packageName);
    }

    public boolean launchExternalApp(String packageName, String activityName) {
        try {
            Intent intent;
            if (activityName != null && !activityName.isEmpty()) {
                intent = new Intent(Intent.ACTION_MAIN);
                intent.addCategory(Intent.CATEGORY_LAUNCHER);
                intent.setComponent(new ComponentName(packageName, activityName));
            } else {
                intent = context.getPackageManager().getLaunchIntentForPackage(packageName);
            }
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(intent);
                config.incrementLaunchCount(packageName + "/" + (activityName != null ? activityName : ""));
                return true;
            }
        } catch (Exception ignored) {
        }
        return false;
    }

    public void openAppInfo(String packageName) {
        try {
            Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            intent.setData(Uri.parse("package:" + packageName));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
        } catch (Exception ignored) {
        }
    }

    public void uninstallApp(String packageName) {
        try {
            Intent intent = new Intent(Intent.ACTION_DELETE);
            intent.setData(Uri.parse("package:" + packageName));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
        } catch (Exception ignored) {
        }
    }

    public void trimMemory() {
        iconCache.clear();
        apkLabelCache.clear();
    }
}
