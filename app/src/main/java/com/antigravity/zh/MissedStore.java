package com.antigravity.zh;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

/** 未翻译词条（未命中译文的资源名）的本地存储。 */
final class MissedStore {
    static final String PREFS_NAME = "missed_report";
    static final String KEY_NAMES = "names";
    static final String KEY_TARGET_VERSION = "target_version";
    static final String KEY_TIME = "time";

    private MissedStore() {}

    static Set<String> read(Context c) {
        SharedPreferences sp = c.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        return new HashSet<>(sp.getStringSet(KEY_NAMES, new HashSet<String>()));
    }

    static String targetVersion(Context c) {
        SharedPreferences sp = c.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        String v = sp.getString(KEY_TARGET_VERSION, "");
        return v == null ? "" : v;
    }

    static void merge(Context c, Collection<String> names, String targetVersion) {
        if (names == null || names.isEmpty()) return;
        SharedPreferences sp = c.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        Set<String> merged = new HashSet<>(sp.getStringSet(KEY_NAMES, new HashSet<String>()));
        merged.addAll(names);
        SharedPreferences.Editor ed = sp.edit();
        ed.putStringSet(KEY_NAMES, merged);
        if (targetVersion != null && !targetVersion.isEmpty()) {
            ed.putString(KEY_TARGET_VERSION, targetVersion);
        }
        ed.putLong(KEY_TIME, System.currentTimeMillis());
        ed.apply();
    }

    static void clear(Context c) {
        c.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().apply();
    }
}
