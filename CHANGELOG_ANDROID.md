# JTV Android 更新日志

## 本次更新内容

- **手机遥控与配置中心支持自定义推送名称**：
  - 在 `LanPushServer` 网页端「推送新影视源 / 多仓接口」卡片中新增订阅名称输入框（可选，留空时默认使用「手机推送源」），并在 `/api/config` 接口与 `LanPushEvent.ConfigUrl` 中透传 `name` 字段。
  - 在 `TvBoxScreen` 接收手机推送配置时优先使用用户填写的订阅名称并给出对应提示，便于区分多个推送源。
- **修复分类海报墙图片加载异常与并发阻塞**：
  - 为 `tvBoxPosterOkClient` 补充全信任 SSL/TLS 配置，兼容自签或特殊证书图床；放宽单张海报体积上限至 4MB 并补充标准图片 `Accept` 请求头。
  - 在 `TvBoxPosterImage` 中解析并剥离 TVBox 常见的 `@Referer=` / `@User-Agent=` / `@Cookie=` URL 后缀并转换为真实请求头；`http://` 图片优先直连 HTTP 再回退 HTTPS，避免无效 TLS 握手超时拖慢加载。
  - 将海报抓取信号量提升至 8 并发，并改用支持协程取消的异步 `OkHttp` 调用（页面滚动或切换分类时立即取消在途请求），避免慢源长期占满并发名额导致全墙空白。
- **增强联网拼音首字母与全拼搜片联想**：
  - `TvBoxRepository.fetchOnlineTitleSuggestions` 升级为 5 路公开影视联想接口并发查询：爱奇艺移动端（`?if=mobile&key=`，原生支持拼音首字母）、腾讯视频 Smartbox、优酷/搜库（`tip.soku.com`）、芒果 TV 与豆瓣影视，并补充全信任 SSL/TLS 与标准请求头。
  - `TvSearchPane` 增加联网联想状态提示，缩短防抖延迟至 160ms。
- **补齐 B 站 / DASH（`.mpd` / `data:application/dash+xml`）流媒体播放支持**：
  - 在 `libs.versions.toml` 与 `app/build.gradle.kts` 新增 `androidx.media3:media3-exoplayer-dash`，解决 B 站等爬虫返回 DASH MPD 流时报错 `None of the available extractors could read the stream` 的问题。
  - `TvBoxSpiderManager.parsePlayerJsonWithHeaders` 支持解析 `data:application/dash+xml;base64,...` 播放地址；`TvBoxScreen` 自动为 `.mpd` 与 `data:application/dash+xml` 绑定 `MimeTypes.APPLICATION_MPD`，并为 `bilivideo.com` 自动补充 `Referer: https://www.bilibili.com/`。
- **修复全订阅与多仓并发搜索遗漏，放宽 Python 爬虫冷启动超时**：
  - 移除 `collectHttpDirectSites` 中 `result.size < 20` 的前置拦截，确保聚合搜索时无论当前订阅有多少站点，都会并发拉取并去重汇总**所有订阅与多仓线路**下的可搜索站点。
  - 将 `searchSitesConcurrently` 并发搜索站点上限从 36 提升至 80（直连/规则/Python/JS 上限提升至 64），并将 `.py` 爬虫单站搜索超时放宽至 11 秒以兼容 Chaquopy 首次冷启动与脚本下载耗时。
- **本地去重汇总站点配置文件 & 播放中后台持续搜源动态换源**：
  - `TvBoxRepository` 新增本地去重汇总配置文件 `tvbox_merged_sites.json`（`rebuildMergedSitesConfig` / `getSearchableMergedSites`）：APP 启动及每次新增/加载订阅源或多仓时，后台自动比对全部订阅与多仓线路并按站点地址/插件签名去重持久化；搜索时直接读取本地汇总库，秒级启动且不重复、不遗漏。
  - `searchSitesConcurrently` 采用温和并发（4~6 线程），首批结果到达即可点击播放，后台继续搜索剩余站点并持续测速；`TvBoxScreen` 实时将后台新搜出的同片名结果与延迟/速度同步至播放页「换源」列表，播放卡顿时可随时切到延迟最低、速度最快的片源。
- **修复网盘站点（玩偶/四盘/橙/木偶等 JAR 爬虫）在全网聚合搜索中被超时截断的问题**：
  - 将网盘优先站点与直连快站、Python/JS 站点统一按优先级排入第一波并发队列（不再排在全部 HTTP 站点末尾等待）。
  - 将 `searchSitesConcurrently` 后台持续搜索总窗口从 10 秒放宽至 45 秒，单 JAR 站点首次加载超时放宽至 12 秒，确保温和并发下所有网盘与插件站点都能在后台完整跑完并实时补充结果。
- **进入影视界面自动全量刷新合并所有订阅与多仓、预热网盘 JAR 插件**：
  - `collectHttpDirectSites` 与 `rebuildMergedSitesConfig` 新增 `forceRefreshAll`，每次进入影视界面及增删改订阅时自动并发拉取全部订阅（含用户新增订阅与多仓子线路）并去重更新本地 `tvbox_merged_sites.json`（上限提升至 600 站）。
  - 汇总完成后自动后台预热网盘 JAR 插件（`prewarmMergedCloudSpiders`），`TvBoxSpiderManager` 兼容 2 参/3 参/1 参 `searchContent`，单 JAR 搜索超时放宽至 18 秒、后台总搜索窗口放宽至 60 秒，提升玩偶/四盘/橙等网盘站搜片命中率。
- **弹幕渲染与设置调节流畅度全面优化**：
  - `TvBoxDanmakuOverlay` 改用 `positionProvider` + `withFrameNanos` 浮点高精度插值与平滑追帧，消除 250ms 重组跳变导致的弹幕一顿一顿现象。
  - 将弹幕文本宽度测量与防重叠轨道分配移至 `Dispatchers.Default` 后台线程异步完成，并用 GPU 友好的双层描边填充绘制替代高开销的 `setShadowLayer` 实时模糊阴影，大幅降低弹幕出现时的主线程与渲染卡顿。
  - `TvBoxDanmakuStyleDialog` 新增本地草稿态与 140ms 防抖保存，左右调节透明度、字号、显示区域、速度、时间偏移进度条即时响应无卡顿。
- **全屏无控制栏快进/快退极简进度条 & 全屏加载转圈动画**：
  - 全屏模式下控制栏隐藏时按左右键快进/快退，底部仅弹出极简进度条与 `当前时间 / 总时长` 提示（不遮挡画面、不弹出完整菜单）。
  - 修正全屏模式下播放器缓冲加载时居中转圈动画未显示的问题（仅在实际加载缓冲时显示）。
- **新增「根据日落时间自动切换明暗主题」与多套暗色/亮色主题色**：
  - 新增 `TvThemeManager` 与 `TvThemePreset`：提供 **4 款暗色主题**（深海幽蓝、暗夜紫罗兰、极光墨绿、黑金琥珀）与 **4 款亮色主题**（晴空蔚蓝、青柠薄荷、暖阳米白、淡雅丁香）。
  - 在「设置」弹窗（`TvAppSettingsDialog`）新增「主题与外观」配置区，默认开启「根据日落时间自动设置明暗主题」（按季节日出/日落时间自动切换，并支持分别挑选日间亮色与夜间暗色主题；关闭后可直接任选当前主题）。
