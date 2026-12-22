package com.antigravity.zh;

import android.app.Application;
import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.LocaleList;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.InputStream;
import java.net.URL;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.IXposedHookZygoteInit;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * Antigravity 简体中文 Xposed 模块。
 *
 * 译文数据不在源码中内嵌，而是随模块 APK 以 assets/translations.bin.gz 发布，
 * 由 tools/build_translations.py 从 tools/translations.tsv 生成。
 * 二进制格式（大端）：int 条数，随后每条 int 资源ID + unsigned short 字节长度 + UTF-8 文本。
 */
public class MainHook implements IXposedHookLoadPackage, IXposedHookZygoteInit {
    private static final String TAG = "AntigravityZh";
    private static final String TARGET_PACKAGE = "com.google.android.apps.antigravity";
    private static final String ASSET_PATH = "assets/translations.bin.gz";

    private static volatile String modulePath;
    private static volatile Map<Integer, String> ZH;
    private static final Object LOCK = new Object();
    private static boolean versionChecked = false;

    @Override
    public void initZygote(StartupParam startupParam) {
        // LSPosed/Xposed 在 zygote 阶段给出模块 APK 路径，这是定位自身 assets 的可靠方式。
        if (startupParam != null) modulePath = startupParam.modulePath;
    }

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) throws Throwable {
        if (!TARGET_PACKAGE.equals(lpparam.packageName)) return;
        try {
            Map<Integer, String> map = getTranslations();
            hook(lpparam.classLoader);
            hookVersionCheck(lpparam.classLoader);
            XposedBridge.log(TAG + ": hooks installed, entries=" + map.size());
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": failed to install hooks");
            XposedBridge.log(t);
        }
    }

    private static void hookVersionCheck(ClassLoader classLoader) {
        try {
            XposedHelpers.findAndHookMethod(Application.class, "onCreate", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (versionChecked) return;
                    versionChecked = true;
                    try {
                        Context ctx = (Context) param.thisObject;
                        TargetCompat.Info info = TargetCompat.check(ctx);
                        if (info.state == TargetCompat.STATE_SUPPORTED) {
                            XposedBridge.log(TAG + ": target version supported: "
                                    + info.installedVersionName + " (" + info.installedVersionCode + ")");
                        } else if (info.state == TargetCompat.STATE_UNSUPPORTED) {
                            XposedBridge.log(TAG + ": WARNING target version unsupported: installed="
                                    + info.installedVersionName + " (" + info.installedVersionCode
                                    + "), supported=" + info.supportedVersionName
                                    + " (" + info.supportedVersionCode + ")");
                        }
                    } catch (Throwable ignored) {
                    }
                }
            });
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": version check hook failed: " + t);
        }
    }

    private static String resolveModulePath() {
        String path = modulePath;
        if (path != null && new File(path).isFile()) return path;
        // 回退：从本类的 CodeSource 定位模块 APK。
        try {
            URL url = MainHook.class.getProtectionDomain().getCodeSource().getLocation();
            if (url != null) {
                String p = new File(url.toURI()).getAbsolutePath();
                if (new File(p).isFile()) return p;
            }
        } catch (Throwable ignored) {
        }
        return path;
    }

    private static Map<Integer, String> getTranslations() throws Exception {
        Map<Integer, String> m = ZH;
        if (m != null) return m;
        synchronized (LOCK) {
            m = ZH;
            if (m != null) return m;
            String apk = resolveModulePath();
            if (apk == null) throw new IllegalStateException("module APK path unknown");
            byte[] gz;
            ZipFile zip = new ZipFile(apk);
            try {
                ZipEntry entry = zip.getEntry(ASSET_PATH);
                if (entry == null) throw new IllegalStateException("missing " + ASSET_PATH);
                InputStream in = zip.getInputStream(entry);
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                in.close();
                gz = out.toByteArray();
            } finally {
                zip.close();
            }
            ByteArrayOutputStream raw = new ByteArrayOutputStream();
            InputStream in = new GZIPInputStream(new ByteArrayInputStream(gz));
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) raw.write(buf, 0, n);
            in.close();
            DataInputStream dis = new DataInputStream(new ByteArrayInputStream(raw.toByteArray()));
            int count = dis.readInt();
            HashMap<Integer, String> map = new HashMap<>(count * 2);
            for (int i = 0; i < count; i++) {
                int id = dis.readInt();
                int len = dis.readUnsignedShort();
                byte[] str = new byte[len];
                dis.readFully(str);
                map.put(id, new String(str, "UTF-8"));
            }
            dis.close();
            ZH = map;
            return map;
        }
    }

    private static String lookup(int id) {
        Map<Integer, String> m = ZH;
        return m == null ? null : m.get(id);
    }

    private static String formatSafely(Resources res, String pattern, Object[] args) {
        if (args == null) return pattern;
        try {
            Locale locale = Locale.SIMPLIFIED_CHINESE;
            if (res != null) {
                Configuration cfg = res.getConfiguration();
                if (cfg != null) {
                    LocaleList list = cfg.getLocales();
                    if (list != null && !list.isEmpty()) locale = list.get(0);
                }
            }
            return String.format(locale, pattern, args);
        } catch (Throwable t) {
            return null;
        }
    }

    private static void hook(ClassLoader classLoader) {
        XposedHelpers.findAndHookMethod(Resources.class, "getString", int.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                String v = lookup((Integer) param.args[0]);
                if (v != null) param.setResult(v);
            }
        });

        XposedHelpers.findAndHookMethod(Resources.class, "getString", int.class, Object[].class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                String pat = lookup((Integer) param.args[0]);
                if (pat != null) {
                    String out = formatSafely((Resources) param.thisObject, pat, (Object[]) param.args[1]);
                    if (out != null) param.setResult(out);
                }
            }
        });

        XposedHelpers.findAndHookMethod(Resources.class, "getText", int.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                String v = lookup((Integer) param.args[0]);
                if (v != null) param.setResult(v);
            }
        });

        XposedHelpers.findAndHookMethod(Resources.class, "getText", int.class, CharSequence.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                String v = lookup((Integer) param.args[0]);
                if (v != null) param.setResult(v);
            }
        });

        XposedHelpers.findAndHookMethod(Resources.class, "getQuantityText", int.class, int.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                String v = lookup((Integer) param.args[0]);
                if (v != null) param.setResult(v);
            }
        });

        XposedHelpers.findAndHookMethod(Resources.class, "getQuantityString", int.class, int.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                String v = lookup((Integer) param.args[0]);
                if (v != null) param.setResult(v);
            }
        });

        XposedHelpers.findAndHookMethod(Resources.class, "getQuantityString", int.class, int.class, Object[].class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                String pat = lookup((Integer) param.args[0]);
                if (pat != null) {
                    String out = formatSafely((Resources) param.thisObject, pat, (Object[]) param.args[2]);
                    if (out != null) param.setResult(out);
                }
            }
        });
    }
}
