package com.alfadesk.artdroid.utils;

import android.content.Context;
import android.graphics.Bitmap;
import android.widget.ImageView;

import androidx.appcompat.app.AppCompatDelegate;

import com.alfadesk.artdroid.R;

public class ThemeHelper {

    public static void applyNightMode(ConfigManager cfg) {
        int mode = cfg.getThemeMode();
        if (mode == 1) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
        } else if (mode == 2) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
        } else {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
        }
    }

    public static void applyWallpaper(Context context, ImageView ivWallpaper, ConfigManager cfg) {
        if (ivWallpaper == null) return;
        String uri = cfg.getWallpaperUri();
        if (uri != null && !uri.isEmpty()) {
            Bitmap bmp = IconCache.loadBitmapFromUri(context, uri, 1280);
            if (bmp != null) {
                ivWallpaper.setImageBitmap(bmp);
                return;
            }
        }
        String key = cfg.getWallpaperKey();
        if ("midnight".equals(key)) {
            ivWallpaper.setImageResource(R.drawable.bg_wallpaper_midnight);
        } else if ("sunrise".equals(key)) {
            ivWallpaper.setImageResource(R.drawable.bg_wallpaper_sunrise);
        } else if ("emerald".equals(key)) {
            ivWallpaper.setImageResource(R.drawable.bg_wallpaper_emerald);
        } else {
            ivWallpaper.setImageResource(R.drawable.bg_wallpaper_bloom);
        }
    }

    public static int getDesktopIconSizePx(Context context, ConfigManager cfg) {
        int mode = cfg.getIconSizeMode();
        int resId = R.dimen.desktop_icon_size_medium;
        if (mode == 0) resId = R.dimen.desktop_icon_size_small;
        else if (mode == 2) resId = R.dimen.desktop_icon_size_large;
        return context.getResources().getDimensionPixelSize(resId);
    }
}
