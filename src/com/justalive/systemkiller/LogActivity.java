package com.justalive.systemkiller;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public final class LogActivity extends BaseActivity {

    private final List<Logs.Entry> entries = new ArrayList<>();
    private final SimpleDateFormat timeFormat =
            new SimpleDateFormat("dd.MM.yyyy HH:mm:ss", Locale.getDefault());

    private LogAdapter adapter;
    private ListView listView;
    private TextView emptyView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_logs);

        listView = findViewById(R.id.list);
        emptyView = findViewById(R.id.empty);
        adapter = new LogAdapter();
        listView.setAdapter(adapter);

        findViewById(R.id.btn_clear_logs).setOnClickListener(v -> {
            Logs.clear(this);
            reload();
            Toast.makeText(this, R.string.logs_cleared, Toast.LENGTH_SHORT).show();
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        reload();
    }

    private void reload() {
        entries.clear();
        entries.addAll(Logs.get(this));
        adapter.notifyDataSetChanged();
        boolean empty = entries.isEmpty();
        emptyView.setVisibility(empty ? View.VISIBLE : View.GONE);
        listView.setVisibility(empty ? View.GONE : View.VISIBLE);
    }

    private final class LogAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return entries.size();
        }

        @Override
        public Logs.Entry getItem(int position) {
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
                convertView = LayoutInflater.from(LogActivity.this)
                        .inflate(R.layout.row_log, parent, false);
                holder = new Holder();
                holder.title = convertView.findViewById(R.id.log_title);
                holder.status = convertView.findViewById(R.id.log_status);
                holder.time = convertView.findViewById(R.id.log_time);
                holder.details = convertView.findViewById(R.id.log_details);
                convertView.setTag(holder);
            } else {
                holder = (Holder) convertView.getTag();
            }

            Logs.Entry entry = entries.get(position);
            holder.title.setText(entry.title);
            holder.title.setTextColor(getColor(entry.ok
                    ? R.color.color_on_surface
                    : R.color.color_error));
            holder.status.setText(entry.ok ? R.string.log_status_done : R.string.log_status_error);
            holder.status.setTextColor(getColor(entry.ok
                    ? R.color.color_success
                    : R.color.color_error));
            holder.time.setText(timeFormat.format(new Date(entry.time)));
            if (!entry.ok && !entry.details.isEmpty()) {
                holder.details.setText(entry.details);
                holder.details.setVisibility(View.VISIBLE);
            } else {
                holder.details.setVisibility(View.GONE);
            }
            return convertView;
        }
    }

    private static final class Holder {
        TextView title;
        TextView status;
        TextView time;
        TextView details;
    }
}
