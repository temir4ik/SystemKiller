package com.justalive.systemkiller;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class Logs {

    private static final String PREFS = "logs";
    private static final String KEY = "entries";
    private static final int MAX_ENTRIES = 100;
    private static final int MAX_DETAILS = 2000;

    public static final class Entry {
        public final long time;
        public final boolean ok;
        public final String title;
        public final String details;

        Entry(long time, boolean ok, String title, String details) {
            this.time = time;
            this.ok = ok;
            this.title = title;
            this.details = details;
        }
    }

    private Logs() {
    }

    public static synchronized void add(Context context, String title, boolean ok, String details) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        List<Entry> entries = read(prefs);
        String text = details == null ? "" : details;
        if (text.length() > MAX_DETAILS) {
            text = text.substring(0, MAX_DETAILS) + "…";
        }
        entries.add(new Entry(System.currentTimeMillis(), ok, title, text));
        while (entries.size() > MAX_ENTRIES) {
            entries.remove(0);
        }
        write(prefs, entries);
    }

    public static synchronized List<Entry> get(Context context) {
        List<Entry> entries = read(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE));
        Collections.reverse(entries);
        return entries;
    }

    public static synchronized void clear(Context context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply();
    }

    private static List<Entry> read(SharedPreferences prefs) {
        List<Entry> entries = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(prefs.getString(KEY, "[]"));
            for (int i = 0; i < array.length(); i++) {
                JSONObject object = array.optJSONObject(i);
                if (object == null) {
                    continue;
                }
                entries.add(new Entry(
                        object.optLong("t"),
                        object.optBoolean("ok"),
                        object.optString("title"),
                        object.optString("details")));
            }
        } catch (Throwable ignored) {
        }
        return entries;
    }

    private static void write(SharedPreferences prefs, List<Entry> entries) {
        JSONArray array = new JSONArray();
        for (Entry entry : entries) {
            try {
                JSONObject object = new JSONObject();
                object.put("t", entry.time);
                object.put("ok", entry.ok);
                object.put("title", entry.title);
                object.put("details", entry.details);
                array.put(object);
            } catch (Throwable ignored) {
            }
        }
        prefs.edit().putString(KEY, array.toString()).apply();
    }
}
