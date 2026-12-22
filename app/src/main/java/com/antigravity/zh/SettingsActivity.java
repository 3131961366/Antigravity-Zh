package com.antigravity.zh;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

public class SettingsActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);
        Ui.applySystemBars(this);

        View root = findViewById(R.id.root);
        root.setBackgroundColor(Ui.pageBg(this));

        TextView btnBack = findViewById(R.id.btn_back);
        TextView title = findViewById(R.id.tv_title);
        TextView sectionAbout = findViewById(R.id.label_section_about);
        View cardAbout = findViewById(R.id.card_about);
        View rowAbout = findViewById(R.id.row_about);
        TextView aboutTitle = findViewById(R.id.tv_about_title);
        TextView aboutSub = findViewById(R.id.tv_about_sub);
        TextView aboutChevron = findViewById(R.id.tv_about_chevron);
        View dividerAbout = findViewById(R.id.divider_about);
        TextView scopeTitle = findViewById(R.id.tv_scope_title);
        TextView scopeSub = findViewById(R.id.tv_scope_sub);
        TextView sectionTranslate = findViewById(R.id.label_section_translate);
        View cardTranslate = findViewById(R.id.card_translate);
        TextView countTitle = findViewById(R.id.tv_count_title);
        TextView countSub = findViewById(R.id.tv_count_sub);
        View dividerTranslate = findViewById(R.id.divider_translate);
        TextView modeTitle = findViewById(R.id.tv_mode_title);
        TextView modeSub = findViewById(R.id.tv_mode_sub);
        TextView footer = findViewById(R.id.tv_settings_footer);

        Ui.color(btnBack, Ui.textPrimary(this));
        Ui.color(title, Ui.textPrimary(this));
        Ui.color(sectionAbout, Ui.textSecondary(this));
        cardAbout.setBackground(Ui.card(this));
        Ui.color(aboutTitle, Ui.textPrimary(this));
        Ui.color(aboutSub, Ui.textSecondary(this));
        Ui.color(aboutChevron, Ui.textSecondary(this));
        dividerAbout.setBackgroundColor(Ui.divider(this));
        Ui.color(scopeTitle, Ui.textPrimary(this));
        Ui.color(scopeSub, Ui.textSecondary(this));
        Ui.color(sectionTranslate, Ui.textSecondary(this));
        cardTranslate.setBackground(Ui.card(this));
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
    }
}
