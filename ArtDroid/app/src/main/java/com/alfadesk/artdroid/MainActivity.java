package com.alfadesk.artdroid;

import android.content.Intent;
import android.os.Bundle;
import android.util.DisplayMetrics;

import androidx.appcompat.app.AppCompatActivity;

import com.alfadesk.artdroid.model.DesktopItem;
import com.alfadesk.artdroid.service.ArtNotificationListenerService;
import com.alfadesk.artdroid.utils.ConfigManager;
import com.alfadesk.artdroid.utils.DisplayProfileHelper;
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

        DisplayMetrics dm = getResources().getDisplayMetrics();
        int cellW = DisplayProfileHelper.getScaledCellWidthPx(this, cfg);
        int cellH = DisplayProfileHelper.getScaledCellHeightPx(this, cfg);
        int availW = Math.max(cellW * 3, dm.widthPixels - Math.round(24 * dm.density));
        int availH = Math.max(cellH * 4, dm.heightPixels - Math.round(120 * dm.density));
        int cols = Math.max(3, availW / cellW);
        int rows = Math.max(4, availH / cellH);

        boolean[][] occupied = new boolean[cols][rows];
        List<DesktopItem> defaults = new ArrayList<>();

        // Place System Monitor & Quick Tools widgets on the right side (or lower grid on compact screens) without overlap
        int widgetSpanC = Math.min(3, Math.max(2, cols));
        int widgetSpanR = 2;
        int widgetCol = Math.max(0, cols - widgetSpanC);
        int sysRow = 0;
        int toolsRow = (rows >= 4) ? 2 : 0;

        DesktopItem sysWidget = DesktopItem.createSystemWidget(widgetCol, sysRow, 0);
        sysWidget.spanCols = widgetSpanC;
        sysWidget.spanRows = widgetSpanR;
        if (cols >= 5 || rows >= 5) {
            if (cols < 5) {
                // On portrait phones, place widgets neatly in bottom rows so left/top icons start cleanly from (0,0)
                sysWidget.gridCol = 0;
                sysWidget.gridRow = Math.max(0, rows - 2);
            }
            defaults.add(sysWidget);
            markBlock(occupied, sysWidget.gridCol, sysWidget.gridRow, sysWidget.spanCols, sysWidget.spanRows);
        }

        if (cols >= 5 && rows >= 4) {
            DesktopItem toolsWidget = DesktopItem.createToolsWidget(widgetCol, toolsRow, 0);
            toolsWidget.spanCols = widgetSpanC;
            toolsWidget.spanRows = widgetSpanR;
            defaults.add(toolsWidget);
            markBlock(occupied, toolsWidget.gridCol, toolsWidget.gridRow, toolsWidget.spanCols, toolsWidget.spanRows);
        } else if (rows >= 6 && cols >= 4) {
            DesktopItem toolsWidget = DesktopItem.createToolsWidget(Math.max(0, cols - 2), Math.max(0, rows - 2), 0);
            toolsWidget.spanCols = 2;
            toolsWidget.spanRows = 2;
            if (isBlockFree(occupied, toolsWidget.gridCol, toolsWidget.gridRow, 2, 2)) {
                defaults.add(toolsWidget);
                markBlock(occupied, toolsWidget.gridCol, toolsWidget.gridRow, 2, 2);
            }
        }

        List<DesktopItem> shortcuts = new ArrayList<>();
        shortcuts.add(DesktopItem.createBuiltin("This PC", "file_manager", 0, 0, 0));
        shortcuts.add(DesktopItem.createBuiltin("Browser", "browser", 0, 0, 0));
        shortcuts.add(DesktopItem.createBuiltin("Notes", "notes", 0, 0, 0));
        shortcuts.add(DesktopItem.createBuiltin("Calculator", "calculator", 0, 0, 0));
        shortcuts.add(DesktopItem.createBuiltin("Photos", "photos", 0, 0, 0));
        shortcuts.add(DesktopItem.createBuiltin("Music", "music", 0, 0, 0));
        shortcuts.add(DesktopItem.createBuiltin("Calendar", "calendar", 0, 0, 0));
        shortcuts.add(DesktopItem.createBuiltin("Settings", "settings", 0, 0, 0));
        shortcuts.add(DesktopItem.createWeb("Google", "https://www.google.com", 0, 0, 0));

        DesktopItem toolsFolder = DesktopItem.createFolder("Utilities", 0, 0, 0);
        toolsFolder.children.add(DesktopItem.createBuiltin("Clock", "clock", 0, 0, 0));
        toolsFolder.children.add(DesktopItem.createBuiltin("PDF Viewer", "pdf", 0, 0, 0));
        toolsFolder.children.add(DesktopItem.createBuiltin("Text Editor", "text_editor", 0, 0, 0));
        toolsFolder.children.add(DesktopItem.createBuiltin("Video Player", "video", 0, 0, 0));
        shortcuts.add(toolsFolder);

        shortcuts.add(DesktopItem.createBuiltin("Web Apps", "webapp_manager", 0, 0, 0));
        shortcuts.add(DesktopItem.createBuiltin("System Info", "system_info", 0, 0, 0));

        for (DesktopItem shortcut : shortcuts) {
            int[] free = findFirstFreeCellColumnMajor(occupied, cols, rows);
            if (free == null) break;
            shortcut.gridCol = free[0];
            shortcut.gridRow = free[1];
            occupied[free[0]][free[1]] = true;
            defaults.add(shortcut);
        }

        cfg.saveDesktopItems(defaults);
        cfg.setInitialized(true);
        ArtNotificationListenerService.postInternalNotification(
                "Welcome to ArtDroid PC Launcher",
                "Right-click or long-press the desktop for options. Press Start to explore all apps."
        );
    }

    private static void markBlock(boolean[][] occupied, int col, int row, int spanC, int spanR) {
        int cols = occupied.length;
        int rows = occupied[0].length;
        for (int c = Math.max(0, col); c < Math.min(cols, col + spanC); c++) {
            for (int r = Math.max(0, row); r < Math.min(rows, row + spanR); r++) {
                occupied[c][r] = true;
            }
        }
    }

    private static boolean isBlockFree(boolean[][] occupied, int col, int row, int spanC, int spanR) {
        int cols = occupied.length;
        int rows = occupied[0].length;
        if (col < 0 || row < 0 || col + spanC > cols || row + spanR > rows) return false;
        for (int c = col; c < col + spanC; c++) {
            for (int r = row; r < row + spanR; r++) {
                if (occupied[c][r]) return false;
            }
        }
        return true;
    }

    private static int[] findFirstFreeCellColumnMajor(boolean[][] occupied, int cols, int rows) {
        for (int c = 0; c < cols; c++) {
            for (int r = 0; r < rows; r++) {
                if (!occupied[c][r]) return new int[]{c, r};
            }
        }
        return null;
    }
}
