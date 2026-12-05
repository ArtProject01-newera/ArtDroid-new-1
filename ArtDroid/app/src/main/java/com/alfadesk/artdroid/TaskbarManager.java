package com.alfadesk.artdroid;

import android.app.AlertDialog;
import android.content.Context;
import android.content.res.Configuration;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import com.alfadesk.artdroid.model.AppEntry;
import com.alfadesk.artdroid.model.WindowInfo;
import com.alfadesk.artdroid.service.ArtNotificationListenerService;
import com.alfadesk.artdroid.utils.ClipboardHelper;
import com.alfadesk.artdroid.utils.ConfigManager;
import com.alfadesk.artdroid.utils.SystemTrayHelper;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class TaskbarManager {
    public interface TaskbarCallback {
        void onToggleStartMenu();
        void onOpenSearch();
        void onOpenAppDrawer();
        void onToggleWorkspaces();
        void onOpenWindowSwitcher();
        void onToggleQuickSettings();
        void onToggleNotifications();
        void onLaunchAppKey(String uniqueKey);
    }

    private final Context context;
    private final ConfigManager config;
    private final AppManager appManager;
    private final WindowManager windowManager;
    private final TaskbarCallback callback;

    private final View taskbarRoot;
    private final View leftSpacer;
    private final LinearLayout appsContainer;
    private final TextView tvSearchLabel;
    private final ImageView ivWifi;
    private final TextView tvBattery;
    private final TextView tvClock;
    private final TextView tvDate;
    private final TextView tvNotifBadge;
    private final TextView tvWorkspaceIndicator;

    private final Handler clockHandler = new Handler(Looper.getMainLooper());
    private final Runnable clockRunnable = new Runnable() {
        @Override
        public void run() {
            updateSystemTray();
            clockHandler.postDelayed(this, 15000);
        }
    };

    public TaskbarManager(Context context, View taskbarRoot, AppManager appManager,
                          WindowManager windowManager, TaskbarCallback callback) {
        this.context = context;
        this.config = new ConfigManager(context);
        this.appManager = appManager;
        this.windowManager = windowManager;
        this.callback = callback;
        this.taskbarRoot = taskbarRoot;

        this.leftSpacer = taskbarRoot.findViewById(R.id.taskbarLeftSpacer);
        this.appsContainer = taskbarRoot.findViewById(R.id.taskbarAppsContainer);
        this.tvSearchLabel = taskbarRoot.findViewById(R.id.tvTaskbarSearchLabel);
        this.ivWifi = taskbarRoot.findViewById(R.id.ivTrayWifi);
        this.tvBattery = taskbarRoot.findViewById(R.id.tvTrayBattery);
        this.tvClock = taskbarRoot.findViewById(R.id.tvTrayClock);
        this.tvDate = taskbarRoot.findViewById(R.id.tvTrayDate);
        this.tvNotifBadge = taskbarRoot.findViewById(R.id.tvNotificationBadge);
        this.tvWorkspaceIndicator = taskbarRoot.findViewById(R.id.tvWorkspaceIndicator);

        ImageButton btnStart = taskbarRoot.findViewById(R.id.btnStart);
        View btnSearch = taskbarRoot.findViewById(R.id.btnTaskbarSearch);
        ImageButton btnAppDrawer = taskbarRoot.findViewById(R.id.btnAppDrawer);
        ImageButton btnWorkspaces = taskbarRoot.findViewById(R.id.btnWorkspaces);
        ImageButton btnWindowSwitcher = taskbarRoot.findViewById(R.id.btnWindowSwitcher);
        ImageButton btnClipboard = taskbarRoot.findViewById(R.id.btnTrayClipboard);
        View btnQuickSettings = taskbarRoot.findViewById(R.id.btnQuickSettings);
        View btnNotifications = taskbarRoot.findViewById(R.id.btnNotificationCenter);
        ImageButton btnShowDesktop = taskbarRoot.findViewById(R.id.btnShowDesktop);

        btnStart.setOnClickListener(v -> callback.onToggleStartMenu());
        btnSearch.setOnClickListener(v -> callback.onOpenSearch());
        if (btnAppDrawer != null) {
            btnAppDrawer.setOnClickListener(v -> callback.onOpenAppDrawer());
        }
        btnWorkspaces.setOnClickListener(v -> callback.onToggleWorkspaces());
        if (tvWorkspaceIndicator != null) {
            tvWorkspaceIndicator.setOnClickListener(v -> callback.onToggleWorkspaces());
        }
        if (btnWindowSwitcher != null) {
            btnWindowSwitcher.setOnClickListener(v -> callback.onOpenWindowSwitcher());
        }
        btnQuickSettings.setOnClickListener(v -> callback.onToggleQuickSettings());
        btnNotifications.setOnClickListener(v -> callback.onToggleNotifications());
        btnClipboard.setOnClickListener(v -> showClipboardHistoryDialog());
        if (btnShowDesktop != null) {
            btnShowDesktop.setOnClickListener(v -> windowManager.toggleShowDesktop());
        }

        applyAlignment();
        updateResponsiveDensity();
        updateWorkspaceIndicator();
        refreshTaskbarApps();
        updateSystemTray();
    }

    public void updateResponsiveDensity() {
        Configuration cfg = context.getResources().getConfiguration();
        int screenWdp = cfg.screenWidthDp > 0 ? cfg.screenWidthDp : 360;
        boolean compact = screenWdp < 440;
        if (tvSearchLabel != null) {
            tvSearchLabel.setVisibility(compact ? View.GONE : View.VISIBLE);
        }
        if (tvDate != null) {
            tvDate.setVisibility(compact ? View.GONE : View.VISIBLE);
        }
    }

    public void updateWorkspaceIndicator() {
        if (tvWorkspaceIndicator != null) {
            tvWorkspaceIndicator.setText("D" + (config.getActiveWorkspace() + 1));
        }
    }

    public void startUpdates() {
        clockHandler.removeCallbacks(clockRunnable);
        clockHandler.post(clockRunnable);
    }

    public void stopUpdates() {
        clockHandler.removeCallbacks(clockRunnable);
    }

    public void applyAlignment() {
        if (leftSpacer == null) return;
        leftSpacer.setVisibility(config.isTaskbarCentered() ? View.VISIBLE : View.GONE);
    }

    public void updateSystemTray() {
        Date now = new Date();
        tvClock.setText(new SimpleDateFormat("HH:mm", Locale.getDefault()).format(now));
        tvDate.setText(new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(now));

        boolean wifiOn = SystemTrayHelper.isWifiConnected(context);
        ivWifi.setImageResource(wifiOn ? R.drawable.ic_wifi : R.drawable.ic_wifi_off);

        int battery = SystemTrayHelper.getBatteryLevel(context);
        boolean charging = SystemTrayHelper.isBatteryCharging(context);
        tvBattery.setText(charging ? (battery + "%+") : (battery + "%"));

        int notifCount = ArtNotificationListenerService.getNotifications().size();
        if (notifCount > 0) {
            tvNotifBadge.setVisibility(View.VISIBLE);
            tvNotifBadge.setText(notifCount > 9 ? "9+" : String.valueOf(notifCount));
        } else {
            tvNotifBadge.setVisibility(View.GONE);
        }
    }

    public void refreshTaskbarApps() {
        appsContainer.removeAllViews();
        List<String> pinned = config.getPinnedApps();
        List<WindowInfo> running = windowManager.getWindows();
        Set<String> added = new HashSet<>();

        for (String key : pinned) {
            if (key == null || added.contains(key)) continue;
            added.add(key);
            WindowInfo match = findRunningByKey(running, key);
            addTaskbarIcon(key, match);
        }
        for (WindowInfo win : running) {
            if (win.appKey != null && !added.contains(win.appKey)) {
                added.add(win.appKey);
                addTaskbarIcon(win.appKey, win);
            }
        }
    }

    private WindowInfo findRunningByKey(List<WindowInfo> running, String key) {
        for (WindowInfo w : running) {
            if (key.equals(w.appKey)) return w;
        }
        return null;
    }

    private void addTaskbarIcon(String appKey, WindowInfo runningWindow) {
        View itemView = LayoutInflater.from(context).inflate(R.layout.item_taskbar_app, appsContainer, false);
        ImageView iv = itemView.findViewById(R.id.ivTaskbarAppIcon);
        View dot = itemView.findViewById(R.id.viewTaskbarRunningDot);

        appManager.bindIconByKey(iv, appKey);
        WindowInfo active = windowManager.getActiveWindow();
        if (runningWindow != null) {
            boolean isActive = (runningWindow == active && !runningWindow.isMinimized);
            itemView.setBackgroundResource(isActive
                    ? R.drawable.bg_taskbar_app_active
                    : R.drawable.bg_desktop_item_selector);
            dot.setVisibility(View.VISIBLE);
            dot.setAlpha(runningWindow.isMinimized ? 0.45f : 1.0f);
            ViewGroup.LayoutParams dotLp = dot.getLayoutParams();
            dotLp.width = Math.round((isActive ? 18 : 10) * context.getResources().getDisplayMetrics().density);
            dot.setLayoutParams(dotLp);
        } else {
            itemView.setBackgroundResource(R.drawable.bg_desktop_item_selector);
            dot.setVisibility(View.INVISIBLE);
        }

        itemView.setOnClickListener(v -> {
            if (runningWindow != null) {
                windowManager.toggleOrFocusByKey(appKey);
            } else {
                callback.onLaunchAppKey(appKey);
            }
        });

        itemView.setOnLongClickListener(v -> {
            showTaskbarAppMenu(v, appKey, runningWindow);
            return true;
        });

        itemView.setOnGenericMotionListener((v, event) -> {
            if (event.getAction() == MotionEvent.ACTION_BUTTON_PRESS
                    && event.getButtonState() == MotionEvent.BUTTON_SECONDARY) {
                showTaskbarAppMenu(v, appKey, runningWindow);
                return true;
            }
            return false;
        });

        appsContainer.addView(itemView);
    }

    private void showTaskbarAppMenu(View anchor, String appKey, WindowInfo runningWindow) {
        PopupMenu menu = new PopupMenu(context, anchor);
        AppEntry app = appManager.findByKey(appKey);
        String label = runningWindow != null ? runningWindow.title : (app != null ? app.label : "App");
        if (runningWindow == null) {
            menu.getMenu().add(0, 1, 0, "Open " + label);
        } else {
            menu.getMenu().add(0, 1, 0, runningWindow.isMinimized ? "Restore " + label : "Minimize " + label);
            menu.getMenu().add(0, 4, 1, "Snap Left");
            menu.getMenu().add(0, 5, 2, "Snap Right");
        }
        if (appKey != null && !appKey.startsWith("webapp:")) {
            boolean isPinned = config.getPinnedApps().contains(appKey);
            menu.getMenu().add(0, 2, 3, isPinned ? "Unpin from Taskbar" : "Pin to Taskbar");
        }
        if (runningWindow != null) {
            menu.getMenu().add(0, 3, 4, "Close Window");
        }
        menu.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == 1) {
                if (runningWindow != null) {
                    windowManager.toggleOrFocusByKey(appKey);
                } else {
                    callback.onLaunchAppKey(appKey);
                }
            } else if (item.getItemId() == 2) {
                config.togglePinnedApp(appKey);
                refreshTaskbarApps();
            } else if (item.getItemId() == 3 && runningWindow != null) {
                windowManager.closeWindow(runningWindow);
            } else if (item.getItemId() == 4 && runningWindow != null) {
                windowManager.snapLeft(runningWindow);
            } else if (item.getItemId() == 5 && runningWindow != null) {
                windowManager.snapRight(runningWindow);
            }
            return true;
        });
        menu.show();
    }

    public void showClipboardHistoryDialog() {
        List<String> history = ClipboardHelper.getInstance().getTextHistory();
        if (history.isEmpty()) {
            String cur = ClipboardHelper.getInstance().getCurrentClipboardText(context);
            if (!cur.isEmpty()) history = ClipboardHelper.getInstance().getTextHistory();
        }
        if (history.isEmpty()) {
            Toast.makeText(context, "Clipboard history is empty", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] items = history.toArray(new String[0]);
        new AlertDialog.Builder(context)
                .setTitle("Clipboard History")
                .setItems(items, (d, which) -> {
                    ClipboardHelper.getInstance().copyText(context, items[which]);
                    Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Close", null)
                .show();
    }
}
