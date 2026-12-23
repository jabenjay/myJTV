# 更新日志

- 修复 OpenList 等片源在自动或手动切到下一集时误继承上一集播放进度（例如第 14 集看完切到第 15 集后直接从 41 分钟开始播放）的问题：
  - 优化 `TvBoxRepository.normalizeEpisodeKeyForProgress` 的集号提取规则，优先准确识别 `S01E14` / `S01E14v2` / `EP14` / `第14集` 等格式并过滤常见音视频规格后缀（如 `AAC` / `2.0` / `5.1` / `10bit` / `x265` 等）；当文件名包含多个不明确数字时不再盲取最后一个数字，避免不同剧集碰撞到同一个进度键。
  - 保留原有单集记忆：如果目标集确实有过观看记录，切到该集时仍会正常恢复上次进度。
  - 修复片尾自动切集清除上一集进度后，`playEpisode` 仍会再次写入上一集片尾进度的问题（通过 `justClearedEpKey` 拦截重复写入）。
  - 为 `NativeMediaPlayer` 的 `onDispose` 补充 `boundNativeEpKey == latestEpisodeKey` 校验，防止切集瞬间把上一集的进度错写到新剧集下。
