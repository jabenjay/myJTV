## 本次更新

- 修复自动换源或跨站点播放同一集后已选字幕丢失的问题：新增跨站点通用字幕记忆键（`buildCrossSiteEpisodeKey`，去除 `siteKey` 并归一化片名与集号），同时兼容读取旧版带 `siteKey` 的字幕缓存，并在异步加载时校验 `activePlaybackToken` 防止切源竞态覆盖。
