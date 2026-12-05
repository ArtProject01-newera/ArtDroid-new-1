package com.alfadesk.artdroid.utils;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

public class LocaleHelper {

    public static final String LANG_SYSTEM = "system";
    public static final String LANG_ENGLISH = "en";
    public static final String LANG_INDONESIAN = "id";

    public static void applyLanguage(ConfigManager config) {
        if (config == null) return;
        String code = config.getLanguageCode();
        if (LANG_ENGLISH.equals(code) || LANG_INDONESIAN.equals(code)) {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(code));
        } else {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList());
        }
    }
}
