# JTV Android TV 更新日志

## 本次更新
- **修复部分站点提示「该站点暂不可用，请切换其他片源」问题**：
  - 完善跨订阅/聚合源站点定位逻辑，`openVodItem` 与自动换源通道现同时检索 `getSearchableMergedSites` 中的合并站点（按 `siteApi` 与 `siteKey` 精确匹配），不再因跨源找不到站点配置而误判不可用。
  - 扩大详情失败后的自动替补范围：搜索结果替补上限由 4 个提升至 10 个；从首页海报墙/分类页直接点播且主站点无播放线路时，自动跨合并站点并发搜索同名影片并切换可用片源。
- **修复 `Source error (None of the available extractors ... could read the stream)` 播放报错**：
  - 爬虫播放结果解析（`TvBoxSpiderManager.parseSpiderPlayResult`）新增对 `parse=1` / `jx=1` 及网页型地址（`.html` / 视频网站播放页等）的识别，自动交由内置嗅探器/解析前缀处理，不再把网页 HTML 直接送入 ExoPlayer。
  - `ExoPlayer` 遇到无法识别的容器/流格式（`UnrecognizedInputFormatException`）时，自动在后台探测响应头与流前缀：识别为 `#EXTM3U` / `mpegurl` 时自动以 HLS (`APPLICATION_M3U8`) 重试，识别为 `<MPD` / `dash+xml` 时以 DASH (`APPLICATION_MPD`) 重试，识别为 HTML 页面时自动转入 WebView 嗅探；确认失效则平滑切换下一线路或站点，并展示清晰友好的中文提示。
