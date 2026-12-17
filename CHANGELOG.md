# 更新日志

- 修复搜索结束后点击任意搜索结果进入小窗播放界面加载约 1 秒后闪退的问题：
  - 将播放器 `DefaultLoadControl` 缓冲策略调整为适合电视盒子的内存安全配置（`15s..40s`、`24MB` 上限、`8s` 回看缓冲，并关闭 `prioritizeTimeOverSizeThresholds`），避免高码率片源刚起播时无视内存上限导致 OOM/LMK 强杀。
  - 在 `openVodItem` 进入详情与小窗播放时立即取消仍在后台运行的 `activeSearchJob`（含并发测速与详情探测），并重置 `isSearching` / `isProbingMetrics` 状态，减少网络、CPU 与堆内存争抢。
  - 在 `openVodItem` 阶段提前裁剪海报缓存并清理 Coil 内存缓存，为播放器初始化预留更多可用内存。
  - 为 `TvBoxPlayerSection` 的播放器准备、状态读取、进度保存及弹幕位置读取补充 `runCatching` 异常保护，防止界面快速切换时因底层播放器状态变更触发闪退。
