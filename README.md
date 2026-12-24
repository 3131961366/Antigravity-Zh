# Antigravity 中文化

> Antigravity 简体中文 Xposed 模块（LSPosed）
>
> English summary: An LSPosed/Xposed module that localizes the Google Antigravity Android app (`com.google.android.apps.antigravity`) into Simplified Chinese by hooking local string resources and, for the usage page, the app's data models that carry server-delivered English text. It does not modify the Antigravity APK, does not bypass signature checks, and does not collect or upload user data.

- 模块包名：`com.antigravity.zh`
- 当前版本：1.10（versionCode 24）
- minSdk 26 / targetSdk 34
- 作用域：`com.google.android.apps.antigravity`
- 译文条目：1969 条（1949 条 string + 20 条 plurals）
- 当前适配的 Antigravity 版本：2026.12.18.1048586977（versionCode 1000000144）

## 功能特性

- 拦截目标应用本地 `Resources` 字符串读取，按资源 ID / 资源名返回内置简体中文译文
- 处理带占位符的字符串与 plurals（`String.format`）
- 服务端文案汉化：Remote 插件页分类标题与插件描述（9 条分类 + 57 条描述，前缀匹配截断文案，排版入口翻译（StaticLayout/BoringLayout，Compose 实际路径））；用量页面由服务端下发的英文文案（额度标题与说明、模型分组名与说明、方案升级说明、升级按钮文案等）在数据模型构造时翻译为中文，并自动把时长中的天/小时/分钟转为中文（当前适配版本）
- 译文匹配支持「资源名优先 + 资源 ID 校验」：Antigravity 更新导致资源 ID 变化时仍可按资源名命中，同时校验 ID 对应名称避免错译（译文资产 v2 含资源名）
- 版本兼容性检测：比对当前安装的 Antigravity 版本与模块适配版本；首页状态卡与设置页显示检测结果（已适配 / 未适配 / 未安装），未适配时给出提示，Hook 日志同时记录版本检查结果
- 模块首页：状态卡、条目数、版本、兼容性检测、打开 Antigravity、模块设置、使用提示、更新提示条
- 设置页与关于页，支持浅色 / 深色；Android 12+ 跟随 Material You 动态取色（壁纸调色板），字号跟随系统字体大小
- 设置页「翻译」分区：启用翻译开关、仅适配版本生效开关（未适配时暂停翻译）
- 未翻译词条检测：记录 Antigravity 中未命中译文的资源名，设置页可查看条数并复制列表（长按清空）
- 检查更新：读取 GitHub 仓库最新 Release 版本并与当前版本比较；设置页「更新」分区可手动检查，首页启动时静默检查并在有新版本时显示提示条，点击跳转 Release 页面
- 关于页：作者署名、查看源码入口、复制诊断信息（一键复制模块/Antigravity 版本、兼容性、设备与未翻译条数）

## 截图

<p align="center">
  <img src="docs/screenshots/main.png" width="260" alt="首页">
  <img src="docs/screenshots/settings.png" width="260" alt="设置">
  <img src="docs/screenshots/about.png" width="260" alt="关于本软件">
</p>

## 兼容环境

- LSPosed 2.x
- Android 8.0+（minSdk 26）
- 实测：OnePlus PJZ110 / Android 17 / LSPosed 2.2.3

## 安装与使用

1. 安装本模块 APK
2. 在 LSPosed 中启用模块
3. 作用域勾选 `com.google.android.apps.antigravity`
4. 重启（或强制停止后重新打开）Antigravity
5. 打开 Antigravity，界面应显示为简体中文

验证日志标记（LSPosed 日志中搜索 `AntigravityZh`）：

- `AntigravityZh: hooks installed, entries=1969, named=1969`
- `AntigravityZh: server text hooks installed=3`
- `AntigravityZh: target version supported: 2026.12.18.1048586977 (1000000144)`

出现未识别的服务端英文文案时会记录 `AntigravityZh: untranslated server text: …`，可用于补充翻译。

## 工作原理

### 本地资源

`MainHook` 拦截以下方法，优先按资源名查找内置译文（并校验资源 ID 对应的资源名一致），取不到资源名时退回按资源 ID：

- `Resources.getString(int)`
- `Resources.getString(int, Object[])`
- `Resources.getText(int)`
- `Resources.getText(int, CharSequence)`
- `Resources.getQuantityText(int, int)`
- `Resources.getQuantityString(int, int)`
- `Resources.getQuantityString(int, int, Object[])`

只处理 `com.google.android.apps.antigravity:` 包名下的资源，非目标资源与未命中的资源回退到原始实现。

### 服务端下发文案

用量页面的额度、方案与模型分组文字由服务端下发，不经过 APK 资源表，因此 `MainHook` 额外 hook 目标应用当前适配版本的数据模型构造函数（额度桶、额度分组、用户方案），在构造时按内置词典与正则模板翻译 `displayName`、`description`、`upgradeText`、`upgradeButtonText` 等字段，并自动把时长中的天/小时/分钟转为中文。这些类名为当前适配版本的混淆名，目标应用升级后需重新适配。

