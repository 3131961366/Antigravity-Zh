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
import android.graphics.Canvas;
import android.graphics.Paint;
import android.widget.TextView;
import android.text.BoringLayout;
import android.text.DynamicLayout;
import android.text.StaticLayout;
import android.text.TextPaint;
import java.lang.reflect.Method;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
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

    /* 服务端下发的用量/方案文案（不在 APK 资源内，无法通过 Resources 翻译），
       在数据模型构造时按词典与模板翻译。类名对应当前适配版本（1000000144）。 */
    private static final Map<String, String> SERVER_TEXT = new HashMap<>();
    /* 服务端目录文案（Remote 插件页分类/描述等）：界面上常被省略号截断，
       按可见前缀匹配；键为小写英文前缀，值为中文译文（不含省略号）。 */
    private static final Map<String, String> SERVER_PREFIX = new LinkedHashMap<>();
    private static final Map<String, String> TEXT_CACHE = new HashMap<>();
    private static final Set<String> SERVER_TEXT_LOGGED = new HashSet<>();
    private static final Pattern P_LIMIT_REFRESH = Pattern.compile(
            "^You have used (some|all) of your (.+?) limit,? it will fully refresh in (.+?)\\.?$",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern P_LIMIT_UPGRADE = Pattern.compile(
            "^You can upgrade to (?:a |an )?(.+?) plan to receive higher rate limits\\.?$",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern P_LIMIT_REMAINING = Pattern.compile(
            "^(.+?) Limit Remaining$", Pattern.CASE_INSENSITIVE);
    private static final Pattern P_LIMIT_REFRESH_ALT = Pattern.compile(
            "^Your (.+?) limit will (?:fully )?refresh in (.+?)\\.?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern P_MODELS_WITHIN = Pattern.compile(
            "^Models within this group:\\s*(.+)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern P_UPGRADE_TO = Pattern.compile(
            "^Upgrade to (.+)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern P_DAYS = Pattern.compile("(?i)\\b(\\d+)\\s+days?\\b");
    private static final Pattern P_HOURS = Pattern.compile("(?i)\\b(\\d+)\\s+hours?\\b");
    private static final Pattern P_MINUTES = Pattern.compile("(?i)\\b(\\d+)\\s+minutes?\\b");
    private static final Pattern P_SECONDS = Pattern.compile("(?i)\\b(\\d+)\\s+seconds?\\b");

    static {
        SERVER_TEXT.put("weekly limit remaining", "每周额度剩余");
        SERVER_TEXT.put("five hour limit remaining", "5 小时额度剩余");
        SERVER_TEXT.put("daily limit remaining", "每日额度剩余");
        SERVER_TEXT.put("monthly limit remaining", "每月额度剩余");
        SERVER_TEXT.put("hourly limit remaining", "每小时额度剩余");
        SERVER_TEXT.put("gemini models", "Gemini 模型");
        SERVER_TEXT.put("claude and gpt models", "Claude 和 GPT 模型");
        SERVER_TEXT.put("more plugins", "更多插件");
        SERVER_TEXT.put("productivity & project management", "效率与项目管理");
        SERVER_TEXT.put("cloud hosting & deployment", "云托管与部署");
        SERVER_TEXT.put("developer tools", "开发者工具");
        SERVER_TEXT.put("design, creative & media", "设计、创意与媒体");
        SERVER_TEXT.put("science", "科学");
        SERVER_TEXT.put("build with google", "使用 Google 构建");
        SERVER_TEXT.put("google workspace", "Google Workspace");
        SERVER_TEXT.put("remote plugins", "远程插件");
        SERVER_TEXT.put("new remote conversations start with this preset.", "新的远程对话将以此预设开始。");
        SERVER_TEXT.put("new remote conversations start with this preset. your organization limits the presets you can pick.", "新的远程对话将以此预设开始。你的组织限制了你可以选择的范围。");
        SERVER_TEXT.put("remote", "远程");
        SERVER_PREFIX.put("generate 3d models from text or images wit", "用文本或图片生成 3D 模型");
        SERVER_PREFIX.put("research us case law, statutes, and regulation", "研究美国判例法、法规与规章");
        SERVER_PREFIX.put("bring claude, gpt, kimi & more into antigravity. r", "把 Claude、GPT、Kimi 等更多模型带进 Antigravity");
        SERVER_PREFIX.put("investigate cloud risk from your ide: query or", "在 IDE 中排查云端风险：查询 Orca");
        SERVER_PREFIX.put("u.s. immigration law research: published and", "美国移民法研究：已发布与");
        SERVER_PREFIX.put("transcribe meetings, interviews, podcasts an", "转录会议、访谈、播客等音频");
        SERVER_PREFIX.put("access and clone github repositories in remote p", "在远程项目中访问和克隆 GitHub 仓库");
        SERVER_PREFIX.put("build, deploy, and operate on google cloud from y", "在 Antigravity 中基于 Google Cloud 构建、部署与运维");
        SERVER_PREFIX.put("connect to your managed looker mcp s", "连接你的托管 Looker MCP 服务");
        SERVER_PREFIX.put("build, test, and manage n8n workflows and age", "构建、测试和管理 n8n 工作流与智能体");
        SERVER_PREFIX.put("research u.s. case law, statutes, regulations, an", "研究美国判例法、法规、规章等");
        SERVER_PREFIX.put("manage any.do personal tasks, workspace board", "管理 Any.do 个人任务、工作区看板");
        SERVER_PREFIX.put("connect antigravity to your clickup workspac", "把 Antigravity 连接到你的 ClickUp 工作区");
        SERVER_PREFIX.put("build, test, and debug docusign integrations w", "构建、测试和调试 Docusign 集成");
        SERVER_PREFIX.put("connect antigravity to dropbox to search, insp", "把 Antigravity 连接到 Dropbox 以搜索、查看");
        SERVER_PREFIX.put("the ai notepad for meetings. connect to y", "会议 AI 笔记本。连接到你的");
        SERVER_PREFIX.put("the product development system fo", "产品开发系统");
        SERVER_PREFIX.put("build, deploy and manage apps on cloudflare wor", "在 Cloudflare Workers 上构建、部署和管理应用");
        SERVER_PREFIX.put("build and deploy on netlify: functions, edge", "在 Netlify 上构建和部署：函数、边缘");
        SERVER_PREFIX.put("deploy, configure, monitor, and troublesho", "部署、配置、监控与故障排查");
        SERVER_PREFIX.put("build and deploy web apps and ai agents on v", "在 Vercel 上构建和部署 Web 应用与 AI 智能体");
        SERVER_PREFIX.put("build wix apps and headless sites, and man", "构建 Wix 应用与无头站点，并管理");
        SERVER_PREFIX.put("build, publish, and manage wordpress.co", "构建、发布和管理 WordPress.com");
        SERVER_PREFIX.put("query arize ax projects, traces, datasets, and ex", "查询 Arize AX 项目、追踪、数据集与实验");
        SERVER_PREFIX.put("add auth0 authentication to any app: login, mfa, s", "为任意应用添加 Auth0 身份验证：登录、MFA、SSO");
        SERVER_PREFIX.put("build and deploy base44 full-stack apps: cli proj", "构建和部署 Base44 全栈应用：CLI 项目");
        SERVER_PREFIX.put("investigate incidents, check who's on call, and", "排查事故、查看值班人员，并");
        SERVER_PREFIX.put("give your agent a real browser: navigate, click,", "给智能体一个真实浏览器：导航、点击");
        SERVER_PREFIX.put("add authentication and user management with", "添加身份验证与用户管理");
        SERVER_PREFIX.put("manage your bigin crm from antigravity: review", "在 Antigravity 中管理你的 Bigin CRM：查看");
        SERVER_PREFIX.put("databricks skills for the cli, apps, lakebase, m", "Databricks 技能：CLI、Apps、Lakebase 等");
        SERVER_PREFIX.put("salaries, jobs & career advice. levels.fyi is your", "薪资、职位与职业建议。Levels.fyi 是你的");
        SERVER_PREFIX.put("seo workflows on live semrush data: keyword", "基于 Semrush 实时数据的 SEO 工作流：关键词");
        SERVER_PREFIX.put("accept payments and grow your business. stri", "接受付款并发展业务。Stripe");
        SERVER_PREFIX.put("search and read your wispr flow meeting not", "搜索和阅读你的 Wispr Flow 会议记录");
        SERVER_PREFIX.put("antigravity for science highlights, and an overvi", "Antigravity 科学精选与概览");
        SERVER_PREFIX.put("search, synthesize, and review scientific literatur", "搜索、综合与综述科学文献");
        SERVER_PREFIX.put("alphagenome and major genetics databases to a", "AlphaGenome 与主要遗传学数据库");
        SERVER_PREFIX.put("tools to work with molecules, their propert", "处理分子及其性质的工具");
        SERVER_PREFIX.put("collection of tools for tandem mass spectrom", "串联质谱工具集");
        SERVER_PREFIX.put("create, edit, review, resize, and brand-check", "创建、编辑、审核、调整尺寸与品牌检查");
        SERVER_PREFIX.put("turn figma designs into code and create or edit", "把 Figma 设计转成代码，并创建或编辑");
        SERVER_PREFIX.put("connect your agent to invideo's ai-native video", "把智能体连接到 invideo 的 AI 原生视频");
        SERVER_PREFIX.put("create and edit images with kling image 4.0, ge", "用 Kling Image 4.0 创建和编辑图片，生成");
        SERVER_PREFIX.put("give your ai agent 600,000+ real app scre", "给 AI 智能体 600,000+ 真实应用截图");
        SERVER_PREFIX.put("build applications and shell workflows with the", "用 Gemini API 构建应用与 Shell 工作流");
        SERVER_PREFIX.put("reliable automation, in-depth debugging, an", "可靠的自动化、深入调试与");
        SERVER_PREFIX.put("core tools and knowledge required to", "所需的核心工具与知识");
        SERVER_PREFIX.put("prototype, build & run modern apps that users", "原型、构建并运行用户喜爱的现代应用");
        SERVER_PREFIX.put("using the google antigravity python sdk", "使用 Google Antigravity Python SDK");
        SERVER_PREFIX.put("keep your coding agent up to date with the lates", "让编码智能体跟上最新");
        SERVER_PREFIX.put("read, create, and edit google docs documents", "读取、创建和编辑 Google 文档");
        SERVER_PREFIX.put("read, create, and edit google sheets spreads", "读取、创建和编辑 Google 电子表格");
        SERVER_PREFIX.put("read, create, and edit google slides presentat", "读取、创建和编辑 Google 幻灯片演示文稿");
        SERVER_PREFIX.put("read, search, and manage files in google", "读取、搜索和管理 Google 云端硬盘文件");
        SERVER_PREFIX.put("read, create, and manage google calend", "读取、创建和管理 Google 日历");
        SERVER_PREFIX.put("search, read, draft, and send emails in gmail", "在 Gmail 中搜索、阅读、起草和发送邮件");
    }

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
            hookServerStrings(lpparam.classLoader);
            hookTextDrawing();
            hookTextLayout();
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

    /** 翻译服务端下发的英文文案（额度标题/说明、模型分组名、方案升级说明）。 */
    private static String translateServerText(String s) {
        if (s == null || !GATE_OPEN) return s;
        String t = s.trim();
        if (t.isEmpty()) return s;
        boolean hasAscii = false;
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if ((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z')) {
                hasAscii = true;
                break;
            }
        }
        if (!hasAscii) return s;
        synchronized (TEXT_CACHE) {
            String cached = TEXT_CACHE.get(t);
            if (cached != null) return cached;
        }
        String result = translateServerTextUncached(t);
        synchronized (TEXT_CACHE) {
            if (TEXT_CACHE.size() > 5000) TEXT_CACHE.clear();
            TEXT_CACHE.put(t, result == null ? t : result);
        }
        return result == null ? s : result;
    }

    private static String translateServerTextUncached(String t) {
        String lower = t.toLowerCase(Locale.ROOT);
        String mapped = SERVER_TEXT.get(lower);
        if (mapped != null) return mapped;
        String stripped = lower;
        boolean truncated = false;
        if (stripped.endsWith("\u2026")) {
            stripped = stripped.substring(0, stripped.length() - 1).trim();
            truncated = true;
        } else if (stripped.endsWith("...")) {
            stripped = stripped.substring(0, stripped.length() - 3).trim();
            truncated = true;
        }
        for (Map.Entry<String, String> e : SERVER_PREFIX.entrySet()) {
            String key = e.getKey();
            if (stripped.startsWith(key)
                    || (stripped.length() >= 18 && key.startsWith(stripped))) {
                return e.getValue() + (truncated ? "\u2026" : "");
            }
        }
        Matcher m = P_LIMIT_REFRESH.matcher(t);
        if (m.matches()) {
            String lw = translateLimitWord(m.group(2));
            if (lw != null) {
                String dur = translateDuration(m.group(3));
                String head = "all".equalsIgnoreCase(m.group(1)) ? "已用完" : "已使用部分";
                String gap = (lw.charAt(0) >= '0' && lw.charAt(0) <= '9') ? " " : "";
                return head + gap + lw + "额度，将在 " + dur + "后刷新。";
            }
        }
        m = P_LIMIT_UPGRADE.matcher(t);
        if (m.matches()) {
            return "升级到 " + m.group(1).trim() + " 方案即可获得更高的用量上限。";
        }
        m = P_LIMIT_REMAINING.matcher(t);
        if (m.matches()) {
            String lw = translateLimitWord(m.group(1));
            if (lw != null) return lw + "额度剩余";
        }
        m = P_LIMIT_REFRESH_ALT.matcher(t);
        if (m.matches()) {
            String lw = translateLimitWord(m.group(1));
            if (lw != null) return "你的" + lw + "额度将在 " + translateDuration(m.group(2)) + "后刷新。";
        }
        m = P_MODELS_WITHIN.matcher(t);
        if (m.matches()) {
            return "此分组包含的模型：" + m.group(1).trim();
        }
        m = P_UPGRADE_TO.matcher(t);
        if (m.matches()) {
            return "升级到 " + m.group(1).trim();
        }
        // 品牌占位符模板句：%1$s 被填成 Remote 后整句已是中文、只剩 Remote 未译，整句词典命中不了
        if (t.contains("Remote") && (t.contains("对话将以此预设开始") || t.contains("Remote 插件"))) {
            return t.replace("Remote", "远程");
        }
        return t;
    }

    private static String translateLimitWord(String w) {
        if (w == null) return null;
        String k = w.trim().toLowerCase(Locale.ROOT);
        if (k.equals("weekly") || k.equals("week")) return "每周";
        if (k.equals("daily") || k.equals("day")) return "每日";
        if (k.equals("monthly") || k.equals("month")) return "每月";
        if (k.equals("hourly") || k.equals("hour")) return "每小时";
        if (k.equals("5-hour") || k.equals("5 hour") || k.equals("five hour") || k.equals("five-hour")) {
            return "5 小时";
        }
        return null;
    }

    private static String translateDuration(String d) {
        if (d == null) return "";
        String out = d.trim();
        out = P_DAYS.matcher(out).replaceAll("$1 天");
        out = P_HOURS.matcher(out).replaceAll("$1 小时");
        out = P_MINUTES.matcher(out).replaceAll("$1 分钟");
        out = P_SECONDS.matcher(out).replaceAll("$1 秒");
        out = out.replace(", ", " ");
        return out;
    }

    private static void translateArg(XC_MethodHook.MethodHookParam param, int idx) {
        try {
            Object v = param.args[idx];
            if (!(v instanceof String)) return;
            String zh = translateServerText((String) v);
            if (zh != null && !zh.equals(v)) param.args[idx] = zh;
        } catch (Throwable ignored) {
        }
    }

    private static void hookServerStrings(ClassLoader cl) {
        int hooked = 0;
        // QuotaBucket(displayName, description, window, remainingFraction, remainingAmount, isDisabled, resetTime)
        try {
            Class<?> c = Class.forName("lid", false, cl);
            for (Constructor<?> ctor : c.getDeclaredConstructors()) {
                Class<?>[] p = ctor.getParameterTypes();
                if (p.length == 7 && p[0] == String.class && p[1] == String.class
                        && p[2] == String.class && p[3] == Double.class && p[4] == Long.class
                        && p[5] == boolean.class && p[6].getName().endsWith("Instant")) {
                    XposedBridge.hookMethod(ctor, new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            translateArg(param, 0);
                            translateArg(param, 1);
                        }
                    });
                    hooked++;
                    break;
                }
            }
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": quota bucket hook skipped: " + t);
        }
        // QuotaGroup(displayName, description, buckets)
        try {
            Class<?> c = Class.forName("lie", false, cl);
            for (Constructor<?> ctor : c.getDeclaredConstructors()) {
                Class<?>[] p = ctor.getParameterTypes();
                if (p.length == 3 && p[0] == String.class && p[1] == String.class
                        && java.util.List.class.isAssignableFrom(p[2])) {
                    XposedBridge.hookMethod(ctor, new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            translateArg(param, 0);
                            translateArg(param, 1);
                        }
                    });
                    hooked++;
                    break;
                }
            }
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": quota group hook skipped: " + t);
        }
        // UserPlan(id, displayName, upgradeText, upgradeUri, upgradeButtonText, eligible, manageable, remoteEnv)
        try {
            Class<?> c = Class.forName("lif", false, cl);
            for (Constructor<?> ctor : c.getDeclaredConstructors()) {
                Class<?>[] p = ctor.getParameterTypes();
                if (p.length == 8 && p[0] == String.class && p[1] == String.class
                        && p[2] == String.class && p[3] == String.class && p[4] == String.class
                        && p[5] == boolean.class && p[6] == boolean.class && p[7] == boolean.class) {
                    XposedBridge.hookMethod(ctor, new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            translateArg(param, 2);
                            translateArg(param, 4);
                        }
                    });
                    hooked++;
                    break;
                }
            }
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": user plan hook skipped: " + t);
        }
        XposedBridge.log(TAG + ": server text hooks installed=" + hooked);
    }

    /** 服务端目录文案（Remote 插件页等）没有可 hook 的已知数据模型，
        在文本绘制/设置时按词典与前缀翻译；Compose 与 TextView 均覆盖。 */
    private static void hookTextDrawing() {
        int hooked = 0;
        try {
            XposedHelpers.findAndHookMethod(TextView.class, "setText",
                    CharSequence.class, TextView.BufferType.class, new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            Object v = param.args[0];
                            if (v instanceof String) {
                                String zh = translateServerText((String) v);
                                if (zh != null && !zh.equals(v)) param.args[0] = zh;
                            }
                        }
                    });
            hooked++;
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": textview hook skipped: " + t);
        }
        try {
            XposedHelpers.findAndHookMethod(Canvas.class, "drawText",
                    String.class, float.class, float.class, Paint.class, new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            Object v = param.args[0];
                            if (v instanceof String) {
                                String zh = translateServerText((String) v);
                                if (zh != null && !zh.equals(v)) param.args[0] = zh;
                            }
                        }
                    });
            hooked++;
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": canvas drawText hook skipped: " + t);
        }
        try {
            XposedHelpers.findAndHookMethod(Canvas.class, "drawTextRun",
                    CharSequence.class, int.class, int.class, int.class, int.class,
                    float.class, float.class, boolean.class, Paint.class, new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            try {
                                CharSequence cs = (CharSequence) param.args[0];
                                if (cs == null) return;
                                int start = (Integer) param.args[1];
                                int end = (Integer) param.args[2];
                                if (start < 0 || end > cs.length() || end <= start) return;
                                String sub = cs.subSequence(start, end).toString();
                                String zh = translateServerText(sub);
                                if (zh != null && !zh.equals(sub)) {
                                    param.args[0] = zh;
                                    param.args[1] = 0;
                                    param.args[2] = zh.length();
                                    param.args[3] = 0;
                                    param.args[4] = zh.length();
                                }
                            } catch (Throwable ignored) {
                            }
                        }
                    });
            hooked++;
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": canvas drawTextRun hook skipped: " + t);
        }
        XposedBridge.log(TAG + ": text drawing hooks installed=" + hooked
                + ", serverText=" + SERVER_TEXT.size() + ", serverPrefix=" + SERVER_PREFIX.size());
    }


    /** Compose 文本经 AndroidParagraph -> StaticLayout/BoringLayout 排版，
        硬件加速绘制走 RecordingCanvas 子类重写（基类 Canvas hook 被绕过），
        且绘制时已是 glyphs 无法换字。必须在排版入口替换原文。 */
    private static void translateLayoutArg(XC_MethodHook.MethodHookParam param) {
        try {
            if (param.args.length == 0 || !(param.args[0] instanceof CharSequence)) return;
            Class<?>[] types = null;
            if (param.method instanceof Method) types = ((Method) param.method).getParameterTypes();
            else if (param.method instanceof Constructor) types = ((Constructor<?>) param.method).getParameterTypes();
            boolean ranged = types != null && types.length > 2
                    && types[1] == int.class && types[2] == int.class
                    && param.args[1] instanceof Integer && param.args[2] instanceof Integer;
            CharSequence cs = (CharSequence) param.args[0];
            String sub = ranged ? cs.subSequence((Integer) param.args[1], (Integer) param.args[2]).toString()
                    : cs.toString();
            String zh = translateServerText(sub);
            if (zh != null && !zh.equals(sub)) {
                param.args[0] = zh;
                if (ranged) { param.args[1] = 0; param.args[2] = zh.length();
                    if (param.method instanceof Method && "drawTextRun".equals(((Method) param.method).getName())
                            && param.args.length > 4) { param.args[3] = 0; param.args[4] = zh.length(); } }
            }
        } catch (Throwable ignored) {
        }
    }

    private static void hookTextLayout() {
        int hooked = 0;
        XC_MethodHook h = new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam param) { translateLayoutArg(param); }
        };
        try { hooked += XposedBridge.hookAllMethods(StaticLayout.Builder.class, "obtain", h).size(); }
        catch (Throwable t) { XposedBridge.log(TAG + ": StaticLayout.Builder hook skipped: " + t); }
        try { hooked += XposedBridge.hookAllConstructors(StaticLayout.class, h).size(); }
        catch (Throwable t) { XposedBridge.log(TAG + ": StaticLayout ctor hook skipped: " + t); }
        try { hooked += XposedBridge.hookAllMethods(BoringLayout.class, "make", h).size(); }
        catch (Throwable t) { XposedBridge.log(TAG + ": BoringLayout hook skipped: " + t); }
        try { hooked += XposedBridge.hookAllConstructors(DynamicLayout.class, h).size(); }
        catch (Throwable t) { XposedBridge.log(TAG + ": DynamicLayout hook skipped: " + t); }
        for (String cn : new String[]{"android.view.RecordingCanvas", "android.view.DisplayListCanvas"}) {
            try {
                Class<?> c = Class.forName(cn);
                hooked += XposedBridge.hookAllMethods(c, "drawText", h).size();
                hooked += XposedBridge.hookAllMethods(c, "drawTextRun", h).size();
            } catch (Throwable t) { XposedBridge.log(TAG + ": " + cn + " hook skipped: " + t); }
        }
        XposedBridge.log(TAG + ": text layout hooks installed=" + hooked);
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
