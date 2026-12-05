package com.alfadesk.artdroid;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import com.alfadesk.artdroid.model.WindowInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class WindowManager {
    public interface WindowChangeListener {
        void onWindowsChanged();
    }

    private final Context context;
    private final FrameLayout container;
    private final View snapPreview;
    private final List<WindowInfo> windows = new ArrayList<>();
    private final List<WindowChangeListener> listeners = new ArrayList<>();
    private WindowInfo activeWindow;

    public WindowManager(Context context, FrameLayout container, View snapPreview) {
        this.context = context;
        this.container = container;
        this.snapPreview = snapPreview;
    }

    public void addListener(WindowChangeListener l) {
        if (!listeners.contains(l)) listeners.add(l);
    }

    private void notifyChanged() {
        for (WindowChangeListener l : listeners) {
            l.onWindowsChanged();
        }
    }

    public List<WindowInfo> getWindows() {
        return new ArrayList<>(windows);
    }

    public WindowInfo getActiveWindow() {
        return activeWindow;
    }

    public WindowInfo openWindow(String appKey, String title, int iconResId, View contentView) {
        // Focus existing window if already open for single-instance built-in apps
        for (WindowInfo existing : windows) {
            if (appKey != null && appKey.equals(existing.appKey)) {
                restoreAndFocus(existing);
                return existing;
            }
        }

        View winRoot = LayoutInflater.from(context).inflate(R.layout.view_floating_window, container, false);
        ImageView ivIcon = winRoot.findViewById(R.id.ivWindowIcon);
        TextView tvTitle = winRoot.findViewById(R.id.tvWindowTitle);
        FrameLayout contentHost = winRoot.findViewById(R.id.windowContentContainer);
        View titleBar = winRoot.findViewById(R.id.windowTitleBar);
        View resizeGrip = winRoot.findViewById(R.id.windowResizeGrip);

        ImageButton btnSnapLeft = winRoot.findViewById(R.id.btnWindowSnapLeft);
        ImageButton btnSnapRight = winRoot.findViewById(R.id.btnWindowSnapRight);
        ImageButton btnMin = winRoot.findViewById(R.id.btnWindowMinimize);
        ImageButton btnMax = winRoot.findViewById(R.id.btnWindowMaximize);
        ImageButton btnClose = winRoot.findViewById(R.id.btnWindowClose);

        ivIcon.setImageResource(iconResId);
        tvTitle.setText(title);
        contentHost.addView(contentView);

        int parentW = Math.max(container.getWidth(), dp(600));
        int parentH = Math.max(container.getHeight(), dp(420));
        int w = Math.min(dp(560), (int) (parentW * 0.72f));
        int h = Math.min(dp(420), (int) (parentH * 0.78f));
        int offset = (windows.size() % 5) * dp(24);
        int x = Math.max(dp(16), (parentW - w) / 2 + offset);
        int y = Math.max(dp(12), (parentH - h) / 2 + offset);

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(w, h);
        lp.leftMargin = x;
        lp.topMargin = y;
        winRoot.setLayoutParams(lp);

        WindowInfo info = new WindowInfo(UUID.randomUUID().toString(), appKey, title, iconResId, winRoot);
        info.savedX = x;
        info.savedY = y;
        info.savedWidth = w;
        info.savedHeight = h;

        winRoot.setOnTouchListener((v, ev) -> {
            if (ev.getAction() == MotionEvent.ACTION_DOWN) {
                focusWindow(info);
            }
            return false;
        });

        setupTitleBarDrag(titleBar, info);
        setupResizeGrip(resizeGrip, info);

        btnMin.setOnClickListener(v -> minimizeWindow(info));
        btnMax.setOnClickListener(v -> toggleMaximize(info));
        btnSnapLeft.setOnClickListener(v -> snapLeft(info));
        btnSnapRight.setOnClickListener(v -> snapRight(info));
        btnClose.setOnClickListener(v -> closeWindow(info));

        container.addView(winRoot);
        windows.add(info);
        focusWindow(info);
        notifyChanged();
        return info;
    }

    private void setupTitleBarDrag(View titleBar, WindowInfo info) {
        final float[] startRaw = new float[2];
        final int[] startMargin = new int[2];
        titleBar.setOnTouchListener((v, event) -> {
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) info.windowRootView.getLayoutParams();
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    focusWindow(info);
                    startRaw[0] = event.getRawX();
                    startRaw[1] = event.getRawY();
                    startMargin[0] = lp.leftMargin;
                    startMargin[1] = lp.topMargin;
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (info.isMaximized || info.snapState != 0) {
                        info.isMaximized = false;
                        info.snapState = 0;
                        lp.width = info.savedWidth;
                        lp.height = info.savedHeight;
                    }
                    int dx = (int) (event.getRawX() - startRaw[0]);
                    int dy = (int) (event.getRawY() - startRaw[1]);
                    int maxX = Math.max(0, container.getWidth() - dp(120));
                    int maxY = Math.max(0, container.getHeight() - dp(48));
                    lp.leftMargin = Math.max(-dp(80), Math.min(maxX, startMargin[0] + dx));
                    lp.topMargin = Math.max(0, Math.min(maxY, startMargin[1] + dy));
                    info.windowRootView.setLayoutParams(lp);
                    showSnapPreviewIfEdge(event.getRawX());
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    hideSnapPreview();
                    int containerW = container.getWidth();
                    if (containerW > 0) {
                        if (event.getRawX() < dp(24)) {
                            snapLeft(info);
                            return true;
                        } else if (event.getRawX() > containerW - dp(24)) {
                            snapRight(info);
                            return true;
                        }
                    }
                    info.savedX = lp.leftMargin;
                    info.savedY = lp.topMargin;
                    return true;
            }
            return false;
        });
    }

    private void setupResizeGrip(View grip, WindowInfo info) {
        final float[] startRaw = new float[2];
        final int[] startSize = new int[2];
        grip.setOnTouchListener((v, event) -> {
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) info.windowRootView.getLayoutParams();
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    focusWindow(info);
                    startRaw[0] = event.getRawX();
                    startRaw[1] = event.getRawY();
                    startSize[0] = lp.width > 0 ? lp.width : info.windowRootView.getWidth();
                    startSize[1] = lp.height > 0 ? lp.height : info.windowRootView.getHeight();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    info.isMaximized = false;
                    info.snapState = 0;
                    int nw = Math.max(dp(280), startSize[0] + (int) (event.getRawX() - startRaw[0]));
                    int nh = Math.max(dp(220), startSize[1] + (int) (event.getRawY() - startRaw[1]));
                    lp.width = Math.min(container.getWidth(), nw);
                    lp.height = Math.min(container.getHeight(), nh);
                    info.savedWidth = lp.width;
                    info.savedHeight = lp.height;
                    info.windowRootView.setLayoutParams(lp);
                    return true;
            }
            return false;
        });
    }

    private void showSnapPreviewIfEdge(float rawX) {
        if (snapPreview == null || container.getWidth() <= 0) return;
        int w = container.getWidth();
        if (rawX < dp(24)) {
            snapPreview.setVisibility(View.VISIBLE);
            snapPreview.setX(0);
            snapPreview.getLayoutParams().width = w / 2;
            snapPreview.requestLayout();
        } else if (rawX > w - dp(24)) {
            snapPreview.setVisibility(View.VISIBLE);
            snapPreview.setX(w / 2f);
            snapPreview.getLayoutParams().width = w / 2;
            snapPreview.requestLayout();
        } else {
            hideSnapPreview();
        }
    }

    private void hideSnapPreview() {
        if (snapPreview != null) snapPreview.setVisibility(View.GONE);
    }

    public void focusWindow(WindowInfo info) {
        if (info == null) return;
        info.isMinimized = false;
        info.windowRootView.setVisibility(View.VISIBLE);
        info.windowRootView.bringToFront();
        activeWindow = info;
        notifyChanged();
    }

    public void restoreAndFocus(WindowInfo info) {
        focusWindow(info);
    }

    public void minimizeWindow(WindowInfo info) {
        info.isMinimized = true;
        info.windowRootView.setVisibility(View.GONE);
        if (activeWindow == info) activeWindow = null;
        notifyChanged();
    }

    public void toggleMaximize(WindowInfo info) {
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) info.windowRootView.getLayoutParams();
        if (info.isMaximized) {
            info.isMaximized = false;
            info.snapState = 0;
            lp.leftMargin = info.savedX;
            lp.topMargin = info.savedY;
            lp.width = info.savedWidth;
            lp.height = info.savedHeight;
        } else {
            if (info.snapState == 0) {
                info.savedX = lp.leftMargin;
                info.savedY = lp.topMargin;
                info.savedWidth = lp.width;
                info.savedHeight = lp.height;
            }
            info.isMaximized = true;
            info.snapState = 0;
            lp.leftMargin = 0;
            lp.topMargin = 0;
            lp.width = container.getWidth();
            lp.height = container.getHeight();
        }
        info.windowRootView.setLayoutParams(lp);
        focusWindow(info);
    }

    public void snapLeft(WindowInfo info) {
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) info.windowRootView.getLayoutParams();
        info.isMaximized = false;
        info.snapState = 1;
        lp.leftMargin = 0;
        lp.topMargin = 0;
        lp.width = Math.max(dp(280), container.getWidth() / 2);
        lp.height = container.getHeight();
        info.windowRootView.setLayoutParams(lp);
        focusWindow(info);
    }

    public void snapRight(WindowInfo info) {
        int half = Math.max(dp(280), container.getWidth() / 2);
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) info.windowRootView.getLayoutParams();
        info.isMaximized = false;
        info.snapState = 2;
        lp.leftMargin = Math.max(0, container.getWidth() - half);
        lp.topMargin = 0;
        lp.width = half;
        lp.height = container.getHeight();
        info.windowRootView.setLayoutParams(lp);
        focusWindow(info);
    }

    public void closeWindow(WindowInfo info) {
        container.removeView(info.windowRootView);
        windows.remove(info);
        if (activeWindow == info) {
            activeWindow = windows.isEmpty() ? null : windows.get(windows.size() - 1);
        }
        notifyChanged();
    }

    public void toggleOrFocusByKey(String appKey) {
        for (WindowInfo w : windows) {
            if (appKey.equals(w.appKey)) {
                if (w.isMinimized || activeWindow != w) {
                    focusWindow(w);
                } else {
                    minimizeWindow(w);
                }
                return;
            }
        }
    }

    private int dp(int v) {
        return Math.round(v * context.getResources().getDisplayMetrics().density);
    }
}
