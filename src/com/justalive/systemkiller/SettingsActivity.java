package com.justalive.systemkiller;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import rikka.shizuku.Shizuku;

public final class SettingsActivity extends BaseActivity {

    private static final int REQUEST_CODE = 1001;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private TextView accessStatus;
    private Button requestButton;
    private Button rootButton;

    private final Shizuku.OnRequestPermissionResultListener permissionListener =
            (requestCode, grantResult) -> updateStatus();
    private final Shizuku.OnBinderReceivedListener binderListener = this::updateStatus;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        accessStatus = findViewById(R.id.access_status);
        requestButton = findViewById(R.id.btn_request);
        rootButton = findViewById(R.id.btn_check_root);

        RadioGroup languageGroup = findViewById(R.id.language_group);
        String language = Prefs.getLanguage(this);
        languageGroup.check(Prefs.LANG_SYSTEM.equals(language) ? R.id.language_system
                : "en".equals(language) ? R.id.language_english : R.id.language_russian);
        languageGroup.setOnCheckedChangeListener((group, checkedId) -> {
            String value = checkedId == R.id.language_system ? Prefs.LANG_SYSTEM
                    : checkedId == R.id.language_english ? "en" : "ru";
            if (!value.equals(Prefs.getLanguage(this))) {
                Prefs.setLanguage(this, value);
                recreate();
            }
        });

        RadioGroup modeGroup = findViewById(R.id.mode_group);
        modeGroup.check(Prefs.MODE_ROOT.equals(Prefs.getMode(this)) ? R.id.mode_root : R.id.mode_shizuku);
        modeGroup.setOnCheckedChangeListener((group, checkedId) -> {
            Prefs.setMode(this, checkedId == R.id.mode_root ? Prefs.MODE_ROOT : Prefs.MODE_SHIZUKU);
            updateStatus();
        });

        RadioGroup themeGroup = findViewById(R.id.theme_group);
        String theme = Prefs.getTheme(this);
        themeGroup.check(Prefs.THEME_DARK.equals(theme) ? R.id.theme_dark
                : Prefs.THEME_LIGHT.equals(theme) ? R.id.theme_light : R.id.theme_system);
        themeGroup.setOnCheckedChangeListener((group, checkedId) -> {
            String value = checkedId == R.id.theme_dark ? Prefs.THEME_DARK
                    : checkedId == R.id.theme_light ? Prefs.THEME_LIGHT : Prefs.THEME_SYSTEM;
            if (!value.equals(Prefs.getTheme(this))) {
                Prefs.setTheme(this, value);
                recreate();
            }
        });

        requestButton.setOnClickListener(v -> requestPermission());
        rootButton.setOnClickListener(v -> checkRoot());
    }

    private void requestPermission() {
        if (!Shell.isShizukuAvailable()) {
            Toast.makeText(this, R.string.shizuku_not_running, Toast.LENGTH_SHORT).show();
            return;
        }
        if (Shell.hasShizukuPermission()) {
            Toast.makeText(this, R.string.permission_granted, Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            Shizuku.requestPermission(REQUEST_CODE);
        } catch (Throwable t) {
            Toast.makeText(this, t.toString(), Toast.LENGTH_LONG).show();
        }
    }

    private void checkRoot() {
        rootButton.setEnabled(false);
        executor.execute(() -> {
            boolean granted = Shell.checkRoot();
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                rootButton.setEnabled(true);
                accessStatus.setText(granted ? R.string.root_granted : R.string.root_not_available);
                Toast.makeText(this, granted ? R.string.root_granted : R.string.root_not_available,
                        Toast.LENGTH_SHORT).show();
            });
        });
    }

    private void updateStatus() {
        if (Prefs.MODE_ROOT.equals(Prefs.getMode(this))) {
            requestButton.setVisibility(View.GONE);
            rootButton.setVisibility(View.VISIBLE);
            accessStatus.setText(R.string.status_root);
            return;
        }
        requestButton.setVisibility(View.VISIBLE);
        rootButton.setVisibility(View.GONE);
        if (!Shell.isShizukuAvailable()) {
            accessStatus.setText(R.string.shizuku_not_running);
        } else if (!Shell.hasShizukuPermission()) {
            accessStatus.setText(R.string.shizuku_no_permission);
        } else {
            accessStatus.setText(R.string.permission_granted);
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        try {
            Shizuku.addRequestPermissionResultListener(permissionListener);
            Shizuku.addBinderReceivedListenerSticky(binderListener);
        } catch (Throwable ignored) {
        }
        updateStatus();
    }

    @Override
    protected void onStop() {
        try {
            Shizuku.removeRequestPermissionResultListener(permissionListener);
            Shizuku.removeBinderReceivedListener(binderListener);
        } catch (Throwable ignored) {
        }
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }
}
