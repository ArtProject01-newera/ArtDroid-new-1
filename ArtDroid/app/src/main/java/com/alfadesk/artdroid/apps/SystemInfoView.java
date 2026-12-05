package com.alfadesk.artdroid.apps;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.os.Build;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.alfadesk.artdroid.BuildConfig;
import com.alfadesk.artdroid.R;
import com.alfadesk.artdroid.utils.ClipboardHelper;
import com.alfadesk.artdroid.utils.ConfigManager;
import com.alfadesk.artdroid.utils.DisplayProfileHelper;
import com.alfadesk.artdroid.utils.SystemTrayHelper;

import java.util.Locale;

public class SystemInfoView {

    public static View create(Context context) {
        ConfigManager config = new ConfigManager(context);

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(context.getResources().getColor(R.color.art_window_bg));
        root.setPadding(dp(context, 12), dp(context, 12), dp(context, 12), dp(context, 12));

        ScrollView scroll = new ScrollView(context);
        scroll.setBackgroundResource(R.drawable.bg_button_subtle);
        scroll.setPadding(dp(context, 12), dp(context, 10), dp(context, 12), dp(context, 10));
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        scroll.setLayoutParams(sLp);

        TextView tvInfo = new TextView(context);
        tvInfo.setTextSize(12.5f);
        tvInfo.setTextColor(context.getResources().getColor(R.color.art_text_primary));
        tvInfo.setLineSpacing(dp(context, 4), 1.08f);
        scroll.addView(tvInfo);
        root.addView(scroll);

        LinearLayout actions = new LinearLayout(context);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.END);
        LinearLayout.LayoutParams aLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        aLp.topMargin = dp(context, 10);
        actions.setLayoutParams(aLp);

        Button btnRefresh = new Button(context);
        btnRefresh.setText("Refresh");
        btnRefresh.setAllCaps(false);
        btnRefresh.setTextSize(12f);
        btnRefresh.setMinWidth(0);
        btnRefresh.setMinimumWidth(0);
        btnRefresh.setPadding(dp(context, 14), 0, dp(context, 14), 0);
        btnRefresh.setBackgroundResource(R.drawable.bg_button_subtle);
        btnRefresh.setTextColor(context.getResources().getColor(R.color.art_text_primary));
        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(context, 34));
        rLp.setMarginEnd(dp(context, 8));
        btnRefresh.setLayoutParams(rLp);

        Button btnCopy = new Button(context);
        btnCopy.setText("Copy Info");
        btnCopy.setAllCaps(false);
        btnCopy.setTextSize(12f);
        btnCopy.setMinWidth(0);
        btnCopy.setMinimumWidth(0);
        btnCopy.setPadding(dp(context, 14), 0, dp(context, 14), 0);
        btnCopy.setBackgroundResource(R.drawable.bg_button_primary);
        btnCopy.setTextColor(0xFFFFFFFF);
        btnCopy.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(context, 34)));

        actions.addView(btnRefresh);
        actions.addView(btnCopy);
        root.addView(actions);

        Runnable populate = () -> tvInfo.setText(buildSummary(context, config));
        populate.run();

        btnRefresh.setOnClickListener(v -> populate.run());
        btnCopy.setOnClickListener(v -> {
            ClipboardHelper.getInstance().copyText(context, tvInfo.getText().toString());
            Toast.makeText(context, "System info copied", Toast.LENGTH_SHORT).show();
        });

        return root;
    }

    private static String buildSummary(Context context, ConfigManager config) {
        DisplayMetrics dm = context.getResources().getDisplayMetrics();
        String abis = Build.SUPPORTED_ABIS != null ? android.text.TextUtils.join(", ", Build.SUPPORTED_ABIS) : "Unknown";
        int cores = Runtime.getRuntime().availableProcessors();
        boolean isDefault = SystemTrayHelper.isArtDroidDefaultLauncher(context);
        int batPct = SystemTrayHelper.getBatteryLevel(context);
        boolean charging = SystemTrayHelper.isBatteryCharging(context);

        float tempC = 0f;
        try {
            Intent batIntent = context.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (batIntent != null) {
                int temp = batIntent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0);
                tempC = temp / 10f;
            }
        } catch (Exception ignored) {
        }

        return String.format(Locale.US,
                "ArtDroid Version: %s (%d)\n"
                        + "Default Launcher: %s\n"
                        + "Device: %s %s\n"
                        + "Android: %s (API %d)\n"
                        + "CPU Cores: %d (%s)\n"
                        + "Screen: %dx%d px (%.2fx density)\n"
                        + "Display Profile: %s (%d%%)\n"
                        + "%s\n"
                        + "%s\n"
                        + "Battery: %d%%%s (%.1f°C)\n"
                        + "Wi-Fi: %s\n"
                        + "Workspaces: %d (Active D%d)",
                BuildConfig.VERSION_NAME,
                BuildConfig.VERSION_CODE,
                isDefault ? "Active" : "Not default",
                Build.MANUFACTURER,
                Build.MODEL,
                Build.VERSION.RELEASE,
                Build.VERSION.SDK_INT,
                cores,
                abis,
                dm.widthPixels,
                dm.heightPixels,
                dm.density,
                DisplayProfileHelper.getProfileDisplayLabel(context, config.getDisplayProfile()),
                config.getDisplayScalePercent(),
                SystemTrayHelper.getRamSummary(context),
                SystemTrayHelper.getStorageSummary(),
                batPct,
                charging ? " (Charging)" : "",
                tempC,
                SystemTrayHelper.isWifiConnected(context) ? "Connected" : "Disconnected",
                config.getWorkspaceCount(),
                config.getActiveWorkspace() + 1
        );
    }

    private static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }
}
