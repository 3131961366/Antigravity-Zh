package com.antigravity.zh;

import android.app.Application;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.Bundle;
import android.content.IntentFilter;
import android.os.Build;
import android.os.LocaleList;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.InputStream;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.LinkedHashSet;
import java.util.Set;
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
 * 二进制格式 v2（大端）：MAGIC、int 条数，随后每条 int 资源ID + u16 名称长度 + 名称 + u16 译文长度 + 译文；
 * 同时兼容 v1（首 int 为条数，仅资源ID + u16 长度 + 译文）。
 *
 * 查找策略：优先按资源名匹配（跨版本兼容，资源 ID 变化仍能命中），
 * 并校验 ID 对应资源名是否一致，避免 ID 复用导致错译；取不到资源名时退回按 ID。
 */
public class MainHook implements IXposedHookLoadPackage, IXposedHookZygoteInit {
    private static final String TAG = "AntigravityZh";
    private static final String TARGET_PACKAGE = "com.google.android.apps.antigravity";
    private static final String ASSET_PATH = "assets/translations.bin.gz";
    private static final int MAGIC_V2 = 0x415A3201;

    private static final String MODULE_PACKAGE = "com.antigravity.zh";
    private static final String ACTION_QUERY_PREFS = "com.antigravity.zh.QUERY_PREFS";
    private static final String EXTRA_ENABLED = "translate_enabled";
    private static final String EXTRA_ONLY_SUPPORTED = "only_supported";
    private static final String ACTION_QUERY_MISSED = "com.antigravity.zh.QUERY_MISSED";

    private static volatile String modulePath;
    private static volatile Map<Integer, Entry> BY_ID;
    private static volatile Map<String, String> BY_NAME;
    private static final HashMap<Integer, String> RESOLVED = new HashMap<>();
    private static final Object LOCK = new Object();
    private static boolean versionChecked = false;
    /** false 表示按设置跳过翻译（如仅已适配版本生效且当前版本未适配）。 */
    private static volatile boolean GATE_OPEN = true;
    /** 未命中的资源名（用于未翻译词条检测），由模块界面主动查询拉取。 */
    private static final Set<String> MISSED = new LinkedHashSet<>();
    private static volatile Context appContext;
    private static boolean missedReceiverRegistered = false;

    private static final class Entry {
        final String name;
        final String zh;

        Entry(String name, String zh) {
            this.name = name;
            this.zh = zh;
        }
    }

