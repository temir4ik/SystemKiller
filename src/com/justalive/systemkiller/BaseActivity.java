package com.justalive.systemkiller;

import android.app.Activity;
import android.content.Context;
import android.content.res.Configuration;
import android.os.Bundle;

public abstract class BaseActivity extends Activity {
    private String appliedLanguage;
    private String appliedTheme;
    private boolean darkTheme;

    @Override
    protected void attachBaseContext(Context newBase) {
        appliedLanguage = Prefs.getLanguage(newBase);
        appliedTheme = Prefs.getTheme(newBase);
        darkTheme = isDark(newBase, appliedTheme);
        Context context = LocaleHelper.wrap(newBase);
        context = ThemeHelper.wrap(context, darkTheme);
        super.attachBaseContext(context);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        setTheme(darkTheme ? R.style.Theme_SystemKiller_Dark : R.style.Theme_SystemKiller_Light);
        super.onCreate(savedInstanceState);
    }

    @Override
    protected void onResume() {
        super.onResume();
        String currentLanguage = Prefs.getLanguage(this);
        String currentTheme = Prefs.getTheme(this);
        if (!currentLanguage.equals(appliedLanguage) || !currentTheme.equals(appliedTheme)) {
            appliedLanguage = currentLanguage;
            appliedTheme = currentTheme;
            recreate();
        }
    }

    private static boolean isDark(Context context, String theme) {
        if (Prefs.THEME_DARK.equals(theme)) {
            return true;
        }
        if (Prefs.THEME_LIGHT.equals(theme)) {
            return false;
        }
        int mode = context.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK;
        return mode == Configuration.UI_MODE_NIGHT_YES;
    }
}
