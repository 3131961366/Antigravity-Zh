# Changelog

## v1.12

- 修复权限页「新的 Remote 对话将以此预设开始」漏译：该句是品牌占位符模板（%1$s 填入 Remote），整句词典命中不了，新增子串替换；「Remote 插件」改为「远程插件」
- 版本号 1.12 (26)

## v1.11

- 修复 Remote 插件页描述仍为英文：Compose 硬件加速绘制走 RecordingCanvas 子类重写，基类 Canvas.drawText/drawTextRun hook 被绕过，且绘制时文本已排版为 glyphs。改为在排版入口翻译（StaticLayout.Builder.obtain / StaticLayout / BoringLayout.make / DynamicLayout），并补挂 RecordingCanvas/DisplayListCanvas；新增 Remote→远程
- 版本号 1.11 (25)

## v1.10

- 新增 Remote 插件页服务端文案汉化：分类标题（More Plugins、Productivity & Project Management、Cloud Hosting & Deployment、Developer Tools、Design, Creative & Media、Science、Build with Google、Google Workspace 等 9 条）与 57 条插件描述（插件名保留原文）
- 插件描述在界面上常被省略号截断，新增前缀匹配（截断/完整两种形态均可命中）；无已知数据模型可 hook，改为在 TextView.setText 与 Canvas.drawText/drawTextRun 绘制时翻译，带结果缓存
- 版本号 1.10 (24)

## v1.9

- 新增服务端文案汉化：用量页面中由服务端下发的英文文案（额度标题「Weekly Limit Remaining」等、额度说明「You have used some of your weekly limit, it will fully refresh in …」等、模型分组名「Gemini Models」「Claude and GPT models」、模型分组说明「Models within this group: …」、方案升级说明「You can upgrade to a … plan to receive higher rate limits.」、升级按钮文案「Upgrade to AI Ultra」）在数据模型构造时翻译为中文
- 时间间隔自动中文化（如「6 days, 15 hours」→「6 天 15 小时」）
- 未识别的服务端英文文案会记录到 LSPosed 日志（`untranslated server text`），便于后续补充词典
- 版本号 1.9 (23)

## v1.8

- 新增 Antigravity 版本兼容性检测：内置适配版本（versionCode 1000000144 / 2026.12.18.1048586977），与当前安装的 Antigravity 版本比对
- 首页状态卡新增「兼容性检测」行（已适配 / 未适配 / 未安装），未适配时显示警告提示卡
- 设置页「关于」新增「Antigravity 兼容性」条目，显示已适配版本或已安装/适配版本对比
- Hook 运行时在目标应用启动后记录版本检查日志：已适配输出 supported，未适配输出 WARNING（仍尽力应用译文）
- 关于本软件页新增「查看源码」卡片入口：显示「在 GitHub 上查看源码」，点击打开 GitHub 项目地址 https://github.com/wangyuting8213/Antigravity-Zh
- 关于页 GitHub 入口样式调整：与页面其他卡片统一（普通卡片底色、16sp 标题 + 13sp 副标题、20dp 图标），去除紫色高亮块
- 译文匹配改为「资源名优先 + 资源 ID 校验」：译文资产升级为 v2（含资源名），跨版本时即使资源 ID 变化也能按资源名命中，同时校验 ID 对应名称避免 ID 复用错译；取不到资源名时退回按 ID
- 设置页「翻译」分区新增开关：「启用翻译」（关闭后恢复英文界面，需重启 Antigravity）、「仅适配版本生效」（Antigravity 未适配时暂停翻译）
- 首页状态卡随设置显示「翻译已关闭 / 翻译已暂停」状态；翻译方式文案更新为「资源名优先（跨版本兼容）+ 资源 ID 校验」
- 新增 Xposed API 桩：XSharedPreferences、AndroidAppHelper（编译期）
- 新增未翻译词条检测：Hook 记录目标应用未命中译文的资源名（仅统计 com.google.android.apps.antigravity 自身资源，过滤库前缀）；打开模块设置时通过有序广播向 Antigravity 进程拉取并合并保存；设置页「翻译」分区新增「未翻译词条」行，显示条数与目标版本，点击复制列表、长按清空
- 关于本软件页新增「复制诊断信息」入口：一键复制模块版本、Antigravity 版本、兼容性状态、设备/系统与未翻译条数
- 主题细节：Android 12+ 跟随 Material You 动态取色（读取系统壁纸调色板 system_accent1 / system_neutral1 / system_neutral2，用于页面背景、卡片、主/次文字、强调色、状态栏与导航栏；取色失败或 Android 11 及以下回退原固定配色）
- 字号全部使用 sp，跟随系统字体大小设置（已实测 0.9 / 1.3 字体缩放均正常，布局不截断）
- 设置页「启用翻译」「仅适配版本生效」改为标准开关（Switch）样式，开关颜色跟随主题强调色（浅/深色、动态取色同步），点击整行或开关均可切换
- 设置页排版优化：分区顺序调整为「翻译 → 更新 → 关于」（功能优先、关于置底）；分区标题与卡片内文字左对齐（16dp 缩进）；统一行高、内边距、分隔线与右侧状态/箭头间距；开关与右侧状态列留出 12dp 间距；缩短过长的副标题避免折行（「仅适配版本生效」等）
- 设置页排版样式抽为 styles.xml（SectionLabel / Card / RowAction / RowSwitch / RowInfo / RowTitle / RowSub / RowState / RowChevron / CardDivider）
- 版本号 1.8 (21)

## v1.7.1

- 修复检查更新失败（「检查失败，点击重试」）：GitHub REST API 对共享出口 IP 有 60 次/小时匿名限流，触发 403 后无法检查
- 改为优先请求 `https://github.com/wangyuting8213/Antigravity-Zh/releases/latest` 的 302 重定向并从 Location 解析版本标签（不消耗 API 配额），API 仅作为回退
- 版本号 1.7.1 (12)

## v1.7

- 新增检查更新功能：读取 GitHub 仓库最新 Release（`releases/latest`）的版本号并与当前版本比较
- 设置页新增「更新」分区：显示「正在检查更新… / 当前已是最新版本 / 发现新版本 vX，点击前往下载 / 检查失败，点击重试」
- 首页新增新版本提示条：启动时静默检查，发现新版本时显示可点击的更新提示，点击跳转 Release 页面
- AndroidManifest 增加 INTERNET 权限（仅用于访问 GitHub API 检查更新）
- 版本号 1.7 (11)

## v1.6

- 修复「打开 Antigravity」按钮误报「未找到 Antigravity 应用」：AndroidManifest 增加 `<queries>` 声明目标包（Android 11+ 包可见性要求），并增加显式组件回退启动

## v1.5

- 译文源文件补齐 `resource_name` 与 `english` 两列（由原版 APK 的 `aapt2 dump resources` 生成），方便社区校对与贡献译文
- 构建脚本：修正可执行权限；`zipalign` 不可用（缺失或架构不匹配）时跳过对齐并提示
- CI：Release 资产名改为 ASCII `Antigravity-Zh-v<版本>.apk`；Release 说明补充译文条数、作者署名与更新日志链接
- README：补充首页 / 设置 / 关于截图，完善已知限制说明

## v1.4

- 更改作者署名

## v1.3

- 完整界面（首页 / 设置 / 关于）

## v1.0

- 初版，1969 条译文（1949 条 string + 20 条 plurals）
