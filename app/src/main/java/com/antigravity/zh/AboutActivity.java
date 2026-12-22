package com.antigravity.zh;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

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
        cardSource.setBackground(Ui.rounded(Ui.sourceCardBg(this), 20, this));
        Ui.color(sourceTitle, Ui.sourceTitle(this));
        Ui.color(sourceSub, Ui.sourceSub(this));
        sourceIcon.setColorFilter(Ui.sourceTitle(this));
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
