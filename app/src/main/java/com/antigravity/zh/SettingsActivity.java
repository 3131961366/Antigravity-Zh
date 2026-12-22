package com.antigravity.zh;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

public class SettingsActivity extends Activity {
    static final String PREFS_NAME = "settings";
    static final String KEY_ENABLED = "translate_enabled";
    static final String KEY_ONLY_SUPPORTED = "only_supported";

    private TextView updateSub;
    private TextView updateState;
    private String latestReleaseUrl = UpdateChecker.RELEASES_LATEST_URL;
    private boolean checkingUpdate = false;
    private boolean updateAvailable = false;
    private TextView compatSub;
    private TextView translateSwitchSub;
    private Switch translateSwitch;
    private TextView onlySupportedSub;
    private Switch onlySupportedSwitch;
    private TextView missedSub;
    private TextView missedState;
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);
        Ui.applySystemBars(this);

        View root = findViewById(R.id.root);
        root.setBackgroundColor(Ui.pageBg(this));

        TextView btnBack = findViewById(R.id.btn_back);
        TextView title = findViewById(R.id.tv_title);
        TextView sectionUpdate = findViewById(R.id.label_section_update);
        View cardUpdate = findViewById(R.id.card_update);
        View rowUpdate = findViewById(R.id.row_update);
        TextView updateTitle = findViewById(R.id.tv_update_title);
        updateSub = findViewById(R.id.tv_update_sub);
        updateState = findViewById(R.id.tv_update_state);
        TextView sectionAbout = findViewById(R.id.label_section_about);
        View cardAbout = findViewById(R.id.card_about);
        View rowAbout = findViewById(R.id.row_about);
        TextView aboutTitle = findViewById(R.id.tv_about_title);
        TextView aboutSub = findViewById(R.id.tv_about_sub);
        TextView aboutChevron = findViewById(R.id.tv_about_chevron);
        View dividerAbout = findViewById(R.id.divider_about);
        TextView compatTitle = findViewById(R.id.tv_compat_title);
        compatSub = findViewById(R.id.tv_compat_sub);
        View dividerCompat = findViewById(R.id.divider_compat);
        TextView scopeTitle = findViewById(R.id.tv_scope_title);
        TextView scopeSub = findViewById(R.id.tv_scope_sub);
        TextView sectionTranslate = findViewById(R.id.label_section_translate);
        View cardTranslate = findViewById(R.id.card_translate);
        View rowTranslateSwitch = findViewById(R.id.row_translate_switch);
        TextView translateSwitchTitle = findViewById(R.id.tv_translate_switch_title);
        translateSwitchSub = findViewById(R.id.tv_translate_switch_sub);
        translateSwitch = findViewById(R.id.sw_translate_enabled);
        View dividerTranslateSwitch = findViewById(R.id.divider_translate_switch);
        View rowOnlySupported = findViewById(R.id.row_only_supported);
        TextView onlySupportedTitle = findViewById(R.id.tv_only_supported_title);
        onlySupportedSub = findViewById(R.id.tv_only_supported_sub);
        onlySupportedSwitch = findViewById(R.id.sw_only_supported);
        View dividerOnlySupported = findViewById(R.id.divider_only_supported);
        View rowMissed = findViewById(R.id.row_missed);
        TextView missedTitle = findViewById(R.id.tv_missed_title);
        missedSub = findViewById(R.id.tv_missed_sub);
        missedState = findViewById(R.id.tv_missed_state);
        View dividerMissed = findViewById(R.id.divider_missed);
        TextView countTitle = findViewById(R.id.tv_count_title);
        TextView countSub = findViewById(R.id.tv_count_sub);
        View dividerTranslate = findViewById(R.id.divider_translate);
        TextView modeTitle = findViewById(R.id.tv_mode_title);
        TextView modeSub = findViewById(R.id.tv_mode_sub);
        TextView footer = findViewById(R.id.tv_settings_footer);

        Ui.color(btnBack, Ui.textPrimary(this));
        Ui.color(title, Ui.textPrimary(this));
        Ui.color(sectionUpdate, Ui.textSecondary(this));
        cardUpdate.setBackground(Ui.card(this));
        Ui.color(updateTitle, Ui.textPrimary(this));
        Ui.color(updateSub, Ui.textSecondary(this));
        Ui.color(updateState, Ui.accent(this));
        Ui.color(sectionAbout, Ui.textSecondary(this));
        cardAbout.setBackground(Ui.card(this));
        Ui.color(aboutTitle, Ui.textPrimary(this));
        Ui.color(aboutSub, Ui.textSecondary(this));
        Ui.color(aboutChevron, Ui.textSecondary(this));
        dividerAbout.setBackgroundColor(Ui.divider(this));
        Ui.color(compatTitle, Ui.textPrimary(this));
        dividerCompat.setBackgroundColor(Ui.divider(this));
        Ui.color(scopeTitle, Ui.textPrimary(this));
        Ui.color(scopeSub, Ui.textSecondary(this));
        Ui.color(sectionTranslate, Ui.textSecondary(this));
        cardTranslate.setBackground(Ui.card(this));
        Ui.color(translateSwitchTitle, Ui.textPrimary(this));
        Ui.color(translateSwitchSub, Ui.textSecondary(this));
        dividerTranslateSwitch.setBackgroundColor(Ui.divider(this));
        Ui.color(onlySupportedTitle, Ui.textPrimary(this));
        Ui.color(onlySupportedSub, Ui.textSecondary(this));
        tintSwitch(translateSwitch);
        tintSwitch(onlySupportedSwitch);
        dividerOnlySupported.setBackgroundColor(Ui.divider(this));
        Ui.color(missedTitle, Ui.textPrimary(this));
        Ui.color(missedSub, Ui.textSecondary(this));
        Ui.color(missedState, Ui.accent(this));
        dividerMissed.setBackgroundColor(Ui.divider(this));
        Ui.color(countTitle, Ui.textPrimary(this));
        Ui.color(countSub, Ui.textSecondary(this));
        dividerTranslate.setBackgroundColor(Ui.divider(this));
        Ui.color(modeTitle, Ui.textPrimary(this));
        Ui.color(modeSub, Ui.textSecondary(this));
        Ui.color(footer, Ui.textSecondary(this));

        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        rowAbout.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(SettingsActivity.this, AboutActivity.class));
            }
        });
        rowUpdate.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (checkingUpdate) return;
                if (updateAvailable) {
                    openReleasePage();
                } else {
                    checkForUpdate();
                }
            }
        });
        checkForUpdate();
        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        rowTranslateSwitch.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean enabled = prefs.getBoolean(KEY_ENABLED, true);
                prefs.edit().putBoolean(KEY_ENABLED, !enabled).apply();
                makePrefsReadable();
                refreshTranslateSettings();
                Toast.makeText(SettingsActivity.this,
                        enabled ? R.string.toast_translate_off : R.string.toast_translate_on,
                        Toast.LENGTH_SHORT).show();
            }
        });
        rowMissed.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                copyMissedList();
            }
        });
        rowMissed.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                clearMissedList();
                return true;
            }
        });
        rowOnlySupported.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean on = prefs.getBoolean(KEY_ONLY_SUPPORTED, false);
                prefs.edit().putBoolean(KEY_ONLY_SUPPORTED, !on).apply();
                makePrefsReadable();
                refreshTranslateSettings();
            }
        });
        refreshTranslateSettings();
        refreshMissed();
        queryMissedFromTarget();
    }

    private static final String ACTION_QUERY_MISSED = "com.antigravity.zh.QUERY_MISSED";
    private static final String TARGET_PKG = "com.google.android.apps.antigravity";

    private void queryMissedFromTarget() {
        try {
            Intent q = new Intent(ACTION_QUERY_MISSED);
            q.setPackage(TARGET_PKG);
            q.addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES);
            sendOrderedBroadcast(q, null, new BroadcastReceiver() {
                @Override
                public void onReceive(Context context, Intent intent) {
                    try {
                        Bundle b = getResultExtras(false);
                        if (b != null) {
                            java.util.ArrayList<String> names = b.getStringArrayList("names");
                            TargetCompat.Info info = TargetCompat.check(SettingsActivity.this);
                            MissedStore.merge(SettingsActivity.this, names, info.installedVersionName);
                        }
                    } catch (Throwable ignored) {
                    }
                    refreshMissed();
                }
            }, null, 0, null, null);
        } catch (Throwable ignored) {
        }
    }

    private void refreshMissed() {
        if (missedSub == null) return;
        Set<String> names = MissedStore.read(this);
        if (names.isEmpty()) {
            missedSub.setText(R.string.row_missed_sub_none);
            if (missedState != null) {
                missedState.setText(R.string.row_missed_state_none);
                missedState.setTextColor(Ui.textSecondary(this));
            }
            return;
        }
        String ver = MissedStore.targetVersion(this);
        if (ver == null || ver.isEmpty()) {
            missedSub.setText(getString(R.string.row_missed_sub_count, names.size()));
        } else {
            missedSub.setText(getString(R.string.row_missed_sub_count_ver, names.size(), ver));
        }
        if (missedState != null) {
            missedState.setText(getString(R.string.row_missed_state_count, names.size()));
            missedState.setTextColor(Ui.accent(this));
        }
    }

    private void copyMissedList() {
        Set<String> names = MissedStore.read(this);
        if (names.isEmpty()) {
            Toast.makeText(this, R.string.toast_missed_empty, Toast.LENGTH_SHORT).show();
            return;
        }
        ArrayList<String> list = new ArrayList<>(names);
        Collections.sort(list);
        StringBuilder sb = new StringBuilder();
        for (String n : list) sb.append(n).append('\n');
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("AntigravityZh missed", sb.toString().trim()));
            }
            Toast.makeText(this, getString(R.string.toast_missed_copied, list.size()),
                    Toast.LENGTH_SHORT).show();
        } catch (Throwable t) {
            Toast.makeText(this, R.string.toast_missed_empty, Toast.LENGTH_SHORT).show();
        }
    }

    private void clearMissedList() {
        MissedStore.clear(this);
        refreshMissed();
        Toast.makeText(this, R.string.toast_missed_cleared, Toast.LENGTH_SHORT).show();
    }

    /** 让 Hook 进程（Antigravity）能读取模块设置 XML。 */
    private void makePrefsReadable() {
        try {
            String dataDir = getApplicationInfo().dataDir;
            File dir = new File(dataDir, "shared_prefs");
            File f = new File(dir, PREFS_NAME + ".xml");
            new File(dataDir).setExecutable(true, false);
            dir.setExecutable(true, false);
            dir.setReadable(true, false);
            f.setReadable(true, false);
        } catch (Throwable ignored) {
        }
    }

    private void tintSwitch(Switch sw) {
        if (sw == null) return;
        int accent = Ui.accent(this);
        int trackOn = (accent & 0x00FFFFFF) | 0x80000000; // 50% 透明度
        int trackOff = Ui.divider(this);
        int thumbOff = Ui.textSecondary(this);
        int[][] states = new int[][]{
                new int[]{android.R.attr.state_checked},
                new int[]{}
        };
        sw.setThumbTintList(new ColorStateList(states, new int[]{accent, thumbOff}));
        sw.setTrackTintList(new ColorStateList(states, new int[]{trackOn, trackOff}));
    }

    private void refreshTranslateSettings() {
        if (prefs == null) return;
        boolean enabled = prefs.getBoolean(KEY_ENABLED, true);
        boolean onlySupported = prefs.getBoolean(KEY_ONLY_SUPPORTED, false);
        if (translateSwitchSub != null) {
            translateSwitchSub.setText(enabled
                    ? R.string.row_translate_switch_sub_on : R.string.row_translate_switch_sub_off);
        }
        if (translateSwitch != null) {
            translateSwitch.setChecked(enabled);
        }
        if (onlySupportedSub != null) {
            onlySupportedSub.setText(onlySupported
                    ? R.string.row_only_supported_sub_on : R.string.row_only_supported_sub_off);
        }
        if (onlySupportedSwitch != null) {
            onlySupportedSwitch.setChecked(onlySupported);
        }
    }

    private void checkForUpdate() {
        checkingUpdate = true;
        updateAvailable = false;
        if (updateSub != null) updateSub.setText(R.string.row_update_sub_checking);
        if (updateState != null) updateState.setText(R.string.row_update_state_check);
        UpdateChecker.check(this, new UpdateChecker.Callback() {
            @Override
            public void onResult(UpdateChecker.Result result) {
                checkingUpdate = false;
                updateAvailable = result.ok && result.hasUpdate;
                if (isFinishing() || updateSub == null || updateState == null) return;
                if (result.ok) {
                    latestReleaseUrl = result.releaseUrl;
                    if (result.hasUpdate) {
                        updateSub.setText(getString(R.string.row_update_sub_available,
                                "v" + result.latestVersion));
                        updateState.setText(R.string.row_update_state_available);
                    } else {
                        updateSub.setText(R.string.row_update_sub_latest);
                        updateState.setText(R.string.row_update_state_latest);
                    }
                } else {
                    updateSub.setText(R.string.row_update_sub_failed);
                    updateState.setText(R.string.row_update_state_failed);
                }
            }
        });
    }

    private void openReleasePage() {
        try {
            Intent view = new Intent(Intent.ACTION_VIEW, Uri.parse(latestReleaseUrl));
            startActivity(view);
        } catch (Throwable t) {
            Toast.makeText(this, R.string.toast_no_browser, Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshCompat();
        refreshTranslateSettings();
        refreshMissed();
        queryMissedFromTarget();
    }

    private void refreshCompat() {
        if (compatSub == null) return;
        TargetCompat.Info info = TargetCompat.check(this);
        if (info.state == TargetCompat.STATE_SUPPORTED) {
            compatSub.setText(getString(R.string.row_compat_sub_supported,
                    info.installedVersionName));
            compatSub.setTextColor(Ui.textSecondary(this));
        } else if (info.state == TargetCompat.STATE_UNSUPPORTED) {
            compatSub.setText(getString(R.string.row_compat_sub_unsupported,
                    info.installedVersionName, info.supportedVersionName));
            compatSub.setTextColor(Ui.redText(this));
        } else {
            compatSub.setText(R.string.row_compat_sub_not_installed);
            compatSub.setTextColor(Ui.textSecondary(this));
        }
    }
}
