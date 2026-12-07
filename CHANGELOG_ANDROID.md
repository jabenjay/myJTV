# JTV Android 更新日志

## 本次更新内容

- **支持「我的云盘｜配置」（`csp_Config` / `spider.jar` 配置型站点）原生弹窗与交互**：
  - 在 `JtvApplication` 中通过 `registerActivityLifecycleCallbacks` 实时追踪前台 `Activity`（`WeakReference<Activity>`），提供 `currentForegroundActivity()`。
  - 在 `TvBoxSpiderManager` 初始化 `spider.jar` 及执行 `detailContent` 前于主线程优先向 `com.github.catvod.spider.Init.init(Context)` 与 `spider.init(...)` 注入真实前台 `Activity`，并反射尝试调用 `Init.setActivity(Activity)`，确保插件内部弹出的原生 `AlertDialog`（网盘开关、网盘排序、扫码二维码等）具备有效 Window Token 且可正常响应遥控器方向键与确认/返回键。
- **云盘/配置类条目无播放线路兼容处理**：
  - 在 `TvBoxScreen` 中识别云盘/配置类站点（站点名含「云盘 / 配置」或 `api` 含 `Config`）及配置类条目（名称/ID 含「网盘 / 登入 / 登录 / 清除 / Cookie / token / 排序」），当 `detailContent` 返回空线路时不再误报「该站点暂不可用，请切换其他片源」。
  - 点击「清除...Cookie/token」（阿里/阿狸、夸克/夸父、UC/优汐、百度/嘟嘟）时同步清理 `TvBoxCloudDriveAuthManager` 本地凭证与爬虫实例并弹出提示。
  - 点击「登入自己网盘」等条目若插件未弹出原生对话框，自动兜底打开内置 `TvBoxCloudDriveLoginDialog` 网盘扫码/凭证配置弹窗。
