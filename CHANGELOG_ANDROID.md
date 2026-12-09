# 更新日志 (Android)

## 本次更新
- **修复弹幕切集不自动切换下一集的问题**：
  - 修复 `TvBoxDanmakuManager` 中 `extraRegex` 的词边界转义错误（`\bpv\b|\bsp\b`），避免特辑/预告过滤失效导致剧集偏移。
  - 优化连续剧集锚点顺延逻辑：优先在正片列表 `regularEps` 中按集数差值顺延，防止跳集或卡在上一集。
  - 优化 `extractEpisodeNumber` 集数提取，过滤 `YYYYMMDD` / `YYYY-MM-DD` 日期干扰，避免误判固定数字。
  - 在 `playEpisode` 切集时同步清空旧弹幕与标签，并在 `TvDanmakuRenderView.updateComments` 中重置活跃弹幕索引与时钟状态，彻底避免旧集弹幕残留。
  - 播放控制栏「搜弹幕」按钮新增当前匹配弹幕集数标签显示，便于核对当前弹幕集数。
