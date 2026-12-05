package com.alfadesk.artdroid;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.alfadesk.artdroid.apps.BuiltInAppFactory;
import com.alfadesk.artdroid.apps.FloatingWebAppView;
import com.alfadesk.artdroid.model.AppEntry;
import com.alfadesk.artdroid.model.DesktopItem;
import com.alfadesk.artdroid.model.NotificationEntry;
import com.alfadesk.artdroid.model.WebAppEntry;
import com.alfadesk.artdroid.model.WindowInfo;
import com.alfadesk.artdroid.service.ArtNotificationListenerService;
import com.alfadesk.artdroid.utils.ClipboardHelper;
import com.alfadesk.artdroid.utils.ConfigManager;
import com.alfadesk.artdroid.utils.DisplayProfileHelper;
import com.alfadesk.artdroid.utils.IconCache;
import com.alfadesk.artdroid.utils.LocaleHelper;
import com.alfadesk.artdroid.utils.SystemTrayHelper;
import com.alfadesk.artdroid.utils.ThemeHelper;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class DesktopActivity extends AppCompatActivity implements
        ArtNotificationListenerService.Listener {

    public interface SafFolderCallback {
        void onSafTreeSelected(Uri uri);
    }

    private ConfigManager config;
    private AppManager appManager;
    private WindowManager windowManager;
    private TaskbarManager taskbarManager;
    private StartMenuManager startMenuManager;

    private ImageView ivWallpaper;
    private FrameLayout desktopGridLayer;
    private FrameLayout windowContainerLayer;
    private View startMenuPanel;
    private View quickSettingsPanel;
    private View notificationPanel;
    private LinearLayout workspaceBar;
    private LinearLayout altTabOverlay;
    private LinearLayout altTabList;

    private RecyclerView rvNotifications;
    private TextView tvNotificationsEmpty;
    private NotificationAdapter notificationAdapter;

    private final List<DesktopItem> desktopItems = new ArrayList<>();
    private DesktopItem selectedDesktopItem;
    private AppEntry pendingCustomIconApp;
    private DesktopItem pendingCustomIconDesktopItem;
    private SafFolderCallback activeSafCallback;
    private int altTabIndex = 0;

    private final Handler widgetHandler = new Handler(Looper.getMainLooper());
    private final Runnable widgetTicker = new Runnable() {
        @Override
        public void run() {
            refreshSystemWidgets();
            widgetHandler.postDelayed(this, 10000);
        }
    };

    private final BroadcastReceiver systemReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (taskbarManager != null) taskbarManager.updateSystemTray();
        }
    };

    private final BroadcastReceiver packageReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null || appManager == null) return;
            Uri data = intent.getData();
            String pkg = data != null ? data.getSchemeSpecificPart() : null;
            if (pkg != null && !pkg.isEmpty()) {
                appManager.invalidatePackage(pkg);
            }
            appManager.loadInstalledAppsAsync(apps -> {
                if (startMenuManager != null) startMenuManager.refresh();
                if (taskbarManager != null) taskbarManager.refreshTaskbarApps();
                renderDesktopItems();
            });
        }
    };

    private final ActivityResultLauncher<Intent> safTreeLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                    Uri uri = result.getData().getData();
                    if (uri != null) {
                        final int takeFlags = result.getData().getFlags()
                                & (Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                        try {
                            getContentResolver().takePersistableUriPermission(uri, takeFlags);
                        } catch (Exception ignored) {
                        }
                        if (activeSafCallback != null) {
                            activeSafCallback.onSafTreeSelected(uri);
                        }
                    }
                }
            }
    );

    private final ActivityResultLauncher<String> iconPickerLauncher = registerForActivityResult(
            new ActivityResultContracts.GetContent(),
            uri -> {
                if (uri != null) {
                    try {
                        getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    } catch (Exception ignored) {
                    }
                    if (pendingCustomIconApp != null) {
                        config.setCustomIconUri(pendingCustomIconApp.getUniqueKey(), uri.toString());
                        pendingCustomIconApp = null;
                        startMenuManager.refresh();
                        taskbarManager.refreshTaskbarApps();
                    } else if (pendingCustomIconDesktopItem != null) {
                        pendingCustomIconDesktopItem.customIconUri = uri.toString();
                        config.saveDesktopItems(desktopItems);
                        pendingCustomIconDesktopItem = null;
                        renderDesktopItems();
                    }
                    Toast.makeText(this, "Shortcut icon updated", Toast.LENGTH_SHORT).show();
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        config = new ConfigManager(this);
        LocaleHelper.applyLanguage(config);
        ThemeHelper.applyNightMode(config);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_desktop);

        ivWallpaper = findViewById(R.id.ivWallpaper);
        desktopGridLayer = findViewById(R.id.desktopGridLayer);
        windowContainerLayer = findViewById(R.id.windowContainerLayer);
        View snapPreview = findViewById(R.id.snapPreviewOverlay);
        startMenuPanel = findViewById(R.id.startMenuPanel);
        quickSettingsPanel = findViewById(R.id.quickSettingsPanel);
        notificationPanel = findViewById(R.id.notificationPanel);
        workspaceBar = findViewById(R.id.workspaceBar);
        altTabOverlay = findViewById(R.id.altTabOverlay);
        altTabList = findViewById(R.id.altTabList);
        View taskbarContainer = findViewById(R.id.taskbarContainer);

        appManager = new AppManager(this);
        windowManager = new WindowManager(this, windowContainerLayer, snapPreview);
        windowManager.addListener(() -> {
            if (taskbarManager != null) taskbarManager.refreshTaskbarApps();
        });

        taskbarManager = new TaskbarManager(this, taskbarContainer, appManager, windowManager,
                new TaskbarManager.TaskbarCallback() {
                    @Override public void onToggleStartMenu() { toggleOverlay(startMenuPanel); }
                    @Override public void onOpenSearch() {
                        closeAllOverlaysExcept(startMenuPanel);
                        startMenuPanel.setVisibility(View.VISIBLE);
                        startMenuManager.focusSearch();
                    }
                    @Override public void onToggleWorkspaces() {
                        renderWorkspaceBar();
                        toggleOverlay(workspaceBar);
                    }
                    @Override public void onOpenWindowSwitcher() {
                        closeAllOverlaysExcept(null);
                        showInteractiveWindowSwitcher();
                    }
                    @Override public void onToggleQuickSettings() {
                        refreshQuickSettingsPanel();
                        toggleOverlay(quickSettingsPanel);
                    }
                    @Override public void onToggleNotifications() {
                        refreshNotificationsPanel();
                        toggleOverlay(notificationPanel);
                    }
                    @Override public void onLaunchAppKey(String uniqueKey) {
                        launchByUniqueKey(uniqueKey);
                    }
                });

        startMenuManager = new StartMenuManager(this, startMenuPanel, appManager,
                new StartMenuManager.StartMenuCallback() {
                    @Override public void onLaunchApp(AppEntry app) { launchAppEntry(app); }
                    @Override public void onAddToDesktop(AppEntry app) { addAppShortcutToDesktop(app); }
                    @Override public void onPinToggle(AppEntry app) {
                        config.togglePinnedApp(app.getUniqueKey());
                        taskbarManager.refreshTaskbarApps();
                    }
                    @Override public void onChangeIconRequest(AppEntry app) {
                        pendingCustomIconApp = app;
                        pendingCustomIconDesktopItem = null;
                        iconPickerLauncher.launch("image/*");
                    }
                    @Override public void onOpenSettings() {
                        startActivity(new Intent(DesktopActivity.this, SettingsActivity.class));
                    }
                    @Override public void onOpenRecentFile(String filePath) {
                        openFilePathInBuiltInOrExternal(filePath);
                    }
                    @Override public void onSearchWeb(String query) {
                        openWebAppFloating("Search: " + query, "https://www.google.com/search?q=" + Uri.encode(query), true);
                    }
                    @Override public void onCloseStartMenu() { startMenuPanel.setVisibility(View.GONE); }
                    @Override public void onRestartLauncher() { recreate(); }
                    @Override public void onAppCustomizationChanged() {
                        taskbarManager.refreshTaskbarApps();
                        renderDesktopItems();
                    }
                });

        setupDesktopInteractions();
        setupQuickSettingsControls();
        setupNotificationsPanel();

        desktopItems.clear();
        desktopItems.addAll(config.loadDesktopItems());
        renderDesktopItems();

        appManager.loadInstalledAppsAsync(apps -> {
            startMenuManager.refresh();
            taskbarManager.refreshTaskbarApps();
            renderDesktopItems();
        });

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (anyOverlayVisible()) {
                    closeAllOverlaysExcept(null);
                    return;
                }
                WindowInfo active = windowManager.getActiveWindow();
                if (active != null && !active.isMinimized) {
                    windowManager.minimizeWindow(active);
                }
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        ThemeHelper.applyWallpaper(this, ivWallpaper, config);
        taskbarManager.applyAlignment();
        taskbarManager.updateWorkspaceIndicator();
        taskbarManager.refreshTaskbarApps();
        taskbarManager.startUpdates();
        startMenuManager.refresh();
        desktopItems.clear();
        desktopItems.addAll(config.loadDesktopItems());
        renderDesktopItems();
        widgetHandler.post(widgetTicker);
        ArtNotificationListenerService.addListener(this);

        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_BATTERY_CHANGED);
        filter.addAction("android.net.conn.CONNECTIVITY_CHANGE");
        registerReceiver(systemReceiver, filter);

        IntentFilter pkgFilter = new IntentFilter();
        pkgFilter.addAction(Intent.ACTION_PACKAGE_ADDED);
        pkgFilter.addAction(Intent.ACTION_PACKAGE_REMOVED);
        pkgFilter.addAction(Intent.ACTION_PACKAGE_CHANGED);
        pkgFilter.addAction(Intent.ACTION_PACKAGE_REPLACED);
        pkgFilter.addDataScheme("package");
        registerReceiver(packageReceiver, pkgFilter);
    }

    @Override
    protected void onPause() {
        super.onPause();
        taskbarManager.stopUpdates();
        widgetHandler.removeCallbacks(widgetTicker);
        ArtNotificationListenerService.removeListener(this);
        try {
            unregisterReceiver(systemReceiver);
        } catch (Exception ignored) {
        }
        try {
            unregisterReceiver(packageReceiver);
        } catch (Exception ignored) {
        }
        config.saveDesktopItems(desktopItems);
    }

    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        if (level >= TRIM_MEMORY_MODERATE && appManager != null) {
            appManager.trimMemory();
        }
    }

    @Override
    public void onNotificationsChanged() {
        runOnUiThread(() -> {
            if (taskbarManager != null) taskbarManager.updateSystemTray();
            refreshNotificationsPanel();
        });
    }

    public void requestSafTree(SafFolderCallback callback) {
        this.activeSafCallback = callback;
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        safTreeLauncher.launch(intent);
    }

    public void openWebAppFloating(String title, String url, boolean desktopMode) {
        String safeTitle = (title == null || title.trim().isEmpty()) ? "Web App" : title.trim();
        String safeUrl = (url == null || url.trim().isEmpty()) ? "https://www.google.com" : url.trim();
        View webContent = FloatingWebAppView.create(this, safeUrl, desktopMode);
        windowManager.openWindow("webapp:" + safeUrl, safeTitle, R.drawable.ic_webapp, webContent);
        config.incrementLaunchCount("webapp:" + safeUrl);
    }

    public void launchBuiltInApp(String key, String initialFilePath) {
        if ("settings".equals(key)) {
            startActivity(new Intent(this, SettingsActivity.class));
            return;
        }
        View content = BuiltInAppFactory.createView(this, key, initialFilePath,
                new BuiltInAppFactory.AppHostBridge() {
                    @Override
                    public void openFileInViewer(String viewerKey, String path) {
                        launchBuiltInApp(viewerKey, path);
                    }
                    @Override
                    public void requestSafFolder(SafFolderCallback cb) {
                        requestSafTree(cb);
                    }
                    @Override
                    public void applyWallpaperChanged() {
                        ThemeHelper.applyWallpaper(DesktopActivity.this, ivWallpaper, config);
                    }
                    @Override
                    public void openWebAppFloating(String title, String url, boolean desktopMode) {
                        DesktopActivity.this.openWebAppFloating(title, url, desktopMode);
                    }
                    @Override
                    public void addWebAppToDesktop(WebAppEntry entry) {
                        if (entry == null) return;
                        int ws = config.getActiveWorkspace();
                        int[] cell = findNextFreeCell(ws);
                        DesktopItem item = DesktopItem.createWeb(entry.name, entry.url, cell[0], cell[1], ws);
                        item.openFloating = entry.openFloating;
                        desktopItems.add(item);
                        config.saveDesktopItems(desktopItems);
                        renderDesktopItems();
                    }
                });
        String title = BuiltInAppFactory.getTitleForKey(key);
        int iconRes = appManager.getBuiltinIconRes(key);
        windowManager.openWindow("builtin:" + key, title, iconRes, content);
        config.incrementLaunchCount("builtin:" + key);
    }

    public void openFilePathInBuiltInOrExternal(String path) {
        if (path == null) return;
        String lower = path.toLowerCase(Locale.US);
        config.addRecentFile(path);
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png") || lower.endsWith(".webp")) {
            launchBuiltInApp("photos", path);
        } else if (lower.endsWith(".mp3") || lower.endsWith(".wav") || lower.endsWith(".m4a") || lower.endsWith(".ogg")) {
            launchBuiltInApp("music", path);
        } else if (lower.endsWith(".mp4") || lower.endsWith(".mkv") || lower.endsWith(".webm")) {
            launchBuiltInApp("video", path);
        } else if (lower.endsWith(".pdf")) {
            launchBuiltInApp("pdf", path);
        } else if (lower.endsWith(".txt") || lower.endsWith(".md") || lower.endsWith(".json") || lower.endsWith(".xml") || lower.endsWith(".java") || lower.endsWith(".log")) {
            launchBuiltInApp("text_editor", path);
        } else {
            new FileManager(this).openExternalFile(new File(path));
        }
    }

    private void launchAppEntry(AppEntry app) {
        if (app == null) return;
        if (app.isBuiltin) {
            launchBuiltInApp(app.builtinKey, null);
        } else {
            boolean ok = appManager.launchExternalApp(app.packageName, app.activityName);
            if (!ok) {
                Toast.makeText(this, "Unable to launch " + app.label, Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void launchByUniqueKey(String uniqueKey) {
        if (uniqueKey != null && uniqueKey.startsWith("builtin:")) {
            launchBuiltInApp(uniqueKey.substring("builtin:".length()), null);
            return;
        }
        AppEntry app = appManager.findByKey(uniqueKey);
        if (app != null) {
            launchAppEntry(app);
        }
    }

    private void setupDesktopInteractions() {
        desktopGridLayer.setOnClickListener(v -> closeAllOverlaysExcept(null));
        desktopGridLayer.setOnLongClickListener(v -> {
            showDesktopContextMenu(v);
            return true;
        });
        desktopGridLayer.setOnGenericMotionListener((v, event) -> {
            if (event.getAction() == MotionEvent.ACTION_BUTTON_PRESS
                    && event.getButtonState() == MotionEvent.BUTTON_SECONDARY) {
                showDesktopContextMenu(v);
                return true;
            }
            if (event.getAction() == MotionEvent.ACTION_SCROLL && windowManager.getActiveWindow() == null) {
                float vScroll = event.getAxisValue(MotionEvent.AXIS_VSCROLL);
                int c = config.getWorkspaceCount();
                if (c > 1 && Math.abs(vScroll) > 0.1f) {
                    int next = vScroll < 0
                            ? (config.getActiveWorkspace() + 1) % c
                            : (config.getActiveWorkspace() - 1 + c) % c;
                    config.setActiveWorkspace(next);
                    taskbarManager.updateWorkspaceIndicator();
                    renderDesktopItems();
                    return true;
                }
            }
            return false;
        });
    }

    private void showDesktopContextMenu(View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        menu.getMenu().add(0, 1, 0, R.string.menu_new_folder);
        menu.getMenu().add(0, 2, 1, R.string.menu_new_text_doc);
        menu.getMenu().add(0, 3, 2, R.string.menu_new_webapp);
        menu.getMenu().add(0, 4, 3, R.string.menu_add_widget_system);
        menu.getMenu().add(0, 5, 4, R.string.menu_add_widget_note);
        menu.getMenu().add(0, 6, 5, R.string.menu_add_widget_tools);
        menu.getMenu().add(0, 7, 6, R.string.menu_paste_shortcut);
        menu.getMenu().add(0, 8, 7, R.string.menu_refresh_desktop);
        menu.getMenu().add(0, 9, 8, R.string.menu_personalize);
        menu.getMenu().add(0, 10, 9, R.string.menu_system_info);
        menu.getMenu().add(0, 11, 10, R.string.menu_display_settings);
        menu.setOnMenuItemClickListener(item -> {
            int ws = config.getActiveWorkspace();
            int[] free = findNextFreeCell(ws);
            switch (item.getItemId()) {
                case 1:
                    promptCreateFolder(ws);
                    break;
                case 2:
                    launchBuiltInApp("text_editor", null);
                    break;
                case 3:
                    promptCreateWebAppShortcut(ws);
                    break;
                case 4:
                    desktopItems.add(DesktopItem.createSystemWidget(free[0], free[1], ws));
                    config.saveDesktopItems(desktopItems);
                    renderDesktopItems();
                    break;
                case 5:
                    desktopItems.add(DesktopItem.createNoteWidget("Tap to write a quick note…", free[0], free[1], ws));
                    config.saveDesktopItems(desktopItems);
                    renderDesktopItems();
                    break;
                case 6:
                    desktopItems.add(DesktopItem.createToolsWidget(free[0], free[1], ws));
                    config.saveDesktopItems(desktopItems);
                    renderDesktopItems();
                    break;
                case 7:
                    pasteCopiedDesktopShortcut();
                    break;
                case 8:
                    renderDesktopItems();
                    appManager.loadInstalledAppsAsync(a -> startMenuManager.refresh());
                    break;
                case 9:
                    startActivity(new Intent(this, SettingsActivity.class));
                    break;
                case 10:
                    launchBuiltInApp("system_info", null);
                    break;
                case 11:
                    SystemTrayHelper.openAndroidSettings(this, Settings.ACTION_DISPLAY_SETTINGS);
                    break;
            }
            return true;
        });
        menu.show();
    }

    private void promptCreateWebAppShortcut(int workspace) {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(40, 20, 40, 8);
        EditText etName = new EditText(this);
        etName.setHint("Web App Name (e.g. Wikipedia)");
        EditText etUrl = new EditText(this);
        etUrl.setHint("URL (e.g. https://wikipedia.org)");
        form.addView(etName);
        form.addView(etUrl);

        new AlertDialog.Builder(this)
                .setTitle(R.string.menu_new_webapp)
                .setView(form)
                .setPositiveButton(R.string.save, (d, w) -> {
                    String name = etName.getText().toString().trim();
                    String url = etUrl.getText().toString().trim();
                    if (url.isEmpty()) return;
                    if (!url.startsWith("http://") && !url.startsWith("https://")) {
                        url = "https://" + url;
                    }
                    if (name.isEmpty()) name = url;
                    int[] cell = findNextFreeCell(workspace);
                    DesktopItem item = DesktopItem.createWeb(name, url, cell[0], cell[1], workspace);
                    item.openFloating = true;
                    desktopItems.add(item);
                    config.saveDesktopItems(desktopItems);

                    List<WebAppEntry> webApps = config.getWebApps();
                    webApps.add(new WebAppEntry(name, url, true, true));
                    config.saveWebApps(webApps);
                    renderDesktopItems();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void promptCreateFolder(int workspace) {
        EditText input = new EditText(this);
        input.setHint("Folder name");
        new AlertDialog.Builder(this)
                .setTitle("New Desktop Folder")
                .setView(input)
                .setPositiveButton("Create", (d, w) -> {
                    String name = input.getText().toString().trim();
                    if (name.isEmpty()) name = "New Folder";
                    int[] cell = findNextFreeCell(workspace);
                    desktopItems.add(DesktopItem.createFolder(name, cell[0], cell[1], workspace));
                    config.saveDesktopItems(desktopItems);
                    renderDesktopItems();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void pasteCopiedDesktopShortcut() {
        DesktopItem copied = ClipboardHelper.getInstance().getCopiedDesktopItem();
        if (copied == null) {
            Toast.makeText(this, "No desktop shortcut copied", Toast.LENGTH_SHORT).show();
            return;
        }
        int ws = config.getActiveWorkspace();
        int[] cell = findNextFreeCell(ws);
        DesktopItem clone = new DesktopItem();
        clone.type = copied.type;
        clone.title = copied.title + " - Copy";
        clone.packageName = copied.packageName;
        clone.activityName = copied.activityName;
        clone.builtinKey = copied.builtinKey;
        clone.url = copied.url;
        clone.customIconUri = copied.customIconUri;
        clone.gridCol = cell[0];
        clone.gridRow = cell[1];
        clone.workspaceIndex = ws;
        desktopItems.add(clone);
        config.saveDesktopItems(desktopItems);
        renderDesktopItems();
    }

    public void addAppShortcutToDesktop(AppEntry app) {
        int ws = config.getActiveWorkspace();
        int[] cell = findNextFreeCell(ws);
        DesktopItem item = app.isBuiltin
                ? DesktopItem.createBuiltin(app.label, app.builtinKey, cell[0], cell[1], ws)
                : DesktopItem.createApp(app.label, app.packageName, app.activityName, cell[0], cell[1], ws);
        desktopItems.add(item);
        config.saveDesktopItems(desktopItems);
        renderDesktopItems();
    }

    private int[] findNextFreeCell(int workspace) {
        for (int col = 0; col < 10; col++) {
            for (int row = 0; row < 5; row++) {
                boolean occupied = false;
                for (DesktopItem item : desktopItems) {
                    if (item.workspaceIndex == workspace && item.gridCol == col && item.gridRow == row) {
                        occupied = true;
                        break;
                    }
                }
                if (!occupied) return new int[]{col, row};
            }
        }
        return new int[]{0, 0};
    }

    private void renderDesktopItems() {
        desktopGridLayer.removeAllViews();
        int ws = config.getActiveWorkspace();
        int cellW = DisplayProfileHelper.getScaledCellWidthPx(this, config);
        int cellH = DisplayProfileHelper.getScaledCellHeightPx(this, config);
        int iconPx = DisplayProfileHelper.getScaledIconSizePx(this, config);
        float labelSp = DisplayProfileHelper.getScaledLabelSp(this, config);

        for (DesktopItem item : desktopItems) {
            if (item.workspaceIndex != ws) continue;
            if (DesktopItem.TYPE_WIDGET_SYSTEM.equals(item.type)) {
                View widgetView = LayoutInflater.from(this).inflate(R.layout.item_widget_system, desktopGridLayer, false);
                placeWidgetOnGrid(widgetView, item, cellW, cellH);
                desktopGridLayer.addView(widgetView);
                continue;
            }
            if (DesktopItem.TYPE_WIDGET_NOTE.equals(item.type)) {
                View noteView = LayoutInflater.from(this).inflate(R.layout.item_widget_note, desktopGridLayer, false);
                TextView tvNote = noteView.findViewById(R.id.tvStickyNoteContent);
                tvNote.setText(item.noteText != null && !item.noteText.isEmpty() ? item.noteText : "Tap to edit note…");
                placeWidgetOnGrid(noteView, item, cellW, cellH);
                noteView.setOnClickListener(v -> promptEditStickyNote(item, tvNote));
                desktopGridLayer.addView(noteView);
                continue;
            }
            if (DesktopItem.TYPE_WIDGET_TOOLS.equals(item.type)) {
                View toolsView = LayoutInflater.from(this).inflate(R.layout.item_widget_tools, desktopGridLayer, false);
                toolsView.findViewById(R.id.btnWidgetFiles).setOnClickListener(v -> launchBuiltInApp("file_manager", null));
                toolsView.findViewById(R.id.btnWidgetWebApps).setOnClickListener(v -> launchBuiltInApp("webapp_manager", null));
                toolsView.findViewById(R.id.btnWidgetSysInfo).setOnClickListener(v -> launchBuiltInApp("system_info", null));
                toolsView.findViewById(R.id.btnWidgetSettings).setOnClickListener(v -> launchBuiltInApp("settings", null));
                placeWidgetOnGrid(toolsView, item, cellW, cellH);
                desktopGridLayer.addView(toolsView);
                continue;
            }

            View iconView = LayoutInflater.from(this).inflate(R.layout.item_desktop_icon, desktopGridLayer, false);
            ImageView iv = iconView.findViewById(R.id.ivDesktopIcon);
            TextView tvLabel = iconView.findViewById(R.id.tvDesktopLabel);
            TextView tvBadge = iconView.findViewById(R.id.tvDesktopBadge);

            ViewGroup.LayoutParams ivLp = iv.getLayoutParams();
            ivLp.width = iconPx;
            ivLp.height = iconPx;
            iv.setLayoutParams(ivLp);

            if ((item.title == null || item.title.trim().isEmpty()) && DesktopItem.TYPE_APP.equals(item.type)) {
                AppEntry found = appManager.findByKey(item.packageName + "/" + item.activityName);
                tvLabel.setText(found != null ? found.label : item.packageName);
            } else {
                tvLabel.setText(item.title);
            }
            tvLabel.setTextSize(labelSp);
            bindDesktopItemIcon(iv, tvBadge, item);

            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(cellW, cellH);
            lp.leftMargin = item.gridCol * cellW;
            lp.topMargin = item.gridRow * cellH;
            iconView.setLayoutParams(lp);

            bindDraggableGridItem(iconView, item, cellW, cellH);
            iconView.setOnClickListener(v -> {
                closeAllOverlaysExcept(null);
                selectedDesktopItem = item;
                openDesktopItem(item);
            });
            iconView.setOnLongClickListener(v -> {
                selectedDesktopItem = item;
                showShortcutContextMenu(v, item);
                return true;
            });
            iconView.setOnGenericMotionListener((v, event) -> {
                if (event.getAction() == MotionEvent.ACTION_BUTTON_PRESS
                        && event.getButtonState() == MotionEvent.BUTTON_SECONDARY) {
                    selectedDesktopItem = item;
                    showShortcutContextMenu(v, item);
                    return true;
                }
                return false;
            });

            desktopGridLayer.addView(iconView);
        }
        refreshSystemWidgets();
    }

    private void placeWidgetOnGrid(View widgetView, DesktopItem item, int cellW, int cellH) {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = item.gridCol * cellW;
        lp.topMargin = item.gridRow * cellH;
        widgetView.setLayoutParams(lp);
        bindDraggableGridItem(widgetView, item, cellW, cellH);
        widgetView.setOnLongClickListener(v -> {
            showShortcutContextMenu(v, item);
            return true;
        });
        widgetView.setOnGenericMotionListener((v, event) -> {
            if (event.getAction() == MotionEvent.ACTION_BUTTON_PRESS
                    && event.getButtonState() == MotionEvent.BUTTON_SECONDARY) {
                showShortcutContextMenu(v, item);
                return true;
            }
            return false;
        });
    }

    private void promptEditStickyNote(DesktopItem item, TextView tvTarget) {
        EditText input = new EditText(this);
        input.setMinLines(4);
        input.setText(item.noteText != null ? item.noteText : "");
        new AlertDialog.Builder(this)
                .setTitle("Sticky Note Widget")
                .setView(input)
                .setPositiveButton(R.string.save, (d, w) -> {
                    item.noteText = input.getText().toString();
                    tvTarget.setText(item.noteText.isEmpty() ? "Tap to edit note…" : item.noteText);
                    config.saveDesktopItems(desktopItems);
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void bindDesktopItemIcon(ImageView iv, TextView tvBadge, DesktopItem item) {
        if (iv == null || item == null) return;
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setAdjustViewBounds(true);
        iv.setTag(R.id.art_icon_tag, null);

        if (tvBadge != null) {
            tvBadge.setVisibility(View.GONE);
        }
        if (item.customIconUri != null && !item.customIconUri.isEmpty()) {
            Bitmap bmp = IconCache.loadBitmapFromUri(this, item.customIconUri, 256);
            if (bmp != null) {
                iv.setImageBitmap(bmp);
                return;
            }
        }
        if (DesktopItem.TYPE_FOLDER.equals(item.type)) {
            iv.setImageResource(R.drawable.ic_folder);
        } else if (DesktopItem.TYPE_WEB.equals(item.type)) {
            iv.setImageResource(R.drawable.ic_webapp);
        } else if (DesktopItem.TYPE_BUILTIN.equals(item.type)) {
            iv.setImageResource(appManager.getBuiltinIconRes(item.builtinKey));
        } else {
            AppEntry app = appManager.findByKey(item.packageName + "/" + item.activityName);
            if (app == null) {
                app = new AppEntry(item.title, item.packageName, item.activityName);
            }
            appManager.bindAppIcon(iv, app);
            if (tvBadge != null) {
                int count = ArtNotificationListenerService.getBadgeCount(item.packageName);
                if (count > 0) {
                    tvBadge.setVisibility(View.VISIBLE);
                    tvBadge.setText(String.valueOf(count));
                }
            }
        }
    }

    private void bindDraggableGridItem(View view, DesktopItem item, int cellW, int cellH) {
        final float[] downPos = new float[2];
        final int[] startMargin = new int[2];
        final boolean[] dragging = new boolean[]{false};
        view.setOnTouchListener((v, event) -> {
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) v.getLayoutParams();
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downPos[0] = event.getRawX();
                    downPos[1] = event.getRawY();
                    startMargin[0] = lp.leftMargin;
                    startMargin[1] = lp.topMargin;
                    dragging[0] = false;
                    return false;
                case MotionEvent.ACTION_MOVE:
                    float dx = event.getRawX() - downPos[0];
                    float dy = event.getRawY() - downPos[1];
                    if (Math.abs(dx) > 18 || Math.abs(dy) > 18) {
                        dragging[0] = true;
                        lp.leftMargin = Math.max(0, startMargin[0] + (int) dx);
                        lp.topMargin = Math.max(0, startMargin[1] + (int) dy);
                        v.setLayoutParams(lp);
                        return true;
                    }
                    return false;
                case MotionEvent.ACTION_UP:
                    if (dragging[0]) {
                        int maxCols = Math.max(1, (desktopGridLayer.getWidth() / cellW) - 1);
                        int maxRows = Math.max(1, (desktopGridLayer.getHeight() / cellH) - 1);
                        item.gridCol = Math.max(0, Math.min(maxCols, Math.round(lp.leftMargin / (float) cellW)));
                        item.gridRow = Math.max(0, Math.min(maxRows, Math.round(lp.topMargin / (float) cellH)));
                        lp.leftMargin = item.gridCol * cellW;
                        lp.topMargin = item.gridRow * cellH;
                        v.setLayoutParams(lp);
                        config.saveDesktopItems(desktopItems);
                        return true;
                    }
                    return false;
            }
            return false;
        });
    }

    private void openDesktopItem(DesktopItem item) {
        if (DesktopItem.TYPE_BUILTIN.equals(item.type)) {
            launchBuiltInApp(item.builtinKey, null);
        } else if (DesktopItem.TYPE_APP.equals(item.type)) {
            appManager.launchExternalApp(item.packageName, item.activityName);
        } else if (DesktopItem.TYPE_WEB.equals(item.type)) {
            if (item.openFloating) {
                openWebAppFloating(item.title, item.url, true);
            } else {
                Intent browser = new Intent(this, BrowserActivity.class);
                browser.putExtra("url", item.url);
                startActivity(browser);
            }
        } else if (DesktopItem.TYPE_FOLDER.equals(item.type)) {
            openFolderDialog(item);
        }
    }

    private void openFolderDialog(DesktopItem folder) {
        LinearLayout listLayout = new LinearLayout(this);
        listLayout.setOrientation(LinearLayout.VERTICAL);
        listLayout.setPadding(32, 24, 32, 12);

        if (folder.children.isEmpty()) {
            TextView tv = new TextView(this);
            tv.setText("Folder is empty. Tap 'Add App' below to place shortcuts inside.");
            listLayout.addView(tv);
        } else {
            for (DesktopItem child : folder.children) {
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(12, 14, 12, 14);

                ImageView ivChild = new ImageView(this);
                LinearLayout.LayoutParams ivLp = new LinearLayout.LayoutParams(dp(30), dp(30));
                ivLp.setMarginEnd(dp(12));
                ivChild.setLayoutParams(ivLp);
                ivChild.setScaleType(ImageView.ScaleType.FIT_CENTER);
                ivChild.setAdjustViewBounds(true);
                bindDesktopItemIcon(ivChild, null, child);
                row.addView(ivChild);

                TextView tvTitle = new TextView(this);
                tvTitle.setText(child.title);
                tvTitle.setTextSize(15f);
                tvTitle.setTextColor(getResources().getColor(R.color.art_text_primary));
                row.addView(tvTitle);

                row.setOnClickListener(v -> openDesktopItem(child));
                listLayout.addView(row);
            }
        }

        new AlertDialog.Builder(this)
                .setTitle(folder.title)
                .setView(listLayout)
                .setPositiveButton("Add App", (d, w) -> showPickAppIntoFolderDialog(folder))
                .setNegativeButton("Close", null)
                .show();
    }

    private void showPickAppIntoFolderDialog(DesktopItem folder) {
        List<AppEntry> apps = appManager.getCachedApps();
        ArrayAdapter<AppEntry> pickerAdapter = new ArrayAdapter<AppEntry>(this, android.R.layout.simple_list_item_1, apps) {
            @NonNull
            @Override
            public View getView(int position, View convertView, @NonNull ViewGroup parent) {
                LinearLayout row;
                ImageView iv;
                TextView tv;
                if (convertView instanceof LinearLayout && convertView.getTag() instanceof TextView) {
                    row = (LinearLayout) convertView;
                    iv = (ImageView) row.getChildAt(0);
                    tv = (TextView) row.getTag();
                } else {
                    row = new LinearLayout(getContext());
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setPadding(dp(18), dp(10), dp(18), dp(10));

                    iv = new ImageView(getContext());
                    LinearLayout.LayoutParams ivLp = new LinearLayout.LayoutParams(dp(32), dp(32));
                    ivLp.setMarginEnd(dp(14));
                    iv.setLayoutParams(ivLp);
                    iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    iv.setAdjustViewBounds(true);
                    row.addView(iv);

                    tv = new TextView(getContext());
                    tv.setTextSize(15f);
                    tv.setTextColor(getResources().getColor(R.color.art_text_primary));
                    row.addView(tv);
                    row.setTag(tv);
                }
                AppEntry item = getItem(position);
                if (item != null) {
                    tv.setText(item.label);
                    appManager.bindAppIcon(iv, item);
                }
                return row;
            }
        };

        new AlertDialog.Builder(this)
                .setTitle("Add App to " + folder.title)
                .setAdapter(pickerAdapter, (d, which) -> {
                    AppEntry picked = apps.get(which);
                    DesktopItem child = picked.isBuiltin
                            ? DesktopItem.createBuiltin(picked.label, picked.builtinKey, 0, 0, folder.workspaceIndex)
                            : DesktopItem.createApp(picked.label, picked.packageName, picked.activityName, 0, 0, folder.workspaceIndex);
                    folder.children.add(child);
                    config.saveDesktopItems(desktopItems);
                    openFolderDialog(folder);
                })
                .show();
    }

    private void showShortcutContextMenu(View anchor, DesktopItem item) {
        PopupMenu menu = new PopupMenu(this, anchor);
        menu.getMenu().add(0, 1, 0, R.string.open);
        if (DesktopItem.TYPE_WEB.equals(item.type)) {
            menu.getMenu().add(0, 8, 1, "Open in Full Browser");
        }
        menu.getMenu().add(0, 2, 2, R.string.rename);
        menu.getMenu().add(0, 3, 3, "Copy Shortcut (Ctrl+C)");
        menu.getMenu().add(0, 4, 4, "Change Icon");
        if (item.customIconUri != null && !item.customIconUri.isEmpty()) {
            menu.getMenu().add(0, 9, 5, "Reset Default Icon");
        }
        menu.getMenu().add(0, 5, 6, "Delete Shortcut");
        if (DesktopItem.TYPE_APP.equals(item.type)) {
            menu.getMenu().add(0, 6, 7, "App Info");
            menu.getMenu().add(0, 7, 8, "Uninstall App");
        }
        menu.setOnMenuItemClickListener(mi -> {
            switch (mi.getItemId()) {
                case 1:
                    openDesktopItem(item);
                    break;
                case 2:
                    promptRenameDesktopItem(item);
                    break;
                case 3:
                    ClipboardHelper.getInstance().setCopiedDesktopItem(item);
                    Toast.makeText(this, "Copied " + item.title, Toast.LENGTH_SHORT).show();
                    break;
                case 4:
                    pendingCustomIconDesktopItem = item;
                    pendingCustomIconApp = null;
                    iconPickerLauncher.launch("image/*");
                    break;
                case 5:
                    desktopItems.remove(item);
                    config.saveDesktopItems(desktopItems);
                    renderDesktopItems();
                    break;
                case 6:
                    appManager.openAppInfo(item.packageName);
                    break;
                case 7:
                    appManager.uninstallApp(item.packageName);
                    break;
                case 8:
                    Intent browser = new Intent(this, BrowserActivity.class);
                    browser.putExtra("url", item.url);
                    startActivity(browser);
                    break;
                case 9:
                    item.customIconUri = "";
                    config.saveDesktopItems(desktopItems);
                    renderDesktopItems();
                    break;
            }
            return true;
        });
        menu.show();
    }

    private void promptRenameDesktopItem(DesktopItem item) {
        EditText input = new EditText(this);
        input.setText(item.title);
        new AlertDialog.Builder(this)
                .setTitle("Rename Shortcut")
                .setView(input)
                .setPositiveButton("Save", (d, w) -> {
                    String name = input.getText().toString().trim();
                    if (!name.isEmpty()) {
                        item.title = name;
                        config.saveDesktopItems(desktopItems);
                        renderDesktopItems();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void refreshSystemWidgets() {
        for (int i = 0; i < desktopGridLayer.getChildCount(); i++) {
            View child = desktopGridLayer.getChildAt(i);
            TextView tvClock = child.findViewById(R.id.tvWidgetClock);
            if (tvClock != null) {
                TextView tvDate = child.findViewById(R.id.tvWidgetDate);
                TextView tvRam = child.findViewById(R.id.tvWidgetRam);
                TextView tvStorage = child.findViewById(R.id.tvWidgetStorage);
                TextView tvBattery = child.findViewById(R.id.tvWidgetBattery);
                Date now = new Date();
                tvClock.setText(new SimpleDateFormat("HH:mm", Locale.getDefault()).format(now));
                tvDate.setText(new SimpleDateFormat("EEEE, MMM d", Locale.getDefault()).format(now));
                tvRam.setText(SystemTrayHelper.getRamSummary(this));
                tvStorage.setText(SystemTrayHelper.getStorageSummary());
                tvBattery.setText("Battery: " + SystemTrayHelper.getBatteryLevel(this) + "%");
            }
        }
    }

    private void setupQuickSettingsControls() {
        View tileWifi = quickSettingsPanel.findViewById(R.id.tileWifi);
        View tileBt = quickSettingsPanel.findViewById(R.id.tileBluetooth);
        View tileTheme = quickSettingsPanel.findViewById(R.id.tileThemeMode);
        View tileLowRam = quickSettingsPanel.findViewById(R.id.tileLowRam);
        SeekBar sbBrightness = quickSettingsPanel.findViewById(R.id.sbBrightness);
        SeekBar sbVolume = quickSettingsPanel.findViewById(R.id.sbVolume);
        Button btnAndroidSettings = quickSettingsPanel.findViewById(R.id.btnQuickAndroidSettings);

        tileWifi.setOnClickListener(v -> SystemTrayHelper.toggleOrOpenWifi(this));
        tileBt.setOnClickListener(v -> SystemTrayHelper.openBluetoothSettings(this));
        tileTheme.setOnClickListener(v -> {
            int next = (config.getThemeMode() == 2) ? 1 : 2;
            config.setThemeMode(next);
            ThemeHelper.applyNightMode(config);
            recreate();
        });
        tileLowRam.setOnClickListener(v -> {
            boolean next = !config.isLowRamMode(this);
            config.setLowRamMode(next);
            if (next) appManager.trimMemory();
            refreshQuickSettingsPanel();
            Toast.makeText(this, "Low RAM Mode: " + (next ? "ON" : "OFF"), Toast.LENGTH_SHORT).show();
        });

        sbBrightness.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) SystemTrayHelper.setScreenBrightness(DesktopActivity.this, progress);
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.System.canWrite(DesktopActivity.this)) {
                    SystemTrayHelper.requestWriteSettingsPermission(DesktopActivity.this);
                }
            }
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        sbVolume.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) SystemTrayHelper.setVolumePercent(DesktopActivity.this, progress);
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        btnAndroidSettings.setOnClickListener(v -> {
            closeAllOverlaysExcept(null);
            SystemTrayHelper.openAndroidSettings(this, Settings.ACTION_SETTINGS);
        });
    }

    private void refreshQuickSettingsPanel() {
        TextView tvWifi = quickSettingsPanel.findViewById(R.id.tvTileWifiStatus);
        TextView tvBt = quickSettingsPanel.findViewById(R.id.tvTileBtStatus);
        TextView tvTheme = quickSettingsPanel.findViewById(R.id.tvTileTheme);
        TextView tvLowRam = quickSettingsPanel.findViewById(R.id.tvTileLowRam);
        TextView tvBat = quickSettingsPanel.findViewById(R.id.tvQuickBatteryDetail);
        SeekBar sbBrightness = quickSettingsPanel.findViewById(R.id.sbBrightness);
        SeekBar sbVolume = quickSettingsPanel.findViewById(R.id.sbVolume);

        tvWifi.setText(SystemTrayHelper.isWifiConnected(this) ? "Connected" : "Tap to configure");
        tvBt.setText(SystemTrayHelper.isBluetoothEnabled(this) ? "Enabled" : "Tap for settings");
        tvTheme.setText(config.getThemeMode() == 2 ? "Dark Mode: ON" : "Light Mode: ON");
        tvLowRam.setText(config.isLowRamMode(this) ? "Low RAM: ON" : "Low RAM: OFF");
        tvBat.setText("Battery: " + SystemTrayHelper.getBatteryLevel(this) + "%"
                + (SystemTrayHelper.isBatteryCharging(this) ? " (Charging)" : ""));
        sbBrightness.setProgress(SystemTrayHelper.getScreenBrightness(this));
        sbVolume.setProgress(SystemTrayHelper.getVolumePercent(this));
    }

    private void setupNotificationsPanel() {
        rvNotifications = notificationPanel.findViewById(R.id.rvNotifications);
        tvNotificationsEmpty = notificationPanel.findViewById(R.id.tvNotificationsEmpty);
        notificationAdapter = new NotificationAdapter();
        rvNotifications.setLayoutManager(new LinearLayoutManager(this));
        rvNotifications.setAdapter(notificationAdapter);

        notificationPanel.findViewById(R.id.btnClearNotifications).setOnClickListener(v -> {
            ArtNotificationListenerService.clearAllNotifications();
            refreshNotificationsPanel();
        });
        notificationPanel.findViewById(R.id.btnEnableNotificationAccess).setOnClickListener(v -> {
            SystemTrayHelper.openAndroidSettings(this, "android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS");
        });
    }

    private void refreshNotificationsPanel() {
        List<NotificationEntry> list = ArtNotificationListenerService.getNotifications();
        notificationAdapter.submit(list);
        tvNotificationsEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void renderWorkspaceBar() {
        workspaceBar.removeAllViews();
        int count = config.getWorkspaceCount();
        int active = config.getActiveWorkspace();
        for (int i = 0; i < count; i++) {
            final int idx = i;
            Button btn = new Button(this);
            btn.setText(config.getWorkspaceName(i));
            btn.setAllCaps(false);
            btn.setTextSize(12f);
            btn.setBackgroundResource(i == active ? R.drawable.bg_button_primary : R.drawable.bg_button_subtle);
            btn.setTextColor(i == active ? 0xFFFFFFFF : getResources().getColor(R.color.art_text_primary));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(36));
            lp.setMarginEnd(dp(8));
            btn.setLayoutParams(lp);
            btn.setOnClickListener(v -> {
                config.setActiveWorkspace(idx);
                workspaceBar.setVisibility(View.GONE);
                taskbarManager.updateWorkspaceIndicator();
                renderDesktopItems();
            });
            btn.setOnLongClickListener(v -> {
                showWorkspaceOptionsDialog(idx, count);
                return true;
            });
            workspaceBar.addView(btn);
        }
        Button addBtn = new Button(this);
        addBtn.setText("+ New Desktop");
        addBtn.setAllCaps(false);
        addBtn.setTextSize(12f);
        addBtn.setBackgroundResource(R.drawable.bg_button_subtle);
        addBtn.setTextColor(getResources().getColor(R.color.art_text_primary));
        addBtn.setOnClickListener(v -> {
            config.setWorkspaceCount(count + 1);
            config.setActiveWorkspace(count);
            taskbarManager.updateWorkspaceIndicator();
            renderWorkspaceBar();
            renderDesktopItems();
        });
        workspaceBar.addView(addBtn);
    }

    private void showWorkspaceOptionsDialog(int idx, int count) {
        String[] actions = count > 1
                ? new String[]{"Rename Workspace", "Delete Workspace"}
                : new String[]{"Rename Workspace"};
        new AlertDialog.Builder(this)
                .setTitle(config.getWorkspaceName(idx))
                .setItems(actions, (d, which) -> {
                    if (which == 0) {
                        EditText input = new EditText(this);
                        input.setText(config.getWorkspaceName(idx));
                        new AlertDialog.Builder(this)
                                .setTitle("Rename Workspace")
                                .setView(input)
                                .setPositiveButton(R.string.save, (d2, w2) -> {
                                    config.setWorkspaceName(idx, input.getText().toString().trim());
                                    renderWorkspaceBar();
                                })
                                .setNegativeButton(R.string.cancel, null)
                                .show();
                    } else if (which == 1 && count > 1) {
                        for (DesktopItem item : desktopItems) {
                            if (item.workspaceIndex == idx) item.workspaceIndex = 0;
                            else if (item.workspaceIndex > idx) item.workspaceIndex--;
                        }
                        config.saveDesktopItems(desktopItems);
                        config.setWorkspaceCount(count - 1);
                        config.setActiveWorkspace(Math.max(0, Math.min(config.getActiveWorkspace(), count - 2)));
                        taskbarManager.updateWorkspaceIndicator();
                        renderWorkspaceBar();
                        renderDesktopItems();
                    }
                })
                .show();
    }

    private void showInteractiveWindowSwitcher() {
        List<WindowInfo> wins = windowManager.getWindows();
        if (wins.isEmpty()) {
            Toast.makeText(this, R.string.no_open_windows, Toast.LENGTH_SHORT).show();
            return;
        }
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(28, 16, 28, 8);

        AlertDialog[] dialogRef = new AlertDialog[1];
        for (WindowInfo w : wins) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(12, 12, 12, 12);

            ImageView ivWin = new ImageView(this);
            LinearLayout.LayoutParams ivLp = new LinearLayout.LayoutParams(dp(24), dp(24));
            ivLp.setMarginEnd(dp(10));
            ivWin.setLayoutParams(ivLp);
            ivWin.setScaleType(ImageView.ScaleType.FIT_CENTER);
            ivWin.setAdjustViewBounds(true);
            if (w.appKey != null && !w.appKey.isEmpty()) {
                appManager.bindIconByKey(ivWin, w.appKey);
            } else {
                ivWin.setImageResource(w.iconResId);
            }
            row.addView(ivWin);

            TextView tv = new TextView(this);
            String state = w.isMinimized ? " [Minimized]" : (w == windowManager.getActiveWindow() ? " [Active]" : "");
            tv.setText(w.title + state);
            tv.setTextSize(13f);
            tv.setTextColor(getResources().getColor(R.color.art_text_primary));
            LinearLayout.LayoutParams tvLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            tv.setLayoutParams(tvLp);
            tv.setOnClickListener(v -> {
                windowManager.focusWindow(w);
                if (dialogRef[0] != null) dialogRef[0].dismiss();
            });
            row.addView(tv);

            Button btnLeft = new Button(this);
            btnLeft.setText("L");
            btnLeft.setAllCaps(false);
            btnLeft.setOnClickListener(v -> {
                windowManager.snapLeft(w);
                if (dialogRef[0] != null) dialogRef[0].dismiss();
            });
            row.addView(btnLeft);

            Button btnRight = new Button(this);
            btnRight.setText("R");
            btnRight.setAllCaps(false);
            btnRight.setOnClickListener(v -> {
                windowManager.snapRight(w);
                if (dialogRef[0] != null) dialogRef[0].dismiss();
            });
            row.addView(btnRight);

            Button btnClose = new Button(this);
            btnClose.setText("X");
            btnClose.setAllCaps(false);
            btnClose.setOnClickListener(v -> {
                windowManager.closeWindow(w);
                if (dialogRef[0] != null) dialogRef[0].dismiss();
            });
            row.addView(btnClose);

            list.addView(row);
        }

        dialogRef[0] = new AlertDialog.Builder(this)
                .setTitle(R.string.window_switcher_title)
                .setView(list)
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void toggleOverlay(View target) {
        boolean show = target.getVisibility() != View.VISIBLE;
        closeAllOverlaysExcept(show ? target : null);
        target.setVisibility(show ? View.VISIBLE : View.GONE);
        if (show && target == startMenuPanel) {
            startMenuManager.refresh();
        }
    }

    private void closeAllOverlaysExcept(View keep) {
        if (keep != startMenuPanel) startMenuPanel.setVisibility(View.GONE);
        if (keep != quickSettingsPanel) quickSettingsPanel.setVisibility(View.GONE);
        if (keep != notificationPanel) notificationPanel.setVisibility(View.GONE);
        if (keep != workspaceBar) workspaceBar.setVisibility(View.GONE);
        if (keep != altTabOverlay) altTabOverlay.setVisibility(View.GONE);
    }

    private boolean anyOverlayVisible() {
        return startMenuPanel.getVisibility() == View.VISIBLE
                || quickSettingsPanel.getVisibility() == View.VISIBLE
                || notificationPanel.getVisibility() == View.VISIBLE
                || workspaceBar.getVisibility() == View.VISIBLE
                || altTabOverlay.getVisibility() == View.VISIBLE;
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            int code = event.getKeyCode();
            if (code == KeyEvent.KEYCODE_META_LEFT || code == KeyEvent.KEYCODE_META_RIGHT) {
                toggleOverlay(startMenuPanel);
                return true;
            }
            if (code == KeyEvent.KEYCODE_ESCAPE) {
                if (anyOverlayVisible()) {
                    closeAllOverlaysExcept(null);
                    return true;
                }
            }
            if (code == KeyEvent.KEYCODE_F5) {
                renderDesktopItems();
                appManager.loadInstalledAppsAsync(a -> startMenuManager.refresh());
                return true;
            }
            if (event.isAltPressed() && code == KeyEvent.KEYCODE_TAB) {
                cycleAltTabSwitcher();
                return true;
            }
            if (event.isCtrlPressed() && code == KeyEvent.KEYCODE_W) {
                WindowInfo active = windowManager.getActiveWindow();
                if (active != null) {
                    windowManager.closeWindow(active);
                    return true;
                }
            }
            if (event.isCtrlPressed() && code == KeyEvent.KEYCODE_M) {
                WindowInfo active = windowManager.getActiveWindow();
                if (active != null) {
                    windowManager.minimizeWindow(active);
                    return true;
                }
            }
            if (event.isCtrlPressed() && code == KeyEvent.KEYCODE_C) {
                if (selectedDesktopItem != null) {
                    ClipboardHelper.getInstance().setCopiedDesktopItem(selectedDesktopItem);
                    Toast.makeText(this, "Copied " + selectedDesktopItem.title, Toast.LENGTH_SHORT).show();
                    return true;
                }
            }
            if (event.isCtrlPressed() && code == KeyEvent.KEYCODE_V) {
                if (ClipboardHelper.getInstance().getCopiedDesktopItem() != null) {
                    pasteCopiedDesktopShortcut();
                    return true;
                }
            }
            if (event.isCtrlPressed() && code == KeyEvent.KEYCODE_SPACE) {
                closeAllOverlaysExcept(startMenuPanel);
                startMenuPanel.setVisibility(View.VISIBLE);
                startMenuManager.focusSearch();
                return true;
            }
            if (event.isCtrlPressed() && code == KeyEvent.KEYCODE_DPAD_RIGHT) {
                int next = (config.getActiveWorkspace() + 1) % config.getWorkspaceCount();
                config.setActiveWorkspace(next);
                taskbarManager.updateWorkspaceIndicator();
                renderDesktopItems();
                return true;
            }
            if (event.isCtrlPressed() && code == KeyEvent.KEYCODE_DPAD_LEFT) {
                int c = config.getWorkspaceCount();
                int prev = (config.getActiveWorkspace() - 1 + c) % c;
                config.setActiveWorkspace(prev);
                taskbarManager.updateWorkspaceIndicator();
                renderDesktopItems();
                return true;
            }
            if (code == KeyEvent.KEYCODE_ENTER && !anyOverlayVisible() && selectedDesktopItem != null
                    && windowManager.getActiveWindow() == null) {
                openDesktopItem(selectedDesktopItem);
                return true;
            }
        } else if (event.getAction() == KeyEvent.ACTION_UP) {
            if ((event.getKeyCode() == KeyEvent.KEYCODE_ALT_LEFT || event.getKeyCode() == KeyEvent.KEYCODE_ALT_RIGHT)
                    && altTabOverlay.getVisibility() == View.VISIBLE) {
                List<WindowInfo> wins = windowManager.getWindows();
                if (!wins.isEmpty() && altTabIndex < wins.size()) {
                    windowManager.focusWindow(wins.get(altTabIndex));
                }
                altTabOverlay.setVisibility(View.GONE);
                return true;
            }
        }
        return super.dispatchKeyEvent(event);
    }

    private void cycleAltTabSwitcher() {
        List<WindowInfo> wins = windowManager.getWindows();
        if (wins.isEmpty()) {
            Toast.makeText(this, R.string.no_open_windows, Toast.LENGTH_SHORT).show();
            return;
        }
        altTabIndex = (altTabIndex + 1) % wins.size();
        altTabList.removeAllViews();
        for (int i = 0; i < wins.size(); i++) {
            WindowInfo w = wins.get(i);
            boolean activeItem = (i == altTabIndex);
            LinearLayout itemRow = new LinearLayout(this);
            itemRow.setOrientation(LinearLayout.HORIZONTAL);
            itemRow.setGravity(Gravity.CENTER_VERTICAL);
            itemRow.setPadding(dp(12), 0, dp(12), 0);
            itemRow.setBackgroundResource(activeItem ? R.drawable.bg_button_primary : R.drawable.bg_button_subtle);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(44));
            lp.setMarginEnd(dp(8));
            itemRow.setLayoutParams(lp);

            ImageView ivWin = new ImageView(this);
            LinearLayout.LayoutParams ivLp = new LinearLayout.LayoutParams(dp(22), dp(22));
            ivLp.setMarginEnd(dp(8));
            ivWin.setLayoutParams(ivLp);
            ivWin.setScaleType(ImageView.ScaleType.FIT_CENTER);
            ivWin.setAdjustViewBounds(true);
            if (w.appKey != null && !w.appKey.isEmpty()) {
                appManager.bindIconByKey(ivWin, w.appKey);
            } else {
                ivWin.setImageResource(w.iconResId);
            }
            itemRow.addView(ivWin);

            TextView tvWin = new TextView(this);
            tvWin.setText(w.title);
            tvWin.setTextSize(13f);
            tvWin.setTextColor(activeItem ? 0xFFFFFFFF : getResources().getColor(R.color.art_text_primary));
            itemRow.addView(tvWin);

            itemRow.setOnClickListener(v -> {
                windowManager.focusWindow(w);
                altTabOverlay.setVisibility(View.GONE);
            });
            altTabList.addView(itemRow);
        }
        altTabOverlay.setVisibility(View.VISIBLE);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private static class NotificationAdapter extends RecyclerView.Adapter<NotificationAdapter.VH> {
        private final List<NotificationEntry> items = new ArrayList<>();

        void submit(List<NotificationEntry> data) {
            items.clear();
            items.addAll(data);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_notification, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int pos) {
            NotificationEntry n = items.get(pos);
            h.tvApp.setText(n.appName);
            h.tvTitle.setText(n.title);
            h.tvBody.setText(n.body);
            h.tvTime.setText(new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date(n.timestamp)));
        }

        @Override
        public int getItemCount() { return items.size(); }

        static class VH extends RecyclerView.ViewHolder {
            TextView tvApp, tvTime, tvTitle, tvBody;
            VH(@NonNull View v) {
                super(v);
                tvApp = v.findViewById(R.id.tvNotifApp);
                tvTime = v.findViewById(R.id.tvNotifTime);
                tvTitle = v.findViewById(R.id.tvNotifTitle);
                tvBody = v.findViewById(R.id.tvNotifBody);
            }
        }
    }
}
