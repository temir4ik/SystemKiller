package com.justalive.systemkiller;

import android.content.Context;
import android.content.res.Configuration;

import java.util.Locale;

public final class LocaleHelper {
    private LocaleHelper() {
    }

    public static Context wrap(Context base) {
        String language = Prefs.getLanguage(base);
        if (Prefs.LANG_SYSTEM.equals(language) || language.isEmpty()) {
            return base;
        }
        Locale locale = new Locale(language);
        Locale.setDefault(locale);
        Configuration configuration = new Configuration(base.getResources().getConfiguration());
        configuration.setLocale(locale);
        return base.createConfigurationContext(configuration);
    }
}
