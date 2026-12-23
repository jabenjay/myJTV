# 更新日志

- 优化在线搜索片源的流媒体缓冲与重连策略：
  - 将 `ExoPlayer` `DefaultLoadControl` 缓冲窗口由 `30s–60s`（`48MB`）提升至 `60s–120s`（`80MB`），`backBuffer` 扩至 `20s`，起播缓冲 `2s`、卡顿恢复缓冲 `8s`，显著减少弱网/波动 CDN 下的频繁二次缓冲。
  - 为 `DefaultMediaSourceFactory` 新增快速重连策略（`DefaultLoadErrorHandlingPolicy`，最多 4 次，退避 `0.6s → 1.2s → 2.2s → 3s`），缩短单个 `.ts` 分片卡死后的恢复时间。
  - 将播放器 `OkHttp` 连接超时由 `12s` 收紧至 `8s`、读取超时由 `25s` 收紧至 `15s`，并将连接池扩至 `24 连接 / 120s` 保活，提升 HLS 连续拉流效率。
