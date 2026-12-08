package com.justalive.systemkiller;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class HomeActivity extends BaseActivity {

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private View accessBanner;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_home);

        accessBanner = findViewById(R.id.access_banner);
        findViewById(R.id.btn_banner_ok).setOnClickListener(v ->
                accessBanner.setVisibility(View.GONE));

        findViewById(R.id.tile_apps).setOnClickListener(v ->
                startActivity(new Intent(this, MainActivity.class)));
        findViewById(R.id.tile_terminal).setOnClickListener(v ->
                startActivity(new Intent(this, TerminalActivity.class)));
        findViewById(R.id.tile_explorer).setOnClickListener(v ->
                startActivity(new Intent(this, FileExplorerActivity.class)));
        findViewById(R.id.tile_logs).setOnClickListener(v ->
                startActivity(new Intent(this, LogActivity.class)));
        findViewById(R.id.tile_stopper).setOnClickListener(v ->
                startActivity(new Intent(this, StopperActivity.class)));
        findViewById(R.id.btn_settings).setOnClickListener(v ->
                startActivity(new Intent(this, SettingsActivity.class)));

        if (Prefs.isFirstLaunch(this)) {
            showFirstRunWarning();
        }
        checkAccess();
    }

    @Override
    protected void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }

    private void showFirstRunWarning() {
        new M3Dialog(this)
                .title(getString(R.string.first_run_title))
                .message(getString(R.string.first_run_message))
                .positive(getString(R.string.first_run_ok), () ->
                        Prefs.setFirstLaunchDone(this))
                .show();
    }

    private void checkAccess() {
        if (Shell.isShizukuAvailable() && Shell.hasShizukuPermission()) {
            return;
        }
        executor.execute(() -> {
            boolean root = Shell.checkRoot();
            runOnUiThread(() -> {
                if (!root && !isFinishing() && !isDestroyed()) {
                    accessBanner.setVisibility(View.VISIBLE);
                }
            });
        });
    }
}
