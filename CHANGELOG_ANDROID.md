# JTV Android TV 更新日志

## 本次更新
- **加固弹幕手动绑定后的切集顺延记忆**：
  - 记录手动选定弹幕时的 `lastPickedEpisodeId` 与 `lastVodEpisodeIndex`，切到新集数时若标题/集号匹配意外命中上一集 `episodeId`，自动改用基于上次绑定位置的相对偏移 `lastIdx + (episodeIndex - lastVodEpisodeIndex)` 精确定位下一集弹幕。
  - 修复弹幕剧集过滤正则中 `"sp"` / `"pv"` 子串误伤正常剧集标题的问题（改为独立词边界匹配）。
