package com.justalive.systemkiller;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class FileExplorerActivity extends BaseActivity {

    private static final String EXPORT_DIR = "/storage/emulated/0/Download/SystemKillerExport";

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final List<Entry> entries = new ArrayList<>();

    private FileAdapter adapter;
    private TextView pathView;
    private TextView statusView;
    private ProgressBar progressView;
    private String currentPath = "/";
    private int loadToken;
    private boolean accessDialogShown;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_file_explorer);

        pathView = findViewById(R.id.path);
        statusView = findViewById(R.id.status);
        progressView = findViewById(R.id.progress);

        ListView listView = findViewById(R.id.list);
        adapter = new FileAdapter();
        listView.setAdapter(adapter);
        listView.setOnItemClickListener((parent, view, position, id) ->
                openEntry(entries.get(position)));

        findViewById(R.id.btn_up).setOnClickListener(v -> load(parentOf(currentPath)));
        load(currentPath);
    }

    @Override
    public void onBackPressed() {
        if (!"/".equals(currentPath)) {
            load(parentOf(currentPath));
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }

    private void load(final String path) {
        currentPath = path;
        pathView.setText(path);
        statusView.setText(R.string.explorer_loading);
        progressView.setVisibility(View.VISIBLE);
        final int token = ++loadToken;

        executor.execute(() -> {
            Shell.Result result = Shell.exec(FileExplorerActivity.this,
                    "ls -1Ap " + quote(path) + " 2>&1");
            final List<Entry> loaded = new ArrayList<>();
            String error = null;
            boolean accessError = false;

            if (result.exitCode == Shell.ERR_NOT_RUNNING) {
                error = getString(R.string.shizuku_not_running);
                accessError = true;
            } else if (result.exitCode == Shell.ERR_NO_PERMISSION) {
                error = getString(R.string.shizuku_no_permission);
                accessError = true;
            } else if (result.exitCode != 0) {
                error = describe(result);
            } else {
                for (String line : result.output.split("\n")) {
                    line = line.trim();
                    if (line.isEmpty()) {
                        continue;
                    }
                    boolean dir = line.endsWith("/");
                    String name = line;
                    if (dir) {
                        name = name.substring(0, name.length() - 1);
                    } else if (name.endsWith("@") || name.endsWith("*")
                            || name.endsWith("=") || name.endsWith("|")) {
                        name = name.substring(0, name.length() - 1);
                    }
                    if (name.isEmpty() || ".".equals(name) || "..".equals(name)) {
                        continue;
                    }
                    String full = path.endsWith("/") ? path + name : path + "/" + name;
                    loaded.add(new Entry(name, full, dir));
                }
                Collections.sort(loaded, (a, b) -> {
                    if (a.dir != b.dir) {
                        return a.dir ? -1 : 1;
                    }
                    return a.name.compareToIgnoreCase(b.name);
                });
            }

            final String finalError = error;
            final boolean finalAccessError = accessError;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || token != loadToken) {
                    return;
                }
                progressView.setVisibility(View.GONE);
                entries.clear();
                if (finalError != null) {
                    entries.clear();
                    adapter.notifyDataSetChanged();
                    statusView.setText(getString(R.string.explorer_error, finalError));
                    if (finalAccessError && !accessDialogShown) {
                        accessDialogShown = true;
                        showAccessDialog();
                    }
                } else {
                    entries.addAll(loaded);
                    adapter.notifyDataSetChanged();
                    statusView.setText(loaded.isEmpty()
                            ? getString(R.string.explorer_empty)
                            : getString(R.string.explorer_count, loaded.size()));
                }
            });
        });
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

    private void openEntry(final Entry entry) {
        if (entry.dir) {
            load(entry.path);
            return;
        }
        String[] actions = {
                getString(R.string.open),
                getString(R.string.export),
                getString(R.string.copy_path)
        };
        new M3Dialog(this)
                .title(entry.name)
                .items(actions, which -> {
                    if (which == 0) {
                        preview(entry);
                    } else if (which == 1) {
                        export(entry);
                    } else {
                        copyPath(entry.path);
                    }
                })
                .negative(getString(R.string.cancel), null)
                .show();
    }

    private void preview(final Entry entry) {
        executor.execute(() -> {
            Shell.Result result = Shell.exec(FileExplorerActivity.this,
                    "head -c 200000 " + quote(entry.path) + " 2>&1");
            String text;
            if (result.exitCode == Shell.ERR_NOT_RUNNING) {
                text = getString(R.string.shizuku_not_running);
            } else if (result.exitCode == Shell.ERR_NO_PERMISSION) {
                text = getString(R.string.shizuku_no_permission);
            } else {
                text = result.output;
                if (text.length() >= 200000) {
                    text = text + "\n\n" + getString(R.string.preview_truncated);
                }
                if (result.exitCode != 0) {
                    text = getString(R.string.failed, text.trim());
                }
            }
            final String content = text;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                TextView view = new TextView(this);
                view.setTypeface(Typeface.MONOSPACE);
                view.setTextSize(12);
                view.setTextColor(getColor(R.color.color_on_surface));
                view.setTextIsSelectable(true);
                view.setText(content);
                new M3Dialog(this)
                        .title(entry.name)
                        .content(view)
                        .negative(getString(R.string.close), null)
                        .show();
            });
        });
    }

    private void export(final Entry entry) {
        executor.execute(() -> {
            String target = EXPORT_DIR + "/" + entry.name;
            String command = "{ mkdir -p " + quote(EXPORT_DIR)
                    + " && t=" + quote(target)
                    + "; if [ -e \"$t\" ]; then t=\"$t.$(date +%s)\"; fi"
                    + "; cp -r " + quote(entry.path) + " \"$t\" && echo \"$t\"; } 2>&1";
            Shell.Result result = Shell.exec(FileExplorerActivity.this, command);
            final boolean ok = result.exitCode == 0;
            Logs.add(FileExplorerActivity.this, getString(R.string.log_export_file, entry.name),
                    ok, ok ? null : describe(result));
            String output = result.output.trim();
            String last = output.contains("\n")
                    ? output.substring(output.lastIndexOf('\n') + 1)
                    : output;
            final String message = ok
                    ? getString(R.string.exported, last)
                    : getString(R.string.export_failed, describe(result));
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                Toast.makeText(this, message, Toast.LENGTH_LONG).show();
            });
        });
    }

    private void copyPath(String path) {
        ClipboardManager clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (clipboard != null) {
            clipboard.setPrimaryClip(ClipData.newPlainText("path", path));
            Toast.makeText(this, R.string.path_copied, Toast.LENGTH_SHORT).show();
        }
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

    private static String parentOf(String path) {
        if (path == null || "/".equals(path)) {
            return "/";
        }
        String trimmed = path.endsWith("/") ? path.substring(0, path.length() - 1) : path;
        int index = trimmed.lastIndexOf('/');
        return index <= 0 ? "/" : trimmed.substring(0, index);
    }

    private static String quote(String value) {
        return "'" + value.replace("'", "'\\''") + "'";
    }

    private static final class Entry {
        final String name;
        final String path;
        final boolean dir;

        Entry(String name, String path, boolean dir) {
            this.name = name;
            this.path = path;
            this.dir = dir;
        }
    }

    private final class FileAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return entries.size();
        }

        @Override
        public Entry getItem(int position) {
            return entries.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            Holder holder;
            if (convertView == null) {
                convertView = LayoutInflater.from(FileExplorerActivity.this)
                        .inflate(R.layout.row_file, parent, false);
                holder = new Holder();
                holder.icon = convertView.findViewById(R.id.icon);
                holder.name = convertView.findViewById(R.id.name);
                convertView.setTag(holder);
            } else {
                holder = (Holder) convertView.getTag();
            }
            Entry entry = entries.get(position);
            holder.name.setText(entry.name);
            holder.icon.setImageResource(entry.dir ? R.drawable.ic_folder : R.drawable.ic_file);
            return convertView;
        }
    }

    private static final class Holder {
        ImageView icon;
        TextView name;
    }
}
