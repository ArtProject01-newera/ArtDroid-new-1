package com.alfadesk.artdroid;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.widget.ImageView;

import androidx.core.content.ContextCompat;

import com.alfadesk.artdroid.model.AppEntry;
import com.alfadesk.artdroid.service.ArtNotificationListenerService;
import com.alfadesk.artdroid.utils.ConfigManager;
import com.alfadesk.artdroid.utils.IconCache;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AppManager {
    public interface AppsLoadedCallback {
        void onAppsLoaded(List<AppEntry> apps);
    }

    private final Context context;
    private final ConfigManager config;
    private final IconCache iconCache;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final List<AppEntry> cachedApps = new ArrayList<>();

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
            String custom = config.getCustomAppLabel(e.getUniqueKey());
            if (!custom.isEmpty()) e.label = custom;
        }
        return list;
    }

    public void loadInstalledAppsAsync(AppsLoadedCallback callback) {
        executor.execute(() -> {
            List<AppEntry> result = new ArrayList<>(getBuiltinApps());
            PackageManager pm = context.getPackageManager();
            Intent mainIntent = new Intent(Intent.ACTION_MAIN, null);
            mainIntent.addCategory(Intent.CATEGORY_LAUNCHER);

            List<ResolveInfo> infos = pm.queryIntentActivities(mainIntent, 0);
            for (ResolveInfo ri : infos) {
                if (ri.activityInfo == null) continue;
                String pkg = ri.activityInfo.packageName;
                if (context.getPackageName().equals(pkg)) continue;
                String label = ri.loadLabel(pm).toString();
                AppEntry entry = new AppEntry(label, pkg, ri.activityInfo.name);
                String custom = config.getCustomAppLabel(entry.getUniqueKey());
                if (!custom.isEmpty()) entry.label = custom;
                entry.launchCount = config.getLaunchCount(entry.getUniqueKey());
                entry.notificationCount = ArtNotificationListenerService.getBadgeCount(pkg);
                result.add(entry);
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
        if ("system_info".equals(builtinKey)) return R.drawable.ic_desktop_workspace;
        if ("settings".equals(builtinKey)) return R.drawable.ic_settings;
        return R.drawable.ic_folder;
    }

    public void bindAppIcon(ImageView target, AppEntry app) {
        if (target == null || app == null) return;
        String customUri = config.getCustomIconUri(app.getUniqueKey());
        if (!customUri.isEmpty()) {
            Bitmap cachedCustom = iconCache.get("custom:" + customUri);
            if (cachedCustom != null) {
                target.setImageBitmap(cachedCustom);
                return;
            }
            executor.execute(() -> {
                Bitmap bmp = IconCache.loadBitmapFromUri(context, customUri, 128);
                if (bmp != null) {
                    iconCache.put("custom:" + customUri, bmp);
                    mainHandler.post(() -> target.setImageBitmap(bmp));
                }
            });
            return;
        }

        if (app.isBuiltin) {
            target.setImageResource(getBuiltinIconRes(app.builtinKey));
            return;
        }

        String cacheKey = app.getUniqueKey();
        Bitmap cached = iconCache.get(cacheKey);
        if (cached != null) {
            target.setImageBitmap(cached);
            return;
        }

        target.setImageResource(R.drawable.ic_apk);
        executor.execute(() -> {
            try {
                PackageManager pm = context.getPackageManager();
                Intent intent = new Intent(Intent.ACTION_MAIN);
                intent.addCategory(Intent.CATEGORY_LAUNCHER);
                intent.setComponent(new ComponentName(app.packageName, app.activityName));
                ResolveInfo ri = pm.resolveActivity(intent, 0);
                Drawable d = (ri != null) ? ri.loadIcon(pm) : pm.getApplicationIcon(app.packageName);
                Bitmap bmp = IconCache.drawableToBitmap(d, 128);
                if (bmp != null) {
                    iconCache.put(cacheKey, bmp);
                    mainHandler.post(() -> target.setImageBitmap(bmp));
                }
            } catch (Exception ignored) {
            }
        });
    }

    public void bindIconByKey(ImageView target, String uniqueKey) {
        AppEntry found = findByKey(uniqueKey);
        if (found != null) {
            bindAppIcon(target, found);
        } else {
            target.setImageDrawable(ContextCompat.getDrawable(context, R.drawable.ic_apk));
        }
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
    }
}
