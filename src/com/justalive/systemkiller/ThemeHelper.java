package com.justalive.systemkiller;

import android.content.Context;
import android.content.res.Configuration;

public final class ThemeHelper {
    private ThemeHelper() {
    }

    public static Context wrap(Context base, boolean dark) {
        Configuration configuration = new Configuration(base.getResources().getConfiguration());
        int mode = configuration.uiMode & ~Configuration.UI_MODE_NIGHT_MASK;
        configuration.uiMode = mode | (dark
                ? Configuration.UI_MODE_NIGHT_YES
                : Configuration.UI_MODE_NIGHT_NO);
        return base.createConfigurationContext(configuration);
    }
}
