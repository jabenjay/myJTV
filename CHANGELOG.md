# 更新日志

- 将 OpenList 视频缩略图缓存目录从 `cacheDir` 迁移至持久化的 `filesDir/openlist_thumbs`，关机/重启或系统清理缓存后缩略图依然秒开，不再重复请求网络加载。
- 优化后台抽帧性能：在 Android 8.1+ 上改用 `getScaledFrameAtTime(320×180)` 直接解码缩略图帧（替代全分辨率解码），增加 8 秒超时保护与 24 小时失败负缓存（`openlist_thumb_miss_cache`），避免无效文件反复阻塞队列。
- 新增 `OpenListThumbThrottle` 播放期硬解避让机制：并将 `openListThumbSemaphore` 并发从 `2` 收敛至 `1`；点击播放进入播放器前立即同步暂停后台 `MediaMetadataRetriever` 抽帧，避免在电视盒子上与 `ExoPlayer` 争夺硬件解码器与内存，解决播放后操作控制按键卡顿及闪退问题。