    @Override
    public void initZygote(StartupParam startupParam) {
        // LSPosed/Xposed 在 zygote 阶段给出模块 APK 路径，这是定位自身 assets 的可靠方式。
        if (startupParam != null) modulePath = startupParam.modulePath;
    }

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) throws Throwable {
        if (!TARGET_PACKAGE.equals(lpparam.packageName)) return;
        try {
            Map<Integer, Entry> map = getTranslations();
            hook(lpparam.classLoader);
            hookAppStart(lpparam.classLoader);
            XposedBridge.log(TAG + ": hooks installed, entries=" + map.size()
                    + ", named=" + BY_NAME.size());
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": failed to install hooks");
            XposedBridge.log(t);
        }
    }

    private static void hookAppStart(ClassLoader classLoader) {
        try {
            XposedHelpers.findAndHookMethod(Application.class, "onCreate", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (versionChecked) return;
                    versionChecked = true;
                    try {
                        if (!(param.thisObject instanceof Context)) return;
                        final Context ctx = (Context) param.thisObject;
                        // 通过有序广播向模块查询设置（跨进程、不受包可见性限制）
                        Intent q = new Intent(ACTION_QUERY_PREFS);
                        q.setPackage(MODULE_PACKAGE);
                        q.addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES);
                        ctx.sendOrderedBroadcast(q, null, new BroadcastReceiver() {
                            @Override
                            public void onReceive(Context c, Intent intent) {
                                try {
                                    Bundle b = getResultExtras(false);
                                    boolean enabled = b == null || b.getBoolean(EXTRA_ENABLED, true);
                                    boolean onlySupported = b != null
                                            && b.getBoolean(EXTRA_ONLY_SUPPORTED, false);
                                    XposedBridge.log(TAG + ": prefs enabled=" + enabled
                                            + ", onlySupported=" + onlySupported
                                            + (b == null ? " (no result, defaults)" : ""));
                                    applySettings(ctx, enabled, onlySupported);
                                } catch (Throwable t) {
                                    XposedBridge.log(TAG + ": prefs result error: " + t);
                                }
                            }
                        }, null, 0, null, null);
                    } catch (Throwable t) {
                        XposedBridge.log(TAG + ": app start hook error: " + t);
                    }
                }
            });
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": app start hook failed: " + t);
        }
    }

    private static void applySettings(Context ctx, boolean enabled, boolean onlySupported) {
        appContext = ctx.getApplicationContext() != null ? ctx.getApplicationContext() : ctx;
        registerMissedResponder(appContext);
        if (!enabled) {
            GATE_OPEN = false;
            XposedBridge.log(TAG + ": translation disabled by settings");
            return;
        }
        TargetCompat.Info info = TargetCompat.check(ctx);
        if (info.state == TargetCompat.STATE_SUPPORTED) {
            XposedBridge.log(TAG + ": target version supported: "
                    + info.installedVersionName + " (" + info.installedVersionCode + ")");
        } else if (info.state == TargetCompat.STATE_UNSUPPORTED) {
            XposedBridge.log(TAG + ": WARNING target version unsupported: installed="
                    + info.installedVersionName + " (" + info.installedVersionCode
                    + "), supported=" + info.supportedVersionName
                    + " (" + info.supportedVersionCode + ")");
            if (onlySupported) {
                GATE_OPEN = false;
                XposedBridge.log(TAG + ": translation skipped (only-supported mode)");
            }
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

    private static Map<Integer, Entry> getTranslations() throws Exception {
        Map<Integer, Entry> m = BY_ID;
        if (m != null) return m;
        synchronized (LOCK) {
            m = BY_ID;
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
            int first = dis.readInt();
            HashMap<Integer, Entry> byId = new HashMap<>();
            HashMap<String, String> byName = new HashMap<>();
            if (first == MAGIC_V2) {
                int count = dis.readInt();
                for (int i = 0; i < count; i++) {
                    int id = dis.readInt();
                    int nlen = dis.readUnsignedShort();
                    byte[] nb = new byte[nlen];
                    dis.readFully(nb);
                    String name = new String(nb, "UTF-8");
                    int zlen = dis.readUnsignedShort();
                    byte[] zb = new byte[zlen];
                    dis.readFully(zb);
                    String zh = new String(zb, "UTF-8");
                    byId.put(id, new Entry(name, zh));
                    if (!name.isEmpty()) byName.put(name, zh);
                }
            } else {
                // v1 兼容：首 int 即条数，无资源名
                int count = first;
                for (int i = 0; i < count; i++) {
                    int id = dis.readInt();
                    int len = dis.readUnsignedShort();
                    byte[] str = new byte[len];
                    dis.readFully(str);
                    byId.put(id, new Entry("", new String(str, "UTF-8")));
                }
            }
            dis.close();
            BY_NAME = byName;
            BY_ID = byId;
            return byId;
        }
    }

    private static String lookup(Resources res, int id) {
        if (!GATE_OPEN) return null;
        Map<Integer, Entry> byId = BY_ID;
        Map<String, String> byName = BY_NAME;
        if (byId == null) return null;
        synchronized (RESOLVED) {
            String cached = RESOLVED.get(id);
            if (cached != null) return cached.isEmpty() ? null : cached;
        }
        Entry e = byId.get(id);
        String full = fullName(res, id);
        if (full != null && !full.startsWith(TARGET_PACKAGE + ":")) {
            // 非目标应用资源（如 framework/android 资源），不翻译也不记录
            synchronized (RESOLVED) {
                RESOLVED.put(id, "");
            }
            return null;
        }
        String actualName = full == null ? null : shortOf(full);
        String out = null;
        if (actualName != null) {
            if (e != null && actualName.equals(e.name)) {
                out = e.zh;
            }
            if (out == null && byName != null) {
                out = byName.get(actualName);
            }
        } else if (e != null) {
            // 无法获取资源名时退回按 ID（仅当该条带资源名或旧版 v1 数据）
            out = e.zh;
        }
        synchronized (RESOLVED) {
            RESOLVED.put(id, out == null ? "" : out);
        }
        if (out == null && actualName != null) {
            recordMissed(actualName);
        }
        return out;
    }

    private static boolean isLibraryName(String name) {
        return name.startsWith("abc_") || name.startsWith("mtrl_") || name.startsWith("m3_")
                || name.startsWith("mdc_") || name.startsWith("exo_")
                || name.startsWith("androidx_") || name.startsWith("material_")
                || name.startsWith("common_google_") || name.startsWith("play_")
                || name.startsWith("gcm_") || name.startsWith("firebase_");
    }

    private static void recordMissed(String name) {
        if (name == null || name.isEmpty() || isLibraryName(name)) return;
        synchronized (MISSED) {
            MISSED.add(name);
        }
    }

    /** 注册动态接收器，供模块界面查询未翻译词条列表（结果通过有序广播返回）。 */
    private static void registerMissedResponder(Context ctx) {
        if (missedReceiverRegistered || ctx == null) return;
        missedReceiverRegistered = true;
        try {
            IntentFilter filter = new IntentFilter(ACTION_QUERY_MISSED);
            BroadcastReceiver receiver = new BroadcastReceiver() {
                @Override
                public void onReceive(Context c, Intent intent) {
                    try {
                        ArrayList<String> names;
                        synchronized (MISSED) {
                            names = new ArrayList<>(MISSED);
                        }
                        Bundle b = new Bundle();
                        b.putStringArrayList("names", names);
                        setResultCode(1);
                        setResultExtras(b);
                    } catch (Throwable ignored) {
                    }
                }
            };
            if (Build.VERSION.SDK_INT >= 33) {
                ctx.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED);
            } else {
                ctx.registerReceiver(receiver, filter);
            }
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": register missed responder failed: " + t);
        }
    }

    private static String fullName(Resources res, int id) {
        if (res == null) return null;
        try {
            return res.getResourceName(id);
        } catch (Throwable t) {
            return null;
        }
    }

    private static String shortOf(String full) {
        if (full == null) return null;
        int slash = full.lastIndexOf('/');
        return slash >= 0 ? full.substring(slash + 1) : full;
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
                String v = lookup((Resources) param.thisObject, (Integer) param.args[0]);
                if (v != null) param.setResult(v);
            }
        });

        XposedHelpers.findAndHookMethod(Resources.class, "getString", int.class, Object[].class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                Resources res = (Resources) param.thisObject;
                String pat = lookup(res, (Integer) param.args[0]);
                if (pat != null) {
                    String out = formatSafely(res, pat, (Object[]) param.args[1]);
                    if (out != null) param.setResult(out);
                }
            }
        });

        XposedHelpers.findAndHookMethod(Resources.class, "getText", int.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                String v = lookup((Resources) param.thisObject, (Integer) param.args[0]);
                if (v != null) param.setResult(v);
            }
        });

        XposedHelpers.findAndHookMethod(Resources.class, "getText", int.class, CharSequence.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                String v = lookup((Resources) param.thisObject, (Integer) param.args[0]);
                if (v != null) param.setResult(v);
            }
        });

        XposedHelpers.findAndHookMethod(Resources.class, "getQuantityText", int.class, int.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                String v = lookup((Resources) param.thisObject, (Integer) param.args[0]);
                if (v != null) param.setResult(v);
            }
        });

        XposedHelpers.findAndHookMethod(Resources.class, "getQuantityString", int.class, int.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                String v = lookup((Resources) param.thisObject, (Integer) param.args[0]);
                if (v != null) param.setResult(v);
            }
        });

        XposedHelpers.findAndHookMethod(Resources.class, "getQuantityString", int.class, int.class, Object[].class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                Resources res = (Resources) param.thisObject;
                String pat = lookup(res, (Integer) param.args[0]);
                if (pat != null) {
                    String out = formatSafely(res, pat, (Object[]) param.args[2]);
                    if (out != null) param.setResult(out);
                }
            }
        });
    }
}
