package com.alfadesk.artdroid;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.alfadesk.artdroid.model.DesktopItem;
import com.alfadesk.artdroid.service.ArtNotificationListenerService;
import com.alfadesk.artdroid.utils.ConfigManager;
import com.alfadesk.artdroid.utils.LocaleHelper;
import com.alfadesk.artdroid.utils.ThemeHelper;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ConfigManager cfg = new ConfigManager(this);
        LocaleHelper.applyLanguage(cfg);
        ThemeHelper.applyNightMode(cfg);
        super.onCreate(savedInstanceState);

        ensureInitialDesktopSetup(cfg);

        Intent intent = new Intent(this, DesktopActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
        startActivity(intent);
        overridePendingTransition(0, 0);
        finish();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        Intent desktopIntent = new Intent(this, DesktopActivity.class);
        desktopIntent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
        startActivity(desktopIntent);
        overridePendingTransition(0, 0);
    }

    private void ensureInitialDesktopSetup(ConfigManager cfg) {
        if (cfg.isInitialized()) return;

        List<DesktopItem> defaults = new ArrayList<>();
        defaults.add(DesktopItem.createBuiltin("This PC", "file_manager", 0, 0, 0));
        defaults.add(DesktopItem.createBuiltin("Browser", "browser", 0, 1, 0));
        defaults.add(DesktopItem.createBuiltin("Notes", "notes", 0, 2, 0));
        defaults.add(DesktopItem.createBuiltin("Calculator", "calculator", 0, 3, 0));
        defaults.add(DesktopItem.createBuiltin("Photos", "photos", 1, 0, 0));
        defaults.add(DesktopItem.createBuiltin("Music", "music", 1, 1, 0));
        defaults.add(DesktopItem.createBuiltin("Calendar", "calendar", 1, 2, 0));
        defaults.add(DesktopItem.createBuiltin("Settings", "settings", 1, 3, 0));
        defaults.add(DesktopItem.createWeb("Google", "https://www.google.com", 2, 0, 0));

        DesktopItem toolsFolder = DesktopItem.createFolder("Utilities", 2, 1, 0);
        toolsFolder.children.add(DesktopItem.createBuiltin("Clock", "clock", 0, 0, 0));
        toolsFolder.children.add(DesktopItem.createBuiltin("PDF Viewer", "pdf", 0, 0, 0));
        toolsFolder.children.add(DesktopItem.createBuiltin("Text Editor", "text_editor", 0, 0, 0));
        toolsFolder.children.add(DesktopItem.createBuiltin("Video Player", "video", 0, 0, 0));
        defaults.add(toolsFolder);

        defaults.add(DesktopItem.createBuiltin("Web Apps", "webapp_manager", 2, 2, 0));
        defaults.add(DesktopItem.createBuiltin("System Info", "system_info", 2, 3, 0));
        defaults.add(DesktopItem.createSystemWidget(4, 0, 0));
        defaults.add(DesktopItem.createToolsWidget(4, 2, 0));

        cfg.saveDesktopItems(defaults);
        cfg.setInitialized(true);
        ArtNotificationListenerService.postInternalNotification(
                "Welcome to ArtDroid PC Launcher",
                "Right-click or long-press the desktop for options. Press Start to explore all apps."
        );
    }
}
