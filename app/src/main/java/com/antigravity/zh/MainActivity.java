package com.antigravity.zh;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private static final String TARGET_PACKAGE = "com.google.android.apps.antigravity";

    private TextView updateBanner;
    private TextView statusView;
    private TextView statusDescView;
    private View statusDot;
    private TextView compatValue;
    private TextView compatWarning;
    private String latestReleaseUrl = UpdateChecker.RELEASES_LATEST_URL;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        Ui.applySystemBars(this);

        View root = findViewById(R.id.root);
        root.setBackgroundColor(Ui.pageBg(this));

        TextView appName = findViewById(R.id.tv_app_name);
        TextView subtitle = findViewById(R.id.tv_subtitle);
        View cardStatus = findViewById(R.id.card_status);
        View dot = findViewById(R.id.dot_status);
        statusView = findViewById(R.id.tv_status);
        TextView badge = findViewById(R.id.tv_badge);
        statusDescView = findViewById(R.id.tv_status_desc);
        statusDot = findViewById(R.id.dot_status);
        TextView status = statusView;
        TextView statusDesc = statusDescView;
        View divider = findViewById(R.id.divider_1);
        TextView labelTranslations = findViewById(R.id.label_translations);
        TextView valueTranslations = findViewById(R.id.value_translations);
        TextView labelTarget = findViewById(R.id.label_target);
        TextView valueTarget = findViewById(R.id.value_target);
        TextView labelVersion = findViewById(R.id.label_version);
        TextView valueVersion = findViewById(R.id.value_version);
        TextView labelCompat = findViewById(R.id.label_compat);
        compatValue = findViewById(R.id.value_compat);
        TextView btnOpen = findViewById(R.id.btn_open_target);
        TextView btnSettings = findViewById(R.id.btn_settings);
        updateBanner = findViewById(R.id.tv_update_banner);
        compatWarning = findViewById(R.id.tv_compat_warning);
        View cardTip = findViewById(R.id.card_tip);
        TextView tipTitle = findViewById(R.id.tv_tip_title);
        TextView tipBody = findViewById(R.id.tv_tip_body);
        TextView footer = findViewById(R.id.tv_footer);

        Ui.color(appName, Ui.textPrimary(this));
        Ui.color(subtitle, Ui.textSecondary(this));
        cardStatus.setBackground(Ui.card(this));
        dot.setBackground(Ui.circle(Ui.green(this)));
        Ui.color(status, Ui.textPrimary(this));
        badge.setBackground(Ui.pill(this, Ui.greenBg(this)));
        Ui.color(badge, Ui.greenText(this));
        Ui.color(statusDesc, Ui.textSecondary(this));
        divider.setBackgroundColor(Ui.divider(this));
        Ui.color(labelTranslations, Ui.textSecondary(this));
        Ui.color(valueTranslations, Ui.textPrimary(this));
        Ui.color(labelTarget, Ui.textSecondary(this));
        Ui.color(valueTarget, Ui.textPrimary(this));
        Ui.color(labelVersion, Ui.textSecondary(this));
        Ui.color(valueVersion, Ui.textPrimary(this));
        Ui.color(labelCompat, Ui.textSecondary(this));

        valueVersion.setText("v" + versionName());

        btnOpen.setBackground(Ui.rounded(Ui.accent(this), 16, this));
        Ui.color(btnOpen, Ui.onAccent(this));
        btnSettings.setBackground(Ui.outlinedCard(this));
        Ui.color(btnSettings, Ui.accent(this));
        updateBanner.setBackground(Ui.pill(this, Ui.greenBg(this)));
        Ui.color(updateBanner, Ui.greenText(this));
        updateBanner.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openReleasePage(latestReleaseUrl);
            }
        });
        compatWarning.setBackground(Ui.pill(this, Ui.warnBg(this)));
        Ui.color(compatWarning, Ui.warnText(this));
        cardTip.setBackground(Ui.card(this));
        Ui.color(tipTitle, Ui.textPrimary(this));
        Ui.color(tipBody, Ui.textSecondary(this));
        Ui.color(footer, Ui.textSecondary(this));

        btnOpen.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent launch = resolveTargetIntent();
                if (launch == null) {
                    Toast.makeText(MainActivity.this, R.string.toast_target_missing, Toast.LENGTH_SHORT).show();
                } else {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    try {
                        startActivity(launch);
                    } catch (Exception e) {
                        Toast.makeText(MainActivity.this, R.string.toast_target_missing, Toast.LENGTH_SHORT).show();
                    }
                }
            }
        });

        btnSettings.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, SettingsActivity.class));
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStatus();
        refreshCompat();
        checkUpdateSilently();
    }

    private void refreshStatus() {
        if (statusView == null) return;
        boolean enabled = true;
        boolean onlySupported = false;
        try {
            SharedPreferences sp = getSharedPreferences(SettingsActivity.PREFS_NAME, MODE_PRIVATE);
            enabled = sp.getBoolean(SettingsActivity.KEY_ENABLED, true);
            onlySupported = sp.getBoolean(SettingsActivity.KEY_ONLY_SUPPORTED, false);
        } catch (Throwable ignored) {
        }
        TargetCompat.Info info = TargetCompat.check(this);
        if (!enabled) {
            statusView.setText(R.string.status_disabled);
            if (statusDescView != null) statusDescView.setText(R.string.status_disabled_desc);
            if (statusDot != null) statusDot.setBackground(Ui.circle(Ui.textSecondary(this)));
        } else if (onlySupported && info.state == TargetCompat.STATE_UNSUPPORTED) {
            statusView.setText(R.string.status_paused);
            if (statusDescView != null) statusDescView.setText(R.string.status_paused_desc);
            if (statusDot != null) statusDot.setBackground(Ui.circle(Ui.warnText(this)));
        } else {
            statusView.setText(R.string.status_ready);
            if (statusDescView != null) statusDescView.setText(R.string.status_desc);
            if (statusDot != null) statusDot.setBackground(Ui.circle(Ui.green(this)));
        }
    }

    private void refreshCompat() {
        TargetCompat.Info info = TargetCompat.check(this);
        if (compatValue != null) {
            if (info.state == TargetCompat.STATE_SUPPORTED) {
                compatValue.setText(R.string.value_compat_supported);
                compatValue.setTextColor(Ui.greenText(this));
            } else if (info.state == TargetCompat.STATE_UNSUPPORTED) {
                compatValue.setText(R.string.value_compat_unsupported);
                compatValue.setTextColor(Ui.redText(this));
            } else {
                compatValue.setText(R.string.value_compat_not_installed);
                compatValue.setTextColor(Ui.textSecondary(this));
            }
        }
        if (compatWarning != null) {
            if (info.state == TargetCompat.STATE_UNSUPPORTED) {
                compatWarning.setText(getString(R.string.compat_warning_body,
                        info.installedVersionName, info.supportedVersionName));
                compatWarning.setVisibility(View.VISIBLE);
            } else {
                compatWarning.setVisibility(View.GONE);
            }
        }
    }

    private void checkUpdateSilently() {
        UpdateChecker.check(this, new UpdateChecker.Callback() {
            @Override
            public void onResult(UpdateChecker.Result result) {
                if (isFinishing() || updateBanner == null) return;
                if (result.ok && result.hasUpdate) {
                    latestReleaseUrl = result.releaseUrl;
                    updateBanner.setText(getString(R.string.banner_update_available,
                            "v" + result.latestVersion));
                    updateBanner.setVisibility(View.VISIBLE);
                } else {
                    updateBanner.setVisibility(View.GONE);
                }
            }
        });
    }

    private void openReleasePage(String url) {
        try {
            Intent view = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            view.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(view);
        } catch (Throwable t) {
            Toast.makeText(this, R.string.toast_no_browser, Toast.LENGTH_SHORT).show();
        }
    }

    private Intent resolveTargetIntent() {
        // 优先用系统解析到的启动入口（Manifest 已声明 <queries>）
        Intent launch = getPackageManager().getLaunchIntentForPackage(TARGET_PACKAGE);
        if (launch != null) return launch;
        // 回退：显式组件启动（不依赖包可见性查询）
        launch = new Intent();
        launch.setClassName(TARGET_PACKAGE, TARGET_PACKAGE + ".mobile.MobileMainActivity");
        if (getPackageManager().resolveActivity(launch, 0) != null) return launch;
        return null;
    }

    private String versionName() {
        try {
            PackageInfo info = getPackageManager().getPackageInfo(getPackageName(), 0);
            return info.versionName == null ? "1.0" : info.versionName;
        } catch (Exception e) {
            return "1.0";
        }
    }
}
