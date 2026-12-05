package com.alfadesk.artdroid;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.EditText;
import android.widget.RadioGroup;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;

import com.alfadesk.artdroid.apps.SystemInfoView;
import com.alfadesk.artdroid.utils.BackupHelper;
import com.alfadesk.artdroid.utils.ConfigManager;
import com.alfadesk.artdroid.utils.DisplayProfileHelper;
import com.alfadesk.artdroid.utils.IconCache;
import com.alfadesk.artdroid.utils.LocaleHelper;
import com.alfadesk.artdroid.utils.SystemTrayHelper;
import com.alfadesk.artdroid.utils.ThemeHelper;

public class SettingsActivity extends AppCompatActivity {

    private ConfigManager config;
    private TextView tvDefaultLauncherStatus;

    private final ActivityResultLauncher<String> wallpaperPickerLauncher = registerForActivityResult(
            new ActivityResultContracts.GetContent(),
            uri -> {
                if (uri != null) {
                    try {
                        getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    } catch (Exception ignored) {
                    }
                    config.setWallpaperUri(uri.toString());
                    Toast.makeText(this, "Custom wallpaper applied", Toast.LENGTH_SHORT).show();
                }
            }
    );

    private final ActivityResultLauncher<String> exportBackupLauncher = registerForActivityResult(
            new ActivityResultContracts.CreateDocument("application/json"),
            uri -> {
                if (uri != null) {
                    boolean ok = BackupHelper.exportToUri(this, uri, config);
                    Toast.makeText(this, ok ? "Backup exported successfully" : "Failed to export backup", Toast.LENGTH_SHORT).show();
                }
            }
    );

