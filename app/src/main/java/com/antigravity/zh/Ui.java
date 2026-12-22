package com.antigravity.zh;

import android.app.Activity;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.Window;
import android.widget.TextView;

final class Ui {
    private Ui() {}

    static boolean isNight(Context c) {
        int mode = c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return mode == Configuration.UI_MODE_NIGHT_YES;
    }

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    static int pageBg(Context c) {
        return isNight(c) ? Color.parseColor("#0F1115") : Color.parseColor("#F4F5F7");
    }

    static int cardBg(Context c) {
        return isNight(c) ? Color.parseColor("#1B1E24") : Color.parseColor("#FFFFFF");
    }

    static int textPrimary(Context c) {
        return isNight(c) ? Color.parseColor("#F3F4F6") : Color.parseColor("#1F2328");
    }

    static int textSecondary(Context c) {
        return isNight(c) ? Color.parseColor("#9AA1AC") : Color.parseColor("#6B7280");
    }

    static int accent(Context c) {
        return isNight(c) ? Color.parseColor("#8AB4F8") : Color.parseColor("#1A73E8");
    }

    static int onAccent(Context c) {
        return isNight(c) ? Color.parseColor("#0B1220") : Color.parseColor("#FFFFFF");
    }

    static int divider(Context c) {
        return isNight(c) ? Color.parseColor("#2A2F38") : Color.parseColor("#E5E7EB");
    }

    static int green(Context c) {
        return isNight(c) ? Color.parseColor("#81C995") : Color.parseColor("#1E8E3E");
    }

    static int greenBg(Context c) {
        return isNight(c) ? Color.parseColor("#1E3527") : Color.parseColor("#E6F4EA");
    }

    static int greenText(Context c) {
        return isNight(c) ? Color.parseColor("#81C995") : Color.parseColor("#137333");
    }

    static int warnBg(Context c) {
        return isNight(c) ? Color.parseColor("#3A2A12") : Color.parseColor("#FFF4E5");
    }

    static int warnText(Context c) {
        return isNight(c) ? Color.parseColor("#FDD663") : Color.parseColor("#8A5300");
    }

    static int redText(Context c) {
        return isNight(c) ? Color.parseColor("#F28B82") : Color.parseColor("#C5221F");
    }

    static int sourceCardBg(Context c) {
        return isNight(c) ? Color.parseColor("#1E2A44") : Color.parseColor("#E3E8F8");
    }

    static int sourceTitle(Context c) {
        return isNight(c) ? Color.parseColor("#C7D6FF") : Color.parseColor("#3D4C7A");
    }

    static int sourceSub(Context c) {
        return isNight(c) ? Color.parseColor("#9FB2DA") : Color.parseColor("#5F6E8F");
    }

    static GradientDrawable rounded(int color, float radiusDp, Context c) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(c, radiusDp));
        return d;
    }

    static GradientDrawable card(Context c) {
        return rounded(cardBg(c), 20, c);
    }

    static GradientDrawable outlinedCard(Context c) {
        GradientDrawable d = rounded(cardBg(c), 20, c);
        d.setStroke(dp(c, 1), accent(c));
        return d;
    }

    static GradientDrawable pill(Context c, int fill) {
        return rounded(fill, 999, c);
    }

    static GradientDrawable circle(int color) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(color);
        return d;
    }

    @SuppressWarnings("deprecation")
    static void applySystemBars(Activity a) {
        Window w = a.getWindow();
        boolean night = isNight(a);
        w.setStatusBarColor(pageBg(a));
        w.setNavigationBarColor(pageBg(a));
        View decor = w.getDecorView();
        int flags = decor.getSystemUiVisibility();
        if (night) {
            flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        } else {
            flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        decor.setSystemUiVisibility(flags);
    }

    static void t(int viewId, int color) {
        // placeholder (unused)
    }

    static void color(TextView tv, int color) {
        if (tv != null) tv.setTextColor(color);
    }
}
