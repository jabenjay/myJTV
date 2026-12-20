# JTV 更新日志

## 2026-12-20

- **修复观看历史续播进度跳回旧时间的问题**：
  - 在 `onPositionUpdate` 调用 `repo.saveWatchHistory(...)` 后同步刷新内存中的 `watchHistory` 状态，解决从播放页返回主页再点击历史记录时仍读取到刚进入时旧进度（如 18 分钟跳回 2 分钟）的问题。
  - 将 ExoPlayer 起播定位改为 `setMediaItem(mediaItem, startPosMs)` + `prepare()`，让 HLS/MP4 在拉取分片前即定位到准确断点时间。
  - 将定时保存间隔从单向 `> 8s` 改为双向 `abs(pos - lastSaved) >= 5s`（回拖进度条也会立即刷新），并在 `ON_PAUSE` / `ON_STOP` / `onDispose` 增加状态与合理性保护，避免播放器尚未就绪时用临时低位置覆盖已保存的真实进度。