    private final ActivityResultLauncher<String[]> importBackupLauncher = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(),
            uri -> {
                if (uri != null) {
                    boolean ok = BackupHelper.importFromUri(this, uri, config);
                    if (ok) {
                        LocaleHelper.applyLanguage(config);
                        ThemeHelper.applyNightMode(config);
                        Toast.makeText(this, "Backup restored successfully", Toast.LENGTH_SHORT).show();
                        recreate();
                    } else {
                        Toast.makeText(this, "Invalid backup file", Toast.LENGTH_SHORT).show();
                    }
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        config = new ConfigManager(this);
        LocaleHelper.applyLanguage(config);
        ThemeHelper.applyNightMode(config);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        findViewById(R.id.btnSettingsBack).setOnClickListener(v -> finish());
        tvDefaultLauncherStatus = findViewById(R.id.tvDefaultLauncherStatus);
        updateDefaultLauncherStatus();

        findViewById(R.id.btnSetDefaultLauncher).setOnClickListener(v ->
                SystemTrayHelper.openAndroidSettings(this, Settings.ACTION_HOME_SETTINGS));

        findViewById(R.id.btnOpenSystemInfo).setOnClickListener(v ->
                new AlertDialog.Builder(this)
                        .setTitle(R.string.system_info_title)
                        .setView(SystemInfoView.create(this))
                        .setNegativeButton(R.string.cancel, null)
                        .show());

        // Language selector
        RadioGroup rgLang = findViewById(R.id.rgLanguage);
        String curLang = config.getLanguageCode();
        if (LocaleHelper.LANG_ENGLISH.equals(curLang)) rgLang.check(R.id.rbLangEnglish);
        else if (LocaleHelper.LANG_INDONESIAN.equals(curLang)) rgLang.check(R.id.rbLangIndonesian);
        else rgLang.check(R.id.rbLangSystem);

        rgLang.setOnCheckedChangeListener((group, checkedId) -> {
            String next = LocaleHelper.LANG_SYSTEM;
            if (checkedId == R.id.rbLangEnglish) next = LocaleHelper.LANG_ENGLISH;
            else if (checkedId == R.id.rbLangIndonesian) next = LocaleHelper.LANG_INDONESIAN;
            if (!next.equals(config.getLanguageCode())) {
                config.setLanguageCode(next);
                LocaleHelper.applyLanguage(config);
                recreate();
            }
        });

        // Display Profile & Scaling
        RadioGroup rgProfile = findViewById(R.id.rgDisplayProfile);
        String prof = config.getDisplayProfile();
        if (DisplayProfileHelper.PROFILE_PHONE_COMPACT.equals(prof)) rgProfile.check(R.id.rbProfileCompact);
        else if (DisplayProfileHelper.PROFILE_PHONE_STANDARD.equals(prof)) rgProfile.check(R.id.rbProfilePhone);
        else if (DisplayProfileHelper.PROFILE_TABLET_HD.equals(prof)) rgProfile.check(R.id.rbProfileTablet);
        else if (DisplayProfileHelper.PROFILE_DESKTOP_PC.equals(prof)) rgProfile.check(R.id.rbProfileDesktop);
        else rgProfile.check(R.id.rbProfileAuto);

        rgProfile.setOnCheckedChangeListener((group, checkedId) -> {
            String next = DisplayProfileHelper.PROFILE_AUTO;
            if (checkedId == R.id.rbProfileCompact) next = DisplayProfileHelper.PROFILE_PHONE_COMPACT;
            else if (checkedId == R.id.rbProfilePhone) next = DisplayProfileHelper.PROFILE_PHONE_STANDARD;
            else if (checkedId == R.id.rbProfileTablet) next = DisplayProfileHelper.PROFILE_TABLET_HD;
            else if (checkedId == R.id.rbProfileDesktop) next = DisplayProfileHelper.PROFILE_DESKTOP_PC;
            config.setDisplayProfile(next);
            Toast.makeText(this, DisplayProfileHelper.getProfileDisplayLabel(this, next), Toast.LENGTH_SHORT).show();
        });

        TextView tvScale = findViewById(R.id.tvScaleValue);
        SeekBar sbScale = findViewById(R.id.sbDisplayScale);
        int curScale = config.getDisplayScalePercent();
        tvScale.setText("Scale: " + curScale + "%");
        sbScale.setProgress(Math.max(0, Math.min(65, curScale - 75)));
        sbScale.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int pct = 75 + progress;
                tvScale.setText("Scale: " + pct + "%");
                if (fromUser) config.setDisplayScalePercent(pct);
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        // Theme & Wallpaper
        RadioGroup rgTheme = findViewById(R.id.rgThemeMode);
        int mode = config.getThemeMode();
        if (mode == 1) rgTheme.check(R.id.rbThemeLight);
        else if (mode == 2) rgTheme.check(R.id.rbThemeDark);
        else rgTheme.check(R.id.rbThemeSystem);

        rgTheme.setOnCheckedChangeListener((group, checkedId) -> {
            int next = 0;
            if (checkedId == R.id.rbThemeLight) next = 1;
            else if (checkedId == R.id.rbThemeDark) next = 2;
            config.setThemeMode(next);
            ThemeHelper.applyNightMode(config);
            recreate();
        });

        findViewById(R.id.btnWallBloom).setOnClickListener(v -> selectPresetWallpaper("bloom"));
        findViewById(R.id.btnWallMidnight).setOnClickListener(v -> selectPresetWallpaper("midnight"));
        findViewById(R.id.btnWallSunrise).setOnClickListener(v -> selectPresetWallpaper("sunrise"));
        findViewById(R.id.btnWallEmerald).setOnClickListener(v -> selectPresetWallpaper("emerald"));
        findViewById(R.id.btnPickCustomWallpaper).setOnClickListener(v -> wallpaperPickerLauncher.launch("image/*"));

        findViewById(R.id.btnAccentBlue).setOnClickListener(v -> selectAccent("blue"));
        findViewById(R.id.btnAccentIndigo).setOnClickListener(v -> selectAccent("indigo"));
        findViewById(R.id.btnAccentEmerald).setOnClickListener(v -> selectAccent("emerald"));
        findViewById(R.id.btnAccentCrimson).setOnClickListener(v -> selectAccent("crimson"));
        findViewById(R.id.btnAccentAmber).setOnClickListener(v -> selectAccent("amber"));

        RadioGroup rgIcon = findViewById(R.id.rgIconSize);
        int iconMode = config.getIconSizeMode();
        if (iconMode == 0) rgIcon.check(R.id.rbIconSmall);
        else if (iconMode == 2) rgIcon.check(R.id.rbIconLarge);
        else rgIcon.check(R.id.rbIconMedium);

        rgIcon.setOnCheckedChangeListener((group, checkedId) -> {
            int next = 1;
            if (checkedId == R.id.rbIconSmall) next = 0;
            else if (checkedId == R.id.rbIconLarge) next = 2;
            config.setIconSizeMode(next);
            Toast.makeText(this, "Desktop icon size updated", Toast.LENGTH_SHORT).show();
        });

        SwitchCompat swCenter = findViewById(R.id.swTaskbarCenter);
        SwitchCompat swReduceAnim = findViewById(R.id.swReduceAnimations);
        SwitchCompat swLowRam = findViewById(R.id.swLowRamMode);

        swCenter.setChecked(config.isTaskbarCentered());
        swReduceAnim.setChecked(config.isReduceAnimations());
        swLowRam.setChecked(config.isLowRamMode(this));

        swCenter.setOnCheckedChangeListener((b, isChecked) -> config.setTaskbarCentered(isChecked));
        swReduceAnim.setOnCheckedChangeListener((b, isChecked) -> config.setReduceAnimations(isChecked));
        swLowRam.setOnCheckedChangeListener((b, isChecked) -> {
            config.setLowRamMode(isChecked);
            if (isChecked) IconCache.getInstance(this).clear();
        });

        EditText etProfile = findViewById(R.id.etProfileName);
        etProfile.setText(config.getUserName());
        findViewById(R.id.btnSaveProfileName).setOnClickListener(v -> {
            String n = etProfile.getText().toString().trim();
            if (!n.isEmpty()) {
                config.setUserName(n);
                Toast.makeText(this, "Profile name saved", Toast.LENGTH_SHORT).show();
            }
        });

        findViewById(R.id.btnBackupConfig).setOnClickListener(v -> {
            boolean ok = config.backupDesktopLayout();
            Toast.makeText(this, ok ? "Desktop layout backed up" : "Nothing to back up", Toast.LENGTH_SHORT).show();
        });

        findViewById(R.id.btnRestoreConfig).setOnClickListener(v -> {
            boolean ok = config.restoreDesktopLayout();
            Toast.makeText(this, ok ? "Desktop layout restored" : "No backup found", Toast.LENGTH_SHORT).show();
        });

        findViewById(R.id.btnExportJsonBackup).setOnClickListener(v ->
                exportBackupLauncher.launch("artdroid_backup.json"));

        findViewById(R.id.btnImportJsonBackup).setOnClickListener(v ->
                importBackupLauncher.launch(new String[]{"application/json", "*/*"}));

        findViewById(R.id.btnClearCache).setOnClickListener(v -> {
            IconCache.getInstance(this).clear();
            Toast.makeText(this, "Icon & cache cleared", Toast.LENGTH_SHORT).show();
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateDefaultLauncherStatus();
    }

    private void updateDefaultLauncherStatus() {
        if (tvDefaultLauncherStatus == null) return;
        boolean isDefault = SystemTrayHelper.isArtDroidDefaultLauncher(this);
        tvDefaultLauncherStatus.setText(isDefault ? R.string.default_launcher_active : R.string.default_launcher_inactive);
    }

    private void selectPresetWallpaper(String key) {
        config.setWallpaperUri("");
        config.setWallpaperKey(key);
        Toast.makeText(this, "Wallpaper set to " + key, Toast.LENGTH_SHORT).show();
    }

    private void selectAccent(String key) {
        config.setAccentColorKey(key);
        Toast.makeText(this, "Accent color set to " + key, Toast.LENGTH_SHORT).show();
    }
}
