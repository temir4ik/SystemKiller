package com.justalive.systemkiller;

import android.graphics.drawable.Drawable;

public final class AppEntry {
    public final String packageName;
    public final String label;
    public final boolean system;
    public boolean enabled;
    public Drawable icon;

    public AppEntry(String packageName, String label, boolean system, boolean enabled, Drawable icon) {
        this.packageName = packageName;
        this.label = label;
        this.system = system;
        this.enabled = enabled;
        this.icon = icon;
    }
}
