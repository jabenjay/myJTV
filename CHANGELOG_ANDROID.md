# JTV Android TV 更新日志

## 本次更新
- **全局等比屏幕密度自适应（平板/电视统一 960dp×540dp 基准）**：
  - 在 `MainActivity.kt` 根视图引入基于实际窗口像素尺寸的自适应 `LocalDensity` 缩放（以 1920×1080 标准电视 `960dp × 540dp` 为设计基准，并锁定 `fontScale = 1.0f`）。
  - 彻底解决同为 1920×1080 横屏的安卓平板因系统 DPI 或字体缩放偏大导致的顶部按钮文字截断（如“整...”）、二维码过大及海报区拥挤错乱问题，使平板与电视端呈现完全一致的舒展布局，同时自动等比适配 720p / 2K / 4K 及 16:10 屏幕。
- **全局锁定横屏显示**：
  - 修复 `TvBoxScreen` 退出全屏时重置 `SCREEN_ORIENTATION_UNSPECIFIED` 的问题，持续锁定 `SCREEN_ORIENTATION_SENSOR_LANDSCAPE`。
