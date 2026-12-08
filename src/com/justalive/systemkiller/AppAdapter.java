package com.justalive.systemkiller;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.Switch;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class AppAdapter extends BaseAdapter {

    public static final int FILTER_ALL = 0;
    public static final int FILTER_SYSTEM = 1;
    public static final int FILTER_USER = 2;
    public static final int FILTER_DISABLED = 3;

    private final Context context;
    private final LayoutInflater inflater;
    private final List<AppEntry> all = new ArrayList<>();
    private final List<AppEntry> visible = new ArrayList<>();
    private int filter = FILTER_ALL;
    private String query = "";

    public AppAdapter(Context context) {
        this.context = context;
        inflater = LayoutInflater.from(context);
    }

    public void setData(List<AppEntry> data) {
        all.clear();
        all.addAll(data);
        rebuild();
    }

    public void setFilter(int value) {
        filter = value;
        rebuild();
    }

    public void setQuery(String value) {
        query = value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
        rebuild();
    }

    public void refresh() {
        rebuild();
    }

    private void rebuild() {
        visible.clear();
        for (AppEntry entry : all) {
            if (filter == FILTER_SYSTEM && !entry.system) {
                continue;
            }
            if (filter == FILTER_USER && entry.system) {
                continue;
            }
            if (filter == FILTER_DISABLED && entry.enabled) {
                continue;
            }
            if (!query.isEmpty()
                    && !entry.label.toLowerCase(Locale.ROOT).contains(query)
                    && !entry.packageName.toLowerCase(Locale.ROOT).contains(query)) {
                continue;
            }
            visible.add(entry);
        }
        notifyDataSetChanged();
    }

    @Override
    public int getCount() {
        return visible.size();
    }

    @Override
    public AppEntry getItem(int position) {
        return visible.get(position);
    }

    @Override
    public long getItemId(int position) {
        return visible.get(position).packageName.hashCode();
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        Holder holder;
        if (convertView == null) {
            convertView = inflater.inflate(R.layout.row_app, parent, false);
            holder = new Holder();
            holder.icon = convertView.findViewById(R.id.icon);
            holder.label = convertView.findViewById(R.id.label);
            holder.packageName = convertView.findViewById(R.id.package_name);
            holder.state = convertView.findViewById(R.id.state);
            holder.toggle = convertView.findViewById(R.id.toggle);
            convertView.setTag(holder);
        } else {
            holder = (Holder) convertView.getTag();
        }

        AppEntry entry = visible.get(position);
        holder.label.setText(entry.label);
        holder.packageName.setText(entry.packageName);
        holder.state.setText(entry.enabled ? R.string.app_enabled : R.string.app_disabled);
        holder.state.setTextColor(context.getColor(entry.enabled
                ? R.color.color_success
                : R.color.color_error));
        holder.toggle.setChecked(entry.enabled);
        holder.icon.setImageDrawable(entry.icon);
        return convertView;
    }

    private static final class Holder {
        ImageView icon;
        TextView label;
        TextView packageName;
        TextView state;
        Switch toggle;
    }
}
