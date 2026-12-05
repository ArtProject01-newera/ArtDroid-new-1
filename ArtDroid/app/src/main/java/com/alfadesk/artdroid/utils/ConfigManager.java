package com.alfadesk.artdroid.utils;

import android.content.Context;
import android.content.SharedPreferences;

import com.alfadesk.artdroid.model.DesktopItem;
import com.alfadesk.artdroid.model.WebAppEntry;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class ConfigManager {
    private static final String PREF_NAME = "artdroid_config_v1";
    private static final String KEY_DESKTOP_ITEMS = "desktop_items";
    private static final String KEY_DESKTOP_BACKUP = "desktop_items_backup";
    private static final String KEY_PINNED_APPS = "pinned_apps";
    private static final String KEY_RECENT_FILES = "recent_files";
    private static final String KEY_APP_LAUNCH_COUNTS = "app_launch_counts";
    private static final String KEY_CUSTOM_ICONS = "custom_icons";
    private static final String KEY_BOOKMARKS = "browser_bookmarks";
    private static final String KEY_HISTORY = "browser_history";
    private static final String KEY_NOTES = "notes_json";
    private static final String KEY_CALENDAR_EVENTS = "calendar_events";
    private static final String KEY_THEME_MODE = "theme_mode"; // 0=system, 1=light, 2=dark
    private static final String KEY_WALLPAPER = "wallpaper_key";
    private static final String KEY_WALLPAPER_URI = "wallpaper_uri";
    private static final String KEY_ICON_SIZE = "icon_size"; // 0=small, 1=medium, 2=large
    private static final String KEY_TASKBAR_CENTER = "taskbar_center";
    private static final String KEY_REDUCE_ANIM = "reduce_animations";
    private static final String KEY_LOW_RAM = "low_ram_mode";
    private static final String KEY_USER_NAME = "user_profile_name";
    private static final String KEY_WORKSPACE_COUNT = "workspace_count";
    private static final String KEY_ACTIVE_WORKSPACE = "active_workspace";
    private static final String KEY_WORKSPACE_NAMES = "workspace_names";
    private static final String KEY_INITIALIZED = "desktop_initialized";
    private static final String KEY_LANGUAGE_CODE = "language_code";
    private static final String KEY_DISPLAY_PROFILE = "display_profile";
    private static final String KEY_DISPLAY_SCALE = "display_scale_percent";
    private static final String KEY_ACCENT_COLOR = "accent_color_key";
    private static final String KEY_CUSTOM_LABELS = "custom_app_labels";
    private static final String KEY_WEB_APPS = "web_apps_json";

    private final SharedPreferences prefs;

    public ConfigManager(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public boolean isInitialized() {
        return prefs.getBoolean(KEY_INITIALIZED, false);
    }

    public void setInitialized(boolean initialized) {
        prefs.edit().putBoolean(KEY_INITIALIZED, initialized).apply();
    }

    public List<DesktopItem> loadDesktopItems() {
        List<DesktopItem> list = new ArrayList<>();
        String raw = prefs.getString(KEY_DESKTOP_ITEMS, "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.optJSONObject(i);
                if (obj != null) {
                    list.add(DesktopItem.fromJson(obj));
                }
            }
        } catch (JSONException ignored) {
        }
        return list;
    }

    public void saveDesktopItems(List<DesktopItem> items) {
        JSONArray arr = new JSONArray();
        for (DesktopItem item : items) {
            try {
                arr.put(item.toJson());
            } catch (JSONException ignored) {
            }
        }
        prefs.edit().putString(KEY_DESKTOP_ITEMS, arr.toString()).apply();
    }

    public boolean backupDesktopLayout() {
        String current = prefs.getString(KEY_DESKTOP_ITEMS, "");
        if (current.isEmpty()) return false;
        prefs.edit().putString(KEY_DESKTOP_BACKUP, current).apply();
        return true;
    }

    public boolean restoreDesktopLayout() {
        String backup = prefs.getString(KEY_DESKTOP_BACKUP, "");
        if (backup.isEmpty()) return false;
        prefs.edit().putString(KEY_DESKTOP_ITEMS, backup).apply();
        return true;
    }

    public List<String> getPinnedApps() {
        List<String> out = new ArrayList<>();
        String raw = prefs.getString(KEY_PINNED_APPS, "");
        if (raw.isEmpty()) {
            out.add("builtin:file_manager");
            out.add("builtin:browser");
            out.add("builtin:notes");
            out.add("builtin:calculator");
            out.add("builtin:photos");
            out.add("builtin:music");
            out.add("builtin:settings");
            return out;
        }
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                out.add(arr.optString(i));
            }
        } catch (JSONException ignored) {
        }
        return out;
    }

    public void savePinnedApps(List<String> keys) {
        JSONArray arr = new JSONArray();
        for (String k : keys) arr.put(k);
        prefs.edit().putString(KEY_PINNED_APPS, arr.toString()).apply();
    }

    public void togglePinnedApp(String key) {
        List<String> list = getPinnedApps();
        if (list.contains(key)) {
            list.remove(key);
        } else {
            list.add(key);
        }
        savePinnedApps(list);
    }

    public void addRecentFile(String path) {
        if (path == null || path.isEmpty()) return;
        List<String> recents = getRecentFiles();
        recents.remove(path);
        recents.add(0, path);
        if (recents.size() > 12) {
            recents = recents.subList(0, 12);
        }
        JSONArray arr = new JSONArray();
        for (String r : recents) arr.put(r);
        prefs.edit().putString(KEY_RECENT_FILES, arr.toString()).apply();
    }

    public List<String> getRecentFiles() {
        List<String> out = new ArrayList<>();
        String raw = prefs.getString(KEY_RECENT_FILES, "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                out.add(arr.optString(i));
            }
        } catch (JSONException ignored) {
        }
        return out;
    }

    public void incrementLaunchCount(String appKey) {
        try {
            JSONObject obj = new JSONObject(prefs.getString(KEY_APP_LAUNCH_COUNTS, "{}"));
            obj.put(appKey, obj.optInt(appKey, 0) + 1);
            prefs.edit().putString(KEY_APP_LAUNCH_COUNTS, obj.toString()).apply();
        } catch (JSONException ignored) {
        }
    }

    public int getLaunchCount(String appKey) {
        try {
            JSONObject obj = new JSONObject(prefs.getString(KEY_APP_LAUNCH_COUNTS, "{}"));
            return obj.optInt(appKey, 0);
        } catch (JSONException e) {
            return 0;
        }
    }

    public void setCustomIconUri(String appKey, String uri) {
        try {
            JSONObject obj = new JSONObject(prefs.getString(KEY_CUSTOM_ICONS, "{}"));
            if (uri == null || uri.isEmpty()) obj.remove(appKey);
            else obj.put(appKey, uri);
            prefs.edit().putString(KEY_CUSTOM_ICONS, obj.toString()).apply();
        } catch (JSONException ignored) {
        }
    }

    public String getCustomIconUri(String appKey) {
        try {
            JSONObject obj = new JSONObject(prefs.getString(KEY_CUSTOM_ICONS, "{}"));
            return obj.optString(appKey, "");
        } catch (JSONException e) {
            return "";
        }
    }

    public JSONArray getBookmarks() {
        try {
            return new JSONArray(prefs.getString(KEY_BOOKMARKS, "[]"));
        } catch (JSONException e) {
            return new JSONArray();
        }
    }

    public void saveBookmarks(JSONArray arr) {
        prefs.edit().putString(KEY_BOOKMARKS, arr.toString()).apply();
    }

    public JSONArray getBrowserHistory() {
        try {
            return new JSONArray(prefs.getString(KEY_HISTORY, "[]"));
        } catch (JSONException e) {
            return new JSONArray();
        }
    }

    public void addBrowserHistory(String title, String url) {
        JSONArray arr = getBrowserHistory();
        JSONArray next = new JSONArray();
        try {
            JSONObject item = new JSONObject();
            item.put("title", title != null ? title : url);
            item.put("url", url);
            item.put("time", System.currentTimeMillis());
            next.put(item);
            for (int i = 0; i < Math.min(arr.length(), 49); i++) {
                next.put(arr.get(i));
            }
            prefs.edit().putString(KEY_HISTORY, next.toString()).apply();
        } catch (JSONException ignored) {
        }
    }

    public String getNotesJson() {
        return prefs.getString(KEY_NOTES, "[]");
    }

    public void saveNotesJson(String json) {
        prefs.edit().putString(KEY_NOTES, json).apply();
    }

    public JSONObject getCalendarEvents() {
        try {
            return new JSONObject(prefs.getString(KEY_CALENDAR_EVENTS, "{}"));
        } catch (JSONException e) {
            return new JSONObject();
        }
    }

    public void saveCalendarEvents(JSONObject obj) {
        prefs.edit().putString(KEY_CALENDAR_EVENTS, obj.toString()).apply();
    }

    public int getThemeMode() { return prefs.getInt(KEY_THEME_MODE, 0); }
    public void setThemeMode(int mode) { prefs.edit().putInt(KEY_THEME_MODE, mode).apply(); }

    public String getWallpaperKey() { return prefs.getString(KEY_WALLPAPER, "bloom"); }
    public void setWallpaperKey(String key) { prefs.edit().putString(KEY_WALLPAPER, key).apply(); }

    public String getWallpaperUri() { return prefs.getString(KEY_WALLPAPER_URI, ""); }
    public void setWallpaperUri(String uri) { prefs.edit().putString(KEY_WALLPAPER_URI, uri).apply(); }

    public int getIconSizeMode() { return prefs.getInt(KEY_ICON_SIZE, 1); }
    public void setIconSizeMode(int size) { prefs.edit().putInt(KEY_ICON_SIZE, size).apply(); }

    public boolean isTaskbarCentered() { return prefs.getBoolean(KEY_TASKBAR_CENTER, true); }
    public void setTaskbarCentered(boolean centered) { prefs.edit().putBoolean(KEY_TASKBAR_CENTER, centered).apply(); }

    public boolean isReduceAnimations() { return prefs.getBoolean(KEY_REDUCE_ANIM, false); }
    public void setReduceAnimations(boolean reduce) { prefs.edit().putBoolean(KEY_REDUCE_ANIM, reduce).apply(); }

    public boolean isLowRamMode(Context context) {
        if (prefs.contains(KEY_LOW_RAM)) {
            return prefs.getBoolean(KEY_LOW_RAM, false);
        }
        android.app.ActivityManager am = (android.app.ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
        return am != null && am.isLowRamDevice();
    }

    public void setLowRamMode(boolean enabled) {
        prefs.edit().putBoolean(KEY_LOW_RAM, enabled).apply();
    }

    public String getUserName() { return prefs.getString(KEY_USER_NAME, "ArtDroid User"); }
    public void setUserName(String name) { prefs.edit().putString(KEY_USER_NAME, name).apply(); }

    public int getWorkspaceCount() { return Math.max(1, prefs.getInt(KEY_WORKSPACE_COUNT, 2)); }
    public void setWorkspaceCount(int count) { prefs.edit().putInt(KEY_WORKSPACE_COUNT, Math.max(1, Math.min(6, count))).apply(); }

    public int getActiveWorkspace() { return prefs.getInt(KEY_ACTIVE_WORKSPACE, 0); }
    public void setActiveWorkspace(int idx) { prefs.edit().putInt(KEY_ACTIVE_WORKSPACE, idx).apply(); }

    public String getLanguageCode() { return prefs.getString(KEY_LANGUAGE_CODE, LocaleHelper.LANG_SYSTEM); }
    public void setLanguageCode(String code) { prefs.edit().putString(KEY_LANGUAGE_CODE, code).apply(); }

    public String getDisplayProfile() { return prefs.getString(KEY_DISPLAY_PROFILE, DisplayProfileHelper.PROFILE_AUTO); }
    public void setDisplayProfile(String profile) { prefs.edit().putString(KEY_DISPLAY_PROFILE, profile).apply(); }

    public int getDisplayScalePercent() { return prefs.getInt(KEY_DISPLAY_SCALE, 100); }
    public void setDisplayScalePercent(int pct) {
        int clamped = Math.max(75, Math.min(140, pct));
        prefs.edit().putInt(KEY_DISPLAY_SCALE, clamped).apply();
    }

    public String getAccentColorKey() { return prefs.getString(KEY_ACCENT_COLOR, "blue"); }
    public void setAccentColorKey(String key) { prefs.edit().putString(KEY_ACCENT_COLOR, key).apply(); }

    public void setCustomAppLabel(String appKey, String label) {
        try {
            JSONObject obj = new JSONObject(prefs.getString(KEY_CUSTOM_LABELS, "{}"));
            if (label == null || label.trim().isEmpty()) obj.remove(appKey);
            else obj.put(appKey, label.trim());
            prefs.edit().putString(KEY_CUSTOM_LABELS, obj.toString()).apply();
        } catch (JSONException ignored) {
        }
    }

    public String getCustomAppLabel(String appKey) {
        try {
            JSONObject obj = new JSONObject(prefs.getString(KEY_CUSTOM_LABELS, "{}"));
            return obj.optString(appKey, "");
        } catch (JSONException e) {
            return "";
        }
    }

    public String getWorkspaceName(int idx) {
        try {
            JSONObject obj = new JSONObject(prefs.getString(KEY_WORKSPACE_NAMES, "{}"));
            String name = obj.optString(String.valueOf(idx), "");
            if (!name.isEmpty()) return name;
        } catch (JSONException ignored) {
        }
        return "Desktop " + (idx + 1);
    }

    public void setWorkspaceName(int idx, String name) {
        try {
            JSONObject obj = new JSONObject(prefs.getString(KEY_WORKSPACE_NAMES, "{}"));
            if (name == null || name.trim().isEmpty()) obj.remove(String.valueOf(idx));
            else obj.put(String.valueOf(idx), name.trim());
            prefs.edit().putString(KEY_WORKSPACE_NAMES, obj.toString()).apply();
        } catch (JSONException ignored) {
        }
    }

    public List<WebAppEntry> getWebApps() {
        List<WebAppEntry> out = new ArrayList<>();
        String raw = prefs.getString(KEY_WEB_APPS, "");
        if (raw.isEmpty()) {
            out.add(new WebAppEntry("Google", "https://www.google.com", true, true));
            out.add(new WebAppEntry("GitHub", "https://github.com", true, true));
            out.add(new WebAppEntry("Wikipedia", "https://www.wikipedia.org", true, true));
            return out;
        }
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null) out.add(WebAppEntry.fromJson(o));
            }
        } catch (JSONException ignored) {
        }
        return out;
    }

    public void saveWebApps(List<WebAppEntry> apps) {
        JSONArray arr = new JSONArray();
        if (apps != null) {
            for (WebAppEntry entry : apps) {
                try {
                    arr.put(entry.toJson());
                } catch (JSONException ignored) {
                }
            }
        }
        prefs.edit().putString(KEY_WEB_APPS, arr.toString()).apply();
    }

    public JSONObject exportAllToJson() throws JSONException {
        JSONObject root = new JSONObject();
        root.put("version", 1);
        root.put(KEY_DESKTOP_ITEMS, new JSONArray(prefs.getString(KEY_DESKTOP_ITEMS, "[]")));
        root.put(KEY_PINNED_APPS, new JSONArray(prefs.getString(KEY_PINNED_APPS, "[]")));
        root.put(KEY_CUSTOM_ICONS, new JSONObject(prefs.getString(KEY_CUSTOM_ICONS, "{}")));
        root.put(KEY_CUSTOM_LABELS, new JSONObject(prefs.getString(KEY_CUSTOM_LABELS, "{}")));
        root.put(KEY_BOOKMARKS, getBookmarks());
        root.put(KEY_NOTES, new JSONArray(getNotesJson()));
        root.put(KEY_CALENDAR_EVENTS, getCalendarEvents());
        root.put(KEY_WEB_APPS, prefs.getString(KEY_WEB_APPS, ""));
        root.put(KEY_THEME_MODE, getThemeMode());
        root.put(KEY_WALLPAPER, getWallpaperKey());
        root.put(KEY_WALLPAPER_URI, getWallpaperUri());
        root.put(KEY_ICON_SIZE, getIconSizeMode());
        root.put(KEY_TASKBAR_CENTER, isTaskbarCentered());
        root.put(KEY_REDUCE_ANIM, isReduceAnimations());
        root.put(KEY_USER_NAME, getUserName());
        root.put(KEY_WORKSPACE_COUNT, getWorkspaceCount());
        root.put(KEY_WORKSPACE_NAMES, new JSONObject(prefs.getString(KEY_WORKSPACE_NAMES, "{}")));
        root.put(KEY_LANGUAGE_CODE, getLanguageCode());
        root.put(KEY_DISPLAY_PROFILE, getDisplayProfile());
        root.put(KEY_DISPLAY_SCALE, getDisplayScalePercent());
        root.put(KEY_ACCENT_COLOR, getAccentColorKey());
        return root;
    }

    public boolean importAllFromJson(JSONObject root) {
        if (root == null) return false;
        SharedPreferences.Editor ed = prefs.edit();
        JSONArray desktopArr = root.optJSONArray(KEY_DESKTOP_ITEMS);
        if (desktopArr != null) ed.putString(KEY_DESKTOP_ITEMS, desktopArr.toString());
        JSONArray pinnedArr = root.optJSONArray(KEY_PINNED_APPS);
        if (pinnedArr != null && pinnedArr.length() > 0) ed.putString(KEY_PINNED_APPS, pinnedArr.toString());
        JSONObject iconsObj = root.optJSONObject(KEY_CUSTOM_ICONS);
        if (iconsObj != null) ed.putString(KEY_CUSTOM_ICONS, iconsObj.toString());
        JSONObject labelsObj = root.optJSONObject(KEY_CUSTOM_LABELS);
        if (labelsObj != null) ed.putString(KEY_CUSTOM_LABELS, labelsObj.toString());
        JSONArray bmArr = root.optJSONArray(KEY_BOOKMARKS);
        if (bmArr != null) ed.putString(KEY_BOOKMARKS, bmArr.toString());
        JSONArray notesArr = root.optJSONArray(KEY_NOTES);
        if (notesArr != null) ed.putString(KEY_NOTES, notesArr.toString());
        JSONObject calObj = root.optJSONObject(KEY_CALENDAR_EVENTS);
        if (calObj != null) ed.putString(KEY_CALENDAR_EVENTS, calObj.toString());
        if (root.has(KEY_WEB_APPS)) ed.putString(KEY_WEB_APPS, root.optString(KEY_WEB_APPS, ""));
        if (root.has(KEY_THEME_MODE)) ed.putInt(KEY_THEME_MODE, root.optInt(KEY_THEME_MODE, 0));
        if (root.has(KEY_WALLPAPER)) ed.putString(KEY_WALLPAPER, root.optString(KEY_WALLPAPER, "bloom"));
        if (root.has(KEY_WALLPAPER_URI)) ed.putString(KEY_WALLPAPER_URI, root.optString(KEY_WALLPAPER_URI, ""));
        if (root.has(KEY_ICON_SIZE)) ed.putInt(KEY_ICON_SIZE, root.optInt(KEY_ICON_SIZE, 1));
        if (root.has(KEY_TASKBAR_CENTER)) ed.putBoolean(KEY_TASKBAR_CENTER, root.optBoolean(KEY_TASKBAR_CENTER, true));
        if (root.has(KEY_REDUCE_ANIM)) ed.putBoolean(KEY_REDUCE_ANIM, root.optBoolean(KEY_REDUCE_ANIM, false));
        if (root.has(KEY_USER_NAME)) ed.putString(KEY_USER_NAME, root.optString(KEY_USER_NAME, "ArtDroid User"));
        if (root.has(KEY_WORKSPACE_COUNT)) ed.putInt(KEY_WORKSPACE_COUNT, root.optInt(KEY_WORKSPACE_COUNT, 2));
        JSONObject wsNamesObj = root.optJSONObject(KEY_WORKSPACE_NAMES);
        if (wsNamesObj != null) ed.putString(KEY_WORKSPACE_NAMES, wsNamesObj.toString());
        if (root.has(KEY_LANGUAGE_CODE)) ed.putString(KEY_LANGUAGE_CODE, root.optString(KEY_LANGUAGE_CODE, LocaleHelper.LANG_SYSTEM));
        if (root.has(KEY_DISPLAY_PROFILE)) ed.putString(KEY_DISPLAY_PROFILE, root.optString(KEY_DISPLAY_PROFILE, DisplayProfileHelper.PROFILE_AUTO));
        if (root.has(KEY_DISPLAY_SCALE)) ed.putInt(KEY_DISPLAY_SCALE, root.optInt(KEY_DISPLAY_SCALE, 100));
        if (root.has(KEY_ACCENT_COLOR)) ed.putString(KEY_ACCENT_COLOR, root.optString(KEY_ACCENT_COLOR, "blue"));
        ed.apply();
        return true;
    }
}
