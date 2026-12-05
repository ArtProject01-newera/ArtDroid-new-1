package com.alfadesk.artdroid.service;

import android.app.Notification;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import com.alfadesk.artdroid.model.NotificationEntry;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ArtNotificationListenerService extends NotificationListenerService {

    public interface Listener {
        void onNotificationsChanged();
    }

    private static final List<NotificationEntry> notifications = new ArrayList<>();
    private static final Map<String, Integer> badgeCounts = new HashMap<>();
    private static final List<Listener> listeners = new ArrayList<>();

    public static synchronized void addListener(Listener l) {
        if (!listeners.contains(l)) listeners.add(l);
    }

    public static synchronized void removeListener(Listener l) {
        listeners.remove(l);
    }

    public static synchronized void postInternalNotification(String title, String body) {
        String id = "internal_" + System.currentTimeMillis();
        notifications.add(0, new NotificationEntry(id, "com.alfadesk.artdroid", "ArtDroid System", title, body, System.currentTimeMillis()));
        if (notifications.size() > 40) {
            notifications.remove(notifications.size() - 1);
        }
        notifyListeners();
    }

    public static synchronized List<NotificationEntry> getNotifications() {
        return new ArrayList<>(notifications);
    }

    public static synchronized int getBadgeCount(String packageName) {
        Integer c = badgeCounts.get(packageName);
        return c != null ? c : 0;
    }

    public static synchronized void clearAllNotifications() {
        notifications.clear();
        badgeCounts.clear();
        notifyListeners();
    }

    private static void notifyListeners() {
        for (Listener l : new ArrayList<>(listeners)) {
            l.onNotificationsChanged();
        }
    }

    @Override
    public void onListenerConnected() {
        super.onListenerConnected();
        refreshFromSystem();
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        super.onNotificationPosted(sbn);
        refreshFromSystem();
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn) {
        super.onNotificationRemoved(sbn);
        refreshFromSystem();
    }

    private void refreshFromSystem() {
        try {
            StatusBarNotification[] active = getActiveNotifications();
            if (active == null) return;
            synchronized (ArtNotificationListenerService.class) {
                notifications.clear();
                badgeCounts.clear();
                PackageManager pm = getPackageManager();
                for (StatusBarNotification sbn : active) {
                    Notification n = sbn.getNotification();
                    if (n == null) continue;
                    Bundle extras = n.extras;
                    String title = extras != null ? String.valueOf(extras.getCharSequence(Notification.EXTRA_TITLE, "")) : "";
                    String text = extras != null ? String.valueOf(extras.getCharSequence(Notification.EXTRA_TEXT, "")) : "";
                    String pkg = sbn.getPackageName();
                    String appName = pkg;
                    try {
                        ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
                        appName = pm.getApplicationLabel(ai).toString();
                    } catch (Exception ignored) {
                    }
                    notifications.add(new NotificationEntry(sbn.getKey(), pkg, appName, title, text, sbn.getPostTime()));
                    Integer cur = badgeCounts.get(pkg);
                    badgeCounts.put(pkg, (cur != null ? cur : 0) + 1);
                }
                notifyListeners();
            }
        } catch (Exception ignored) {
        }
    }
}
