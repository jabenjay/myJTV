# JTV Android TV 更新日志

## 本次更新
- **全局锁定横屏显示**：
  - 修复 `TvBoxScreen` 在非全屏或退出播放器时将 `requestedOrientation` 重置为 `SCREEN_ORIENTATION_UNSPECIFIED` 导致竖屏设备默认竖屏的问题。
  - 在 `MainActivity.onResume` 与 `TvBoxScreen` 全生命周期中持续锁定 `SCREEN_ORIENTATION_SENSOR_LANDSCAPE`，打开即默认横屏且支持正反横屏自动旋转，不再进入竖屏布局。
