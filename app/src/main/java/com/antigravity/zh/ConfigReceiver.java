package com.antigravity.zh;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;

/**
 * 供 Hook 进程（Antigravity）通过有序广播读取模块设置。
 * 不用 ContentProvider（Android 11+ 包可见性会让宿主查不到模块 Provider），
 * 也不用 XSharedPreferences（LSPosed 2.x 已弃用且 SELinux 兼容性不稳定）。
 */
public class ConfigReceiver extends BroadcastReceiver {
    static final String ACTION = "com.antigravity.zh.QUERY_PREFS";
    static final String EXTRA_ENABLED = "translate_enabled";
    static final String EXTRA_ONLY_SUPPORTED = "only_supported";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || !ACTION.equals(intent.getAction())) return;
        try {
            SharedPreferences sp = context.getSharedPreferences(
                    SettingsActivity.PREFS_NAME, Context.MODE_PRIVATE);
            Bundle b = new Bundle();
            b.putBoolean(EXTRA_ENABLED, sp.getBoolean(SettingsActivity.KEY_ENABLED, true));
            b.putBoolean(EXTRA_ONLY_SUPPORTED, sp.getBoolean(SettingsActivity.KEY_ONLY_SUPPORTED, false));
            setResultCode(Activity.RESULT_OK);
            setResultExtras(b);
        } catch (Throwable ignored) {
        }
    }
}