### 模块设置通信

模块设置（启用翻译、仅适配版本生效、未翻译词条）不依赖 XSharedPreferences 或 ContentProvider，而是由 Hook 通过有序广播向模块查询（`com.antigravity.zh.QUERY_PREFS`），未翻译词条由 Hook 动态接收器响应 `com.antigravity.zh.QUERY_MISSED`，模块设置页打开时主动拉取并合并保存。

## 构建方法

环境要求：JDK 17、Android SDK（platform android-34、build-tools 35.0.0）、python3、zip/unzip。

一条命令构建（产物 `dist/Antigravity中文化-v1.9.apk`，含自检与签名校验）：

```bash
export ANDROID_SDK_ROOT="$HOME/Android/Sdk"   # 按本机 SDK 位置调整
./build.sh
```

构建流程：aapt2 compile → aapt2 link → javac（android.jar + xposed_stub，stub 仅编译期、不打进 dex）→ d8 → 合并（`assets/xposed_init` 位于 APK 根、`resources.arsc` 未压缩存储）→ apksigner 签名（v2+v3；minSdk 26 下 v1 由 apksigner 自动处理）→ 自检（badging 包名/版本、包内容、arsc 存储方式、apksigner verify）。

正式签名只从环境变量读取，不写死在仓库中：

```bash
export KEYSTORE_PATH=/path/to/release.keystore
export KEYSTORE_PASSWORD=... KEY_ALIAS=... KEY_PASSWORD=...
./build.sh
```

未提供 `KEYSTORE_*` 时自动使用 debug 临时签名（仅供验证，勿作为正式发布包）。密钥管理见 [SECURITY.md](SECURITY.md)。

## 项目结构

```
app/src/main/
  java/com/antigravity/zh/
    MainHook.java          资源 Hook + 服务端文案 Hook + 设置/未翻译词条通信
    MainActivity.java      首页
    SettingsActivity.java  设置页
    AboutActivity.java     关于页
    Ui.java                主题与动态取色
    TargetCompat.java      目标应用版本兼容性检测
    UpdateChecker.java     检查更新（GitHub Release）
    MissedStore.java       未翻译词条本地存储
    ConfigReceiver.java    响应 Hook 的翻译设置查询
  res/                     layout / values（strings、styles、colors、arrays）/ drawable
  assets/                  xposed_init（translations.bin.gz 构建时由 tools/ 生成，不入库）
xposed_stub/               编译期 Xposed API 桩类（不打进 dex）
tools/                     译文源文件与生成脚本
build.sh                   一键构建 + 自检
.github/workflows/build.yml CI 构建验证与 tag 发布
```

仓库不包含 keystore、构建产物、原版 APK 或反编译中间产物（见 `.gitignore`）。

## 翻译数据与贡献指南

- 译文源文件：`tools/translations.tsv`（字段：资源 ID、资源名、英文、中文；资源名与英文由原版 APK 的 `aapt2 dump resources` 生成，仅作参考，不参与打包）
- 原始载荷：`tools/translations_payload.json`
- 修改译文后重新生成资产并校验条数：

```bash
python3 tools/build_translations.py          # 由源文件生成 app/src/main/assets/translations.bin.gz
python3 tools/build_translations.py --check  # 校验源文件与资产一致（1969 条）
```

- 不要手改 `translations.bin.gz`；提交翻译修正时请说明对应界面与上下文

## 已知限制

- 本地 `Resources` 字符串已全量覆盖；服务端动态下发的文案仅覆盖用量页面（额度、模型分组、方案升级等）的常见模板，AI 回复、网页内容及其他服务端文案不翻译
- 服务端文案 Hook 依赖当前目标版本的混淆类名，Antigravity 升级后可能需要重新适配；未识别的英文文案会记录到 LSPosed 日志
- 仅提供简体中文；不含繁体中文、英文切换或模块内语言选项
- 目标 App 大版本更新后资源 ID 可能变化或新增条目，需要重新抓取原版资源核对并补充译文
- 复数（plurals）条目在中文下统一使用一条中文文案，不区分数量形式
- 仅支持 LSPosed/Xposed 环境（Android 8.0+），未 Root 或未安装 LSPosed 的设备无法使用
- 首次启用或更新模块后需重启（或强制停止并重新打开）Antigravity 才会生效
- 修改模块签名密钥会导致旧版本无法覆盖升级，需先卸载旧版

## 更新日志

见 [CHANGELOG.md](CHANGELOG.md)。

## 作者与致谢

- 酷安@茶凉酒寒cc
- Eta（AI 助手）

版权 © 2026 酷安@茶凉酒寒cc

## 免责声明

本项目与译文仅用于学习交流。Antigravity 及相关商标、界面文案版权归 Google 所有，
本项目与 Google 无关联。本仓库不提供原版 APK，也不提供篡改后的原版安装包。
使用本模块的风险由使用者自行承担。
