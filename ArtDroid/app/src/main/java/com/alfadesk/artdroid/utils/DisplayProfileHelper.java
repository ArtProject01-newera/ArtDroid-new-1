package com.alfadesk.artdroid.utils;

import android.content.Context;
import android.content.res.Configuration;

import com.alfadesk.artdroid.R;

public class DisplayProfileHelper {

    public static final String PROFILE_AUTO = "auto";
    public static final String PROFILE_PHONE_COMPACT = "phone_compact";
    public static final String PROFILE_PHONE_STANDARD = "phone_standard";
    public static final String PROFILE_TABLET_HD = "tablet_hd";
    public static final String PROFILE_DESKTOP_PC = "desktop_pc";

    public static String resolveEffectiveProfile(Context context, ConfigManager config) {
        String prof = config != null ? config.getDisplayProfile() : PROFILE_AUTO;
        if (!PROFILE_AUTO.equals(prof)) {
            return prof;
        }
        if (context == null) return PROFILE_PHONE_STANDARD;
        Configuration cfg = context.getResources().getConfiguration();
        int swDp = cfg.smallestScreenWidthDp;
        if (swDp >= 840) return PROFILE_DESKTOP_PC;
        if (swDp >= 600) return PROFILE_TABLET_HD;
        if (swDp > 0 && swDp < 360) return PROFILE_PHONE_COMPACT;
        return PROFILE_PHONE_STANDARD;
    }

    public static float getProfileMultiplier(Context context, ConfigManager config) {
        String effective = resolveEffectiveProfile(context, config);
        float base = 1.0f;
        if (PROFILE_PHONE_COMPACT.equals(effective)) base = 0.86f;
        else if (PROFILE_TABLET_HD.equals(effective)) base = 1.12f;
        else if (PROFILE_DESKTOP_PC.equals(effective)) base = 1.22f;

        int userPct = config != null ? config.getDisplayScalePercent() : 100;
        float userScale = Math.max(75, Math.min(140, userPct)) / 100f;
        return base * userScale;
    }

    public static String getProfileDisplayLabel(Context context, String profileKey) {
        if (PROFILE_PHONE_COMPACT.equals(profileKey)) return "Phone Compact (0.86x)";
        if (PROFILE_PHONE_STANDARD.equals(profileKey)) return "Phone Standard (1.0x)";
        if (PROFILE_TABLET_HD.equals(profileKey)) return "Tablet HD (1.12x)";
        if (PROFILE_DESKTOP_PC.equals(profileKey)) return "Desktop PC / External Display (1.22x)";
        return "Auto (" + resolveEffectiveProfile(context, null) + ")";
    }

    public static int getScaledCellWidthPx(Context context, ConfigManager config) {
        int basePx = context.getResources().getDimensionPixelSize(R.dimen.desktop_cell_width);
        return Math.max(64, Math.round(basePx * getProfileMultiplier(context, config)));
    }

    public static int getScaledCellHeightPx(Context context, ConfigManager config) {
        int basePx = context.getResources().getDimensionPixelSize(R.dimen.desktop_cell_height);
        return Math.max(72, Math.round(basePx * getProfileMultiplier(context, config)));
    }

    public static int getScaledIconSizePx(Context context, ConfigManager config) {
        int basePx = ThemeHelper.getDesktopIconSizePx(context, config);
        return Math.max(28, Math.round(basePx * getProfileMultiplier(context, config)));
    }

    public static float getScaledLabelSp(Context context, ConfigManager config) {
        float mul = getProfileMultiplier(context, config);
        return Math.max(9.5f, Math.min(16f, 11.5f * mul));
    }
}
