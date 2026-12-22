# Changelog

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
