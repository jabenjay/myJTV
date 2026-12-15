# Changelog

## 本次更新

- 修复切集（如从第 37 集切到从未看过的第 38/39 集）时把上一集 40 多分钟进度错误继承/写入新集的问题
- 根因与修复：`playEpisode` 切换集数时先将 `currentEpisodeIndex` 改为新集，紧接着 `DisposableEffect` 的 `onDispose` 与轮询协程在播放器尚未完成 `setMediaItem` 切换前读取到上一集的 `currentPosition` 并通过 `latestOnPositionUpdate` 写入了新集；现已在切换前先行保存旧集进度，`onDispose` 严格校验 `episodeKey` 与 `streamUrl` 一致才允许保存，轮询仅在底层播放器已绑定新 `streamUrl` 后才上报进度
- 同步优化集数提取逻辑（`normalizeEpisodeKeyForProgress`），优先识别 `第X集` / `EPX` 并忽略 `4K`、`1080P`、`H265` 等画质数字干扰
