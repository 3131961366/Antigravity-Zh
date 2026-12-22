package com.antigravity.zh;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.HashSet;
import java.util.Set;

public class AboutActivity extends Activity {
    private static final String GITHUB_URL = "https://github.com/wangyuting8213/Antigravity-Zh";
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_about);
        Ui.applySystemBars(this);

        View root = findViewById(R.id.root);
        root.setBackgroundColor(Ui.pageBg(this));

        TextView btnBack = findViewById(R.id.btn_back);
        TextView title = findViewById(R.id.tv_title);
        TextView appName = findViewById(R.id.tv_about_app_name);
        TextView version = findViewById(R.id.tv_about_version);
        View cardCredits = findViewById(R.id.card_credits);
        TextView creditsTitle = findViewById(R.id.tv_credits_title);
        TextView authorLabel = findViewById(R.id.tv_credit_author_label);
        TextView authorValue = findViewById(R.id.tv_credit_author_value);
        View divider1 = findViewById(R.id.divider_credit_1);
        TextView aiLabel = findViewById(R.id.tv_credit_ai_label);
        TextView aiValue = findViewById(R.id.tv_credit_ai_value);
        View divider2 = findViewById(R.id.divider_credit_2);
        TextView copyrightLabel = findViewById(R.id.tv_credit_copyright_label);
        TextView copyrightValue = findViewById(R.id.tv_credit_copyright_value);
        View cardDesc = findViewById(R.id.card_about_desc);
        TextView descTitle = findViewById(R.id.tv_desc_title);
        TextView descBody = findViewById(R.id.tv_desc_body);
        TextView descPrivacy = findViewById(R.id.tv_desc_privacy);
        View cardSource = findViewById(R.id.card_source);
        TextView sourceTitle = findViewById(R.id.tv_source_title);
        TextView sourceSub = findViewById(R.id.tv_source_sub);
        ImageView sourceIcon = findViewById(R.id.iv_source_icon);
        View cardDiag = findViewById(R.id.card_diag);
        TextView diagTitle = findViewById(R.id.tv_diag_title);
        TextView diagSub = findViewById(R.id.tv_diag_sub);
        TextView footer = findViewById(R.id.tv_about_footer);

        Ui.color(btnBack, Ui.textPrimary(this));
        Ui.color(title, Ui.textPrimary(this));
        Ui.color(appName, Ui.textPrimary(this));
        version.setText(getString(R.string.version_format, versionName()));
        Ui.color(version, Ui.textSecondary(this));
        cardCredits.setBackground(Ui.card(this));
        Ui.color(creditsTitle, Ui.textPrimary(this));
        Ui.color(authorLabel, Ui.textSecondary(this));
        Ui.color(authorValue, Ui.textPrimary(this));
        divider1.setBackgroundColor(Ui.divider(this));
        Ui.color(aiLabel, Ui.textSecondary(this));
        Ui.color(aiValue, Ui.textPrimary(this));
        divider2.setBackgroundColor(Ui.divider(this));
        Ui.color(copyrightLabel, Ui.textSecondary(this));
        Ui.color(copyrightValue, Ui.textPrimary(this));
        cardDesc.setBackground(Ui.card(this));
        Ui.color(descTitle, Ui.textPrimary(this));
        Ui.color(descBody, Ui.textSecondary(this));
        Ui.color(descPrivacy, Ui.textSecondary(this));
        cardSource.setBackground(Ui.card(this));
        Ui.color(sourceTitle, Ui.textPrimary(this));
        Ui.color(sourceSub, Ui.textSecondary(this));
        sourceIcon.setColorFilter(Ui.textSecondary(this));
        cardDiag.setBackground(Ui.card(this));
        Ui.color(diagTitle, Ui.textPrimary(this));
        Ui.color(diagSub, Ui.textSecondary(this));
        Ui.color(footer, Ui.textSecondary(this));

        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        cardSource.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openGithub();
            }
        });
        cardDiag.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                copyDiagnostics();
            }
        });
    }

    private void copyDiagnostics() {
        try {
            StringBuilder sb = new StringBuilder();
            sb.append(getString(R.string.diag_title)).append('\n');
            int code = 0;
            String name = versionName();
            try {
                PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
                code = Build.VERSION.SDK_INT >= 28 ? (int) pi.getLongVersionCode() : pi.versionCode;
            } catch (Throwable ignored) {
            }
            sb.append(getString(R.string.diag_module, name, code)).append('\n');
            TargetCompat.Info info = TargetCompat.check(this);
            if (info.state == TargetCompat.STATE_NOT_INSTALLED) {
                sb.append(getString(R.string.diag_compat_not_installed)).append('\n');
            } else {
                sb.append(getString(R.string.diag_target, info.installedVersionName,
                        info.installedVersionCode)).append('\n');
                if (info.state == TargetCompat.STATE_SUPPORTED) {
                    sb.append(getString(R.string.diag_compat_supported)).append('\n');
                } else {
                    sb.append(getString(R.string.diag_compat_unsupported,
                            info.supportedVersionName)).append('\n');
                }
            }
            String model = (Build.MANUFACTURER + " " + Build.MODEL).trim();
            sb.append(getString(R.string.diag_device, model, Build.VERSION.RELEASE,
                    Build.VERSION.SDK_INT)).append('\n');
            Set<String> missed = MissedStore.read(this);
            sb.append(getString(R.string.diag_missed, missed.size())).append('\n');
            sb.append(getString(R.string.diag_repo, GITHUB_URL));
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("AntigravityZh diag", sb.toString()));
            }
            Toast.makeText(this, R.string.toast_diag_copied, Toast.LENGTH_SHORT).show();
        } catch (Throwable t) {
            Toast.makeText(this, R.string.toast_no_browser, Toast.LENGTH_SHORT).show();
        }
    }

    private void openGithub() {
        try {
            Intent view = new Intent(Intent.ACTION_VIEW, Uri.parse(GITHUB_URL));
            startActivity(view);
        } catch (Throwable t) {
            Toast.makeText(this, R.string.toast_no_browser, Toast.LENGTH_SHORT).show();
        }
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
