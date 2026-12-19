# JTV 更新日志

## 2026-12-19

- **播放缓冲策略优化（缓解播放几秒就转圈卡顿循环）**：
  - 将 `TvBoxScreen` 的 ExoPlayer `DefaultLoadControl` 调整为 `30s..60s` 预缓冲、起播 `1.5s`、卡顿恢复缓冲 `5s`、上限 `48MB`、回看缓冲 `10s`，并开启 `setPrioritizeTimeOverSizeThresholds(true)`，避免高码率或抖动节点因 `24MB` 字节上限过早停止预加载、以及恢复缓冲仅 `3s` 导致的“放几秒→转圈→再放几秒”循环。
