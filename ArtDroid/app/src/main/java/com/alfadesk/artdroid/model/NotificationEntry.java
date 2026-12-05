package com.alfadesk.artdroid.model;

public class NotificationEntry {
    public String id;
    public String packageName;
    public String appName;
    public String title;
    public String body;
    public long timestamp;

    public NotificationEntry(String id, String packageName, String appName, String title, String body, long timestamp) {
        this.id = id;
        this.packageName = packageName;
        this.appName = appName;
        this.title = title;
        this.body = body;
        this.timestamp = timestamp;
    }
}
