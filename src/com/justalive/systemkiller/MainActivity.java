package com.justalive.systemkiller;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class MainActivity extends BaseActivity {

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private AppAdapter adapter;
    private TextView statusView;
    private ProgressBar progressView;
    private volatile boolean loading;
    private int loadToken;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        adapter = new AppAdapter(this);

        ListView listView = findViewById(R.id.list);
        listView.setAdapter(adapter);
        listView.setOnItemClickListener((parent, view, position, id) -> confirmToggle(adapter.getItem(position)));
        listView.setOnItemLongClickListener((parent, view, position, id) -> {
            showAppActions(adapter.getItem(position));
            return true;
        });

        EditText searchView = findViewById(R.id.search);
        searchView.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                adapter.setQuery(s.toString());
            }
        });

        Spinner filterView = findViewById(R.id.filter);
        ArrayAdapter<CharSequence> filterAdapter = ArrayAdapter.createFromResource(
                this, R.array.filters, R.layout.spinner_item);
        filterAdapter.setDropDownViewResource(R.layout.spinner_dropdown_item);
        filterView.setAdapter(filterAdapter);
        filterView.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                adapter.setFilter(position);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        statusView = findViewById(R.id.status);
        progressView = findViewById(R.id.progress);

        findViewById(R.id.btn_settings).setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, SettingsActivity.class)));
        findViewById(R.id.btn_restore_all).setOnClickListener(v -> restoreAll());
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadApps();
    }

    @Override
    protected void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }

    private void loadApps() {
        if (loading) {
            return;
        }
        loading = true;
        final int token = ++loadToken;
        progressView.setVisibility(View.VISIBLE);
        statusView.setText(R.string.loading);

        executor.execute(() -> {
            List<AppEntry> entries = new ArrayList<>();
            try {
                android.content.pm.PackageManager pm = getPackageManager();
                List<android.content.pm.ApplicationInfo> apps = pm.getInstalledApplications(
                        android.content.pm.PackageManager.MATCH_DISABLED_COMPONENTS);
                for (android.content.pm.ApplicationInfo info : apps) {
                    if (info.packageName.equals(getPackageName())) {
                        continue;
                    }
                    boolean system = (info.flags & (android.content.pm.ApplicationInfo.FLAG_SYSTEM
                            | android.content.pm.ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0;
                    CharSequence label = pm.getApplicationLabel(info);
                    Drawable icon = null;
                    try {
                        icon = pm.getApplicationIcon(info);
                    } catch (Throwable ignored) {
                    }
                    entries.add(new AppEntry(info.packageName,
                            label == null ? info.packageName : label.toString(),
                            system, info.enabled, icon));
                }
            } catch (Throwable ignored) {
            }
            Collections.sort(entries, (a, b) -> a.label.compareToIgnoreCase(b.label));

            Shell.Result result = Shell.exec(MainActivity.this, "pm list packages -d --user 0");
            if (result.exitCode == 0) {
                Set<String> disabled = new HashSet<>();
                for (String line : result.output.split("\n")) {
                    line = line.trim();
                    if (line.startsWith("package:")) {
                        disabled.add(line.substring("package:".length()).trim());
                    }
                }
                for (AppEntry entry : entries) {
                    entry.enabled = !disabled.contains(entry.packageName);
                }
            }

            final List<AppEntry> loaded = entries;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || token != loadToken) {
                    return;
                }
                adapter.setData(loaded);
                progressView.setVisibility(View.GONE);
                loading = false;
                updateStatus(loaded.size());
            });
        });
    }

    private void updateStatus(int count) {
        String text;
        if (Prefs.MODE_ROOT.equals(Prefs.getMode(this))) {
            text = getString(R.string.status_root);
        } else if (!Shell.isShizukuAvailable()) {
            text = getString(R.string.shizuku_not_running);
        } else if (!Shell.hasShizukuPermission()) {
            text = getString(R.string.shizuku_no_permission);
        } else {
            text = getString(R.string.status_shizuku);
        }
        statusView.setText(text + " · " + getString(R.string.apps_count, count));
    }

    private void confirmToggle(AppEntry entry) {
        if (entry == null) {
            return;
        }
        if (Prefs.MODE_SHIZUKU.equals(Prefs.getMode(this))
                && (!Shell.isShizukuAvailable() || !Shell.hasShizukuPermission())) {
            showAccessDialog();
            return;
        }

        final boolean enable = !entry.enabled;
        boolean dangerous = !enable && isDangerous(entry.packageName);
        new M3Dialog(this)
                .title(getString(enable ? R.string.enable_app_title : R.string.disable_app_title,
                        entry.label))
                .message(dangerous
                        ? getString(R.string.danger_message, entry.label)
                        : getString(R.string.toggle_message))
                .negative(getString(R.string.cancel), null)
                .positive(getString(dangerous
                                ? R.string.continue_anyway
                                : (enable ? R.string.enable : R.string.disable)),
                        () -> applyToggle(entry, enable))
                .show();
    }

    private void showAccessDialog() {
        new M3Dialog(this)
                .title(getString(R.string.access_needed_title))
                .message(getString(R.string.access_needed_message))
                .negative(getString(R.string.cancel), null)
                .positive(getString(R.string.open_settings), () ->
                        startActivity(new Intent(this, SettingsActivity.class)))
                .show();
    }

    private void showAppActions(final AppEntry entry) {
        String[] actions = {
                getString(R.string.app_info),
                getString(R.string.export_apk),
                getString(R.string.copy_package)
        };
        new M3Dialog(this)
                .title(entry.label)
                .message(entry.packageName)
                .items(actions, which -> {
                    if (which == 0) {
                        openAppInfo(entry);
                    } else if (which == 1) {
                        exportApk(entry);
                    } else {
                        copyPackage(entry);
                    }
                })
                .negative(getString(R.string.cancel), null)
                .show();
    }

    private void openAppInfo(AppEntry entry) {
        try {
            Intent intent = new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    android.net.Uri.parse("package:" + entry.packageName));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (Throwable t) {
            Toast.makeText(this, t.toString(), Toast.LENGTH_SHORT).show();
        }
    }

    private void copyPackage(AppEntry entry) {
        ClipboardManager clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (clipboard != null) {
            clipboard.setPrimaryClip(ClipData.newPlainText("package", entry.packageName));
            Toast.makeText(this, R.string.package_copied, Toast.LENGTH_SHORT).show();
        }
    }

    private void exportApk(final AppEntry entry) {
        final String target = "/storage/emulated/0/Download/SystemKillerBackup/" + entry.packageName;
        executor.execute(() -> {
            String command = "{ d=" + quote(target)
                    + "; mkdir -p \"$d\" || exit 1; "
                    + "set -- $(pm path " + quote(entry.packageName)
                    + " | sed 's/^package://'); "
                    + "[ $# -gt 0 ] || { echo 'pm path returned nothing'; exit 1; }; "
                    + "for f in \"$@\"; do cp -f \"$f\" \"$d\"/ || exit 1; done; "
                    + "ls \"$d\"; } 2>&1";
            Shell.Result result = Shell.exec(MainActivity.this, command);
            boolean ok = result.exitCode == 0 && result.output.contains(".apk");
            final String targetPath = target;
            final String output = result.output.trim();
            Logs.add(MainActivity.this, getString(R.string.log_export, entry.label),
                    ok, ok ? null : output);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (ok) {
                    Toast.makeText(this, getString(R.string.backup_done, targetPath),
                            Toast.LENGTH_LONG).show();
                } else {
                    new M3Dialog(this)
                            .title(getString(R.string.backup_failed_title))
                            .message(output.isEmpty() ? getString(R.string.no_output) : output)
                            .negative(getString(R.string.close), null)
                            .show();
                }
            });
        });
    }

    private static String quote(String value) {
        return "'" + value.replace("'", "'\\''") + "'";
    }

    private void restoreAll() {
        if (Prefs.MODE_SHIZUKU.equals(Prefs.getMode(this))
                && (!Shell.isShizukuAvailable() || !Shell.hasShizukuPermission())) {
            showAccessDialog();
            return;
        }
        executor.execute(() -> {
            Shell.Result result = Shell.exec(MainActivity.this, "pm list packages -d --user 0");
            int count = 0;
            if (result.exitCode == 0) {
                for (String line : result.output.split("\n")) {
                    if (line.trim().startsWith("package:")) {
                        count++;
                    }
                }
            }
            final int total = count;
            final Shell.Result listResult = result;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (listResult.exitCode != 0) {
                    Toast.makeText(this, getString(R.string.failed, describe(listResult)),
                            Toast.LENGTH_LONG).show();
                    return;
                }
                new M3Dialog(this)
                        .title(getString(R.string.restore_all_title))
                        .message(getString(R.string.restore_all_message, total))
                        .negative(getString(R.string.cancel), null)
                        .positive(getString(R.string.restore_all), this::doRestoreAll)
                        .show();
            });
        });
    }

    private void doRestoreAll() {
        executor.execute(() -> {
            String command = "{ c=0; f=0; "
                    + "for p in $(pm list packages -d --user 0 | sed 's/^package://'); do "
                    + "if pm enable --user 0 \"$p\" >/dev/null 2>&1; then c=$((c+1)); "
                    + "else f=$((f+1)); echo \"FAIL $p\"; fi; done; "
                    + "echo \"ENABLED=$c FAILED=$f\"; } 2>&1";
            Shell.Result result = Shell.exec(MainActivity.this, command);
            int enabled = stat(result.output, "ENABLED");
            int failed = stat(result.output, "FAILED");
            boolean ok = result.exitCode == 0 && failed == 0;
            Logs.add(MainActivity.this, getString(R.string.log_restore_all), ok,
                    ok ? null : result.output.trim());
            final int finalEnabled = enabled;
            final int finalFailed = failed;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (result.exitCode != 0) {
                    Toast.makeText(this, getString(R.string.failed, describe(result)),
                            Toast.LENGTH_LONG).show();
                } else {
                    Toast.makeText(this,
                            getString(R.string.restore_all_done,
                                    Math.max(finalEnabled, 0), Math.max(finalFailed, 0)),
                            Toast.LENGTH_LONG).show();
                }
                loading = false;
                loadApps();
            });
        });
    }

    private static int stat(String output, String key) {
        Matcher matcher = Pattern.compile(key + "=(\\d+)").matcher(output);
        return matcher.find() ? Integer.parseInt(matcher.group(1)) : -1;
    }

    private void applyToggle(AppEntry entry, boolean enable) {        executor.execute(() -> {
            String command = "pm " + (enable ? "enable" : "disable-user") + " --user 0 " + entry.packageName;
            Shell.Result result = Shell.exec(MainActivity.this, command);
            boolean success = isSuccess(result);
            if (!success && enable) {
                result = Shell.exec(MainActivity.this, "pm enable " + entry.packageName);
                success = isSuccess(result);
            }
            final Shell.Result finalResult = result;
            final boolean finalSuccess = success;
            Logs.add(MainActivity.this,
                    getString(enable ? R.string.log_enable : R.string.log_disable, entry.label),
                    finalSuccess,
                    finalSuccess ? null : describe(finalResult));
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (finalSuccess) {
                    entry.enabled = enable;
                    adapter.refresh();
                    Toast.makeText(this, R.string.done, Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(this, getString(R.string.failed, describe(finalResult)),
                            Toast.LENGTH_LONG).show();
                }
            });
        });
    }

    private static boolean isSuccess(Shell.Result result) {
        if (result.exitCode != 0) {
            return false;
        }
        String output = result.output;
        return !output.contains("Error") && !output.contains("Exception") && !output.contains("Failure");
    }

    private String describe(Shell.Result result) {
        if (result.exitCode == Shell.ERR_NOT_RUNNING) {
            return getString(R.string.shizuku_not_running);
        }
        if (result.exitCode == Shell.ERR_NO_PERMISSION) {
            return getString(R.string.shizuku_no_permission);
        }
        String output = result.output.trim();
        return output.isEmpty() ? getString(R.string.no_output) : output;
    }

    private static final String[] DANGEROUS = {
            "android",
            "com.android.systemui",
            "com.android.settings",
            "com.android.phone",
            "com.android.providers.settings",
            "com.android.shell",
            "com.android.packageinstaller",
            "com.google.android.packageinstaller",
            "com.android.server",
            "com.android.launcher",
            "com.android.launcher3",
            "com.google.android.apps.nexuslauncher",
            "com.miui.home",
            "com.google.android.gms",
            "com.google.android.gsf"
    };

    private static boolean isDangerous(String packageName) {
        for (String danger : DANGEROUS) {
            if (packageName.equals(danger) || packageName.startsWith(danger + ".")) {
                return true;
            }
        }
        return false;
    }
}
