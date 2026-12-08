package com.justalive.systemkiller;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class StopperActivity extends BaseActivity {

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final List<Proc> all = new ArrayList<>();
    private final List<Proc> visible = new ArrayList<>();

    private ProcAdapter adapter;
    private EditText searchView;
    private TextView statusView;
    private ProgressBar progressView;
    private volatile boolean loading;
    private int loadToken;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_stopper);

        statusView = findViewById(R.id.status);
        progressView = findViewById(R.id.progress);
        ListView listView = findViewById(R.id.list);
        adapter = new ProcAdapter();
        listView.setAdapter(adapter);
        listView.setOnItemClickListener((parent, view, position, id) ->
                confirmStop(visible.get(position)));

        searchView = findViewById(R.id.search);
        searchView.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                applyFilter();
            }
        });

        findViewById(R.id.btn_refresh).setOnClickListener(v -> load());
    }

    @Override
    protected void onResume() {
        super.onResume();
        load();
    }

    @Override
    protected void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }

    private void load() {
        if (loading) {
            return;
        }
        loading = true;
        final int token = ++loadToken;
        progressView.setVisibility(View.VISIBLE);
        statusView.setText(R.string.stopper_loading);

        executor.execute(() -> {
            Shell.Result result = Shell.exec(StopperActivity.this, "ps -A -o PID,USER,NAME 2>&1");
            List<Proc> loaded = new ArrayList<>();
            String error = null;
            if (result.exitCode == Shell.ERR_NOT_RUNNING) {
                error = getString(R.string.shizuku_not_running);
            } else if (result.exitCode == Shell.ERR_NO_PERMISSION) {
                error = getString(R.string.shizuku_no_permission);
            } else if (result.exitCode != 0) {
                error = result.output.trim();
            } else {
                int ownPid = android.os.Process.myPid();
                for (String line : result.output.split("\n")) {
                    line = line.trim();
                    if (line.isEmpty()) {
                        continue;
                    }
                    String[] parts = line.split("\\s+");
                    if (parts.length < 3) {
                        continue;
                    }
                    int pid;
                    try {
                        pid = Integer.parseInt(parts[0]);
                    } catch (NumberFormatException e) {
                        continue;
                    }
                    if (pid == ownPid) {
                        continue;
                    }
                    StringBuilder name = new StringBuilder(parts[2]);
                    for (int i = 3; i < parts.length; i++) {
                        name.append(' ').append(parts[i]);
                    }
                    loaded.add(new Proc(pid, parts[1], name.toString()));
                }
                Collections.sort(loaded, (a, b) -> a.name.compareToIgnoreCase(b.name));
            }
            final List<Proc> loadedFinal = loaded;
            final String errorFinal = error;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || token != loadToken) {
                    return;
                }
                progressView.setVisibility(View.GONE);
                loading = false;
                all.clear();
                if (errorFinal != null) {
                    statusView.setText(getString(R.string.explorer_error, errorFinal));
                } else {
                    all.addAll(loadedFinal);
                    statusView.setText(getString(R.string.stopper_count, all.size()));
                }
                applyFilter();
            });
        });
    }

    private void applyFilter() {
        String query = searchView.getText().toString().trim().toLowerCase(Locale.ROOT);
        visible.clear();
        for (Proc proc : all) {
            if (query.isEmpty()
                    || proc.name.toLowerCase(Locale.ROOT).contains(query)
                    || proc.user.toLowerCase(Locale.ROOT).contains(query)
                    || String.valueOf(proc.pid).contains(query)) {
                visible.add(proc);
            }
        }
        adapter.notifyDataSetChanged();
    }

    private void confirmStop(final Proc proc) {
        new M3Dialog(this)
                .title(getString(R.string.stopper_stop_title))
                .message(getString(R.string.stopper_stop_message, proc.name, proc.pid))
                .negative(getString(R.string.cancel), null)
                .positive(getString(R.string.stop), () -> stop(proc))
                .show();
    }

    private void stop(final Proc proc) {
        executor.execute(() -> {
            Shell.Result result = Shell.exec(StopperActivity.this,
                    "kill -9 " + proc.pid + " 2>&1");
            boolean ok = result.exitCode == 0 && result.output.trim().isEmpty();

            if (!ok) {
                String pkg = proc.name;
                int index = pkg.indexOf(':');
                if (index > 0) {
                    pkg = pkg.substring(0, index);
                }
                if (!pkg.contains("/")) {
                    Shell.Result fallback = Shell.exec(StopperActivity.this,
                            "am force-stop " + quote(pkg) + " 2>&1");
                    if (fallback.exitCode == 0 && fallback.output.trim().isEmpty()) {
                        result = fallback;
                        ok = true;
                    }
                }
            }

            Logs.add(StopperActivity.this, getString(R.string.log_stop, proc.name),
                    ok, ok ? null : result.output.trim());
            final boolean success = ok;
            final Shell.Result finalResult = result;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                String message = success
                        ? getString(R.string.stopper_stopped)
                        : getString(R.string.stopper_stop_failed, finalResult.output.trim());
                Toast.makeText(this, message, Toast.LENGTH_LONG).show();
                loading = false;
                load();
            });
        });
    }

    private static String quote(String value) {
        return "'" + value.replace("'", "'\\''") + "'";
    }

    private static final class Proc {
        final int pid;
        final String user;
        final String name;

        Proc(int pid, String user, String name) {
            this.pid = pid;
            this.user = user;
            this.name = name;
        }
    }

    private final class ProcAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return visible.size();
        }

        @Override
        public Proc getItem(int position) {
            return visible.get(position);
        }

        @Override
        public long getItemId(int position) {
            return visible.get(position).pid;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            Holder holder;
            if (convertView == null) {
                convertView = LayoutInflater.from(StopperActivity.this)
                        .inflate(R.layout.row_process, parent, false);
                holder = new Holder();
                holder.name = convertView.findViewById(R.id.proc_name);
                holder.user = convertView.findViewById(R.id.proc_user);
                holder.pid = convertView.findViewById(R.id.proc_pid);
                convertView.setTag(holder);
            } else {
                holder = (Holder) convertView.getTag();
            }
            Proc proc = visible.get(position);
            holder.name.setText(proc.name);
            holder.user.setText(proc.user);
            holder.pid.setText("PID " + proc.pid);
            return convertView;
        }
    }

    private static final class Holder {
        TextView name;
        TextView user;
        TextView pid;
    }
}
