# 更新日志 (Android)

## 本次更新
- **修复选集按钮超长文字走马灯不滚动**：在 `TvActionButton` 获焦且启用走马灯时，将文本溢出模式由 `TextOverflow.Ellipsis` 切换为 `TextOverflow.Clip`，并配置 `basicMarquee(initialDelayMillis = 150, velocity = 48.dp)`，超长集名获焦即可顺滑滚动完整预览。
- **修复搜索结果页停留一段时间后闪退**：
  - `probeSearchResultsMetrics` 后台测速仅针对 HTTP 直连站点执行，不再在搜索结果页触发第三方 `spider.jar` 插件初始化及 `.so` 下载，避免原生/主线程异常导致闪退。
  - 海报下载流增加 3MB 硬上限流式截断，并将并发信号量由 8 降至 4，防止搜索结果页大量海报同时加载或遇到异常大响应体时引发电视盒子 OOM 闪退。
- **静默隐藏第三方插件顶部进度条浮层（如 `正在下载 MyCrypto so` / Go 代理）**：
  - 在 `MainActivity` 根视图与内容容器安装 `OnHierarchyChangeListener`，自动静默隐藏第三方 `spider.jar` 动态注入的顶部下载/加载进度条浮层，使其在纯后台以低线程优先级静默完成，不遮挡画面、不抢占焦点、不引起界面卡顿。
