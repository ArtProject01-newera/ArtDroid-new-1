package com.alfadesk.artdroid.model;

import android.view.View;

public class WindowInfo {
    public String id;
    public String appKey;
    public String title;
    public int iconResId;
    public View windowRootView;

    public boolean isMinimized = false;
    public boolean isMaximized = false;
    public int snapState = 0; // 0 = floating, 1 = left, 2 = right

    public int savedX;
    public int savedY;
    public int savedWidth;
    public int savedHeight;

    public WindowInfo(String id, String appKey, String title, int iconResId, View windowRootView) {
        this.id = id;
        this.appKey = appKey;
        this.title = title;
        this.iconResId = iconResId;
        this.windowRootView = windowRootView;
    }
}
