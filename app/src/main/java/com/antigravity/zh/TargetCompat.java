package com.antigravity.zh;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Build;

/**
 * 检测模块译文所适配的 Antigravity 版本与当前安装版本是否一致。
 */
final class TargetCompat {
    static final String TARGET_PACKAGE = "com.google.android.apps.antigravity";

    /** 本模块译文抓取时所基于的 Antigravity 版本。 */
    static final long SUPPORTED_VERSION_CODE = 1000000144L;
    static final String SUPPORTED_VERSION_NAME = "2026.12.18.1048586977";

    static final int STATE_NOT_INSTALLED = 0;
    static final int STATE_SUPPORTED = 1;
    static final int STATE_UNSUPPORTED = 2;

    static final class Info {
        int state = STATE_NOT_INSTALLED;
        String installedVersionName = "";
        long installedVersionCode = 0L;
        String supportedVersionName = SUPPORTED_VERSION_NAME;
        long supportedVersionCode = SUPPORTED_VERSION_CODE;
    }

    private TargetCompat() {}

    @SuppressWarnings("deprecation")
    static Info check(Context c) {
        Info info = new Info();
        try {
            PackageManager pm = c.getPackageManager();
            PackageInfo pi = pm.getPackageInfo(TARGET_PACKAGE, 0);
            info.installedVersionName = pi.versionName == null ? "" : pi.versionName;
            if (Build.VERSION.SDK_INT >= 28) {
                info.installedVersionCode = pi.getLongVersionCode();
            } else {
                info.installedVersionCode = pi.versionCode;
            }
            boolean matched = info.installedVersionCode == SUPPORTED_VERSION_CODE
                    || SUPPORTED_VERSION_NAME.equals(info.installedVersionName);
            info.state = matched ? STATE_SUPPORTED : STATE_UNSUPPORTED;
        } catch (Throwable t) {
            info.state = STATE_NOT_INSTALLED;
        }
        return info;
    }
}
