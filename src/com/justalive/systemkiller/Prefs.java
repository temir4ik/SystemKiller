package com.justalive.systemkiller;

import android.content.Context;
import android.content.SharedPreferences;

public final class Prefs {
    private static final String NAME = "systemkiller";

    public static final String KEY_LANGUAGE = "language";
    public static final String KEY_MODE = "mode";
    public static final String KEY_THEME = "theme";
    public static final String KEY_FIRST_LAUNCH = "first_launch";

    public static final String LANG_SYSTEM = "system";
    public static final String MODE_SHIZUKU = "shizuku";
    public static final String MODE_ROOT = "root";
    public static final String THEME_SYSTEM = "system";
    public static final String THEME_LIGHT = "light";
    public static final String THEME_DARK = "dark";

    private Prefs() {
    }

    public static SharedPreferences get(Context context) {
        return context.getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    public static String getLanguage(Context context) {
        return get(context).getString(KEY_LANGUAGE, LANG_SYSTEM);
    }

    public static void setLanguage(Context context, String value) {
        get(context).edit().putString(KEY_LANGUAGE, value).apply();
    }

    public static String getMode(Context context) {
        return get(context).getString(KEY_MODE, MODE_SHIZUKU);
    }

    public static void setMode(Context context, String value) {
        get(context).edit().putString(KEY_MODE, value).apply();
    }

    public static String getTheme(Context context) {
        return get(context).getString(KEY_THEME, THEME_SYSTEM);
    }

    public static void setTheme(Context context, String value) {
        get(context).edit().putString(KEY_THEME, value).apply();
    }

    public static boolean isFirstLaunch(Context context) {
        return get(context).getBoolean(KEY_FIRST_LAUNCH, true);
    }

    public static void setFirstLaunchDone(Context context) {
        get(context).edit().putBoolean(KEY_FIRST_LAUNCH, false).apply();
    }
}
