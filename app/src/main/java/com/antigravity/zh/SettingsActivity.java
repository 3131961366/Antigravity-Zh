package com.antigravity.zh;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

public class SettingsActivity extends Activity {
    private TextView updateSub;
    private TextView updateState;
    private String latestReleaseUrl = UpdateChecker.RELEASES_LATEST_URL;
    private boolean checkingUpdate = false;
    private boolean updateAvailable = false;
    private TextView compatSub;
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
