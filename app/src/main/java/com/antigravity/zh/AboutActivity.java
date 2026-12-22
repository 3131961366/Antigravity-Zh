package com.antigravity.zh;

import android.app.Activity;
import android.content.pm.PackageInfo;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

public class AboutActivity extends Activity {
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
        Ui.color(footer, Ui.textSecondary(this));

        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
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
