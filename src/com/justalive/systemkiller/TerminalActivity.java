package com.justalive.systemkiller;

import android.app.AlertDialog;
import android.os.Bundle;import android.text.method.ScrollingMovementMethod;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class TerminalActivity extends BaseActivity {

    private static final String HISTORY_PREFS = "terminal";
    private static final String KEY_HISTORY = "history";
    private static final int MAX_HISTORY = 30;
    private static final int MAX_OUTPUT = 200000;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private TextView outputView;
    private TextView modeView;
    private ScrollView scrollView;
    private EditText inputView;
    private Button runButton;
    private ProgressBar progressView;
    private volatile boolean running;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_terminal);

        outputView = findViewById(R.id.output);
        modeView = findViewById(R.id.mode_line);
        scrollView = findViewById(R.id.output_scroll);
        inputView = findViewById(R.id.command);
        runButton = findViewById(R.id.btn_run);
        progressView = findViewById(R.id.progress);

        outputView.setMovementMethod(new ScrollingMovementMethod());
        outputView.setTextIsSelectable(true);
        append(getString(R.string.terminal_welcome) + "\n");

        runButton.setOnClickListener(v -> runCommand());
        findViewById(R.id.btn_clear).setOnClickListener(v -> outputView.setText(""));
        findViewById(R.id.btn_history).setOnClickListener(v -> showHistory());

        inputView.setOnEditorActionListener((v, actionId, event) -> {
            boolean enter = event != null && event.getAction() == KeyEvent.ACTION_DOWN
                    && event.getKeyCode() == KeyEvent.KEYCODE_ENTER;
            if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_ACTION_SEND || enter) {
                runCommand();
                return true;
            }
            return false;
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        String mode = Prefs.MODE_ROOT.equals(Prefs.getMode(this))
                ? getString(R.string.mode_root)
                : getString(R.string.mode_shizuku);
        modeView.setText(getString(R.string.terminal_mode, mode));
    }

    @Override
    protected void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }

    private void runCommand() {
        if (running) {
            return;
        }
        final String command = inputView.getText().toString().trim();
        if (command.isEmpty()) {
            return;
        }

        running = true;
        runButton.setEnabled(false);
        progressView.setVisibility(View.VISIBLE);
        append("\n$ " + command + "\n");
        saveHistory(command);
        inputView.setText("");

        executor.execute(() -> {
            Shell.Result result = Shell.exec(TerminalActivity.this, command);
            String text;
            if (result.exitCode == Shell.ERR_NOT_RUNNING) {
                text = getString(R.string.shizuku_not_running);
            } else if (result.exitCode == Shell.ERR_NO_PERMISSION) {
                text = getString(R.string.shizuku_no_permission);
            } else {
                text = result.output;
                while (text.endsWith("\n")) {
                    text = text.substring(0, text.length() - 1);
                }
                if (result.exitCode != 0) {
                    text = text + "\n[" + getString(R.string.exit_code, result.exitCode) + "]";
                }
            }
            final String output = text;
            Logs.add(TerminalActivity.this, getString(R.string.log_terminal, command),
                    result.exitCode == 0, result.exitCode == 0 ? null : output);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                append(output + "\n");
                running = false;
                runButton.setEnabled(true);
                progressView.setVisibility(View.GONE);
            });
        });
    }

    private void append(String text) {
        CharSequence current = outputView.getText();
        if (current.length() > MAX_OUTPUT) {
            outputView.setText(current.subSequence(current.length() - MAX_OUTPUT / 2, current.length()));
        }
        outputView.append(text);
        scrollView.post(() -> scrollView.fullScroll(View.FOCUS_DOWN));
    }

    private void saveHistory(String command) {
        List<String> history = loadHistory();
        history.remove(command);
        history.add(0, command);
        while (history.size() > MAX_HISTORY) {
            history.remove(history.size() - 1);
        }
        StringBuilder builder = new StringBuilder();
        for (String item : history) {
            if (builder.length() > 0) {
                builder.append('\n');
            }
            builder.append(item);
        }
        getSharedPreferences(HISTORY_PREFS, MODE_PRIVATE).edit()
                .putString(KEY_HISTORY, builder.toString()).apply();
    }

    private List<String> loadHistory() {
        String raw = getSharedPreferences(HISTORY_PREFS, MODE_PRIVATE)
                .getString(KEY_HISTORY, "");
        List<String> history = new ArrayList<>();
        for (String line : raw.split("\n")) {
            if (!line.trim().isEmpty()) {
                history.add(line);
            }
        }
        return history;
    }

    private void showHistory() {
        final List<String> history = loadHistory();
        if (history.isEmpty()) {
            Toast.makeText(this, R.string.history_empty, Toast.LENGTH_SHORT).show();
            return;
        }
        new M3Dialog(this)
                .title(getString(R.string.history))
                .items(history.toArray(new String[0]), which ->
                        inputView.setText(history.get(which)))
                .negative(getString(R.string.cancel), null)
                .show();
    }
}
