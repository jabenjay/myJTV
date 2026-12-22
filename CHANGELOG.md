# JTV 更新日志

## 2026-12-22

- **修复 `OpenListPane.kt` 编译导包错误**：
  - 补全 `com.jaben.jtv.ui.components` 下的 `TvActionButton`、`TvFocusCard`、`TvSingleLineText`、`TvFocusBorderColor`、`TvSurfaceDark`、`TvTextPrimary`、`TvTextSecondary`、`isDpadConfirmKey` 及 `androidx.compose.ui.input.key.type` 导入。
- **全屏播放器底部两排按钮按分类重排均衡（无需横向翻页）**：
  - **上排（弹幕 + 播放偏好，共 6 个）**：搜弹幕、弹幕开/关、弹幕样式、倍速（`1.0x`）、画面比例、片头片尾。
  - **下排（播控 + 屏显 + 退出，共 6–7 个）**：暂停/播放、下一集、选集、换源（非本地源）、显示时间、显示小进度、退出全屏。
  - 统一缩小按钮字号与内边距（`14.5sp`、`horizontal=13dp, vertical=7dp`），去掉上排横向滚动，两排在一屏内完整展示且上下视觉更对称。
