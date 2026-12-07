# JTV 项目交接说明文档（给接手开发的 AI 助手）

本文档用于帮助未参与过前期开发的 AI 助手快速、完整地了解 **JTV** Android TV 应用的当前架构、已完成功能、遥控器交互规范以及关键技术细节，以便无缝继续开发。

---

## 1. 项目基本信息

- **应用名称**：JTV
- **包名 / Namespace**：`com.jaben.jtv`
- **目标平台**：Android TV（Leanback、`sensorLandscape` 横屏、沉浸式全屏、纯 D-Pad 遥控器交互）
- **最小/目标 SDK**：`minSdk = 24`，`compileSdk = 36`，`targetSdk = 36`，Java 17 / Kotlin / Jetpack Compose
- **GitHub 仓库与自更新**：`https://github.com/jabenjay/myJTV`
- **CI 自动构建发布**：`.github/workflows/build-jtv.yml`
  - 支持 `workflow_dispatch` 手动触发，自动读取最新 Release tag 并按 `+0.0.1` 递增版本号，使用 `app/ci-release.jks`（密码 `toolbox_ci_password`）签名打包并发布 GitHub Release。
  - **注意**：打包源码 ZIP 给用户通过 PushGit 导入 GitHub 时，压缩包根目录必须直接是 `.github/`、`app/`、`gradle/`、`settings.gradle.kts` 等仓库根文件，**不要**在外面多套一层 `JTV/` 目录。

---

## 2. 核心目录与模块说明

### 数据与核心引擎 (`app/src/main/java/com/jaben/jtv/data/`)
- **`TvBoxRepository.kt`**：
  - **多仓与订阅解析**：支持主配置、`urls`/`storeHouse` 多仓切换及本地缓存；解析时自动基于配置基准 URL 补全相对路径（`./`、`../`）的 `spider`、`jar`、`ext`（含 `;md5;` 后缀），并将最终 `jar` 直接写入 `TvBoxSite`。
  - **跨仓站点去重**：`siteDedupeSignature` 忽略不同仓库的 `key` 命名差异，按标准化接口地址或 `插件api + ext` 去重，避免重复站点占并发和刷屏。
  - **站点可播性信誉分**：`recordSitePlayOutcome` 持久化记录站点播放成功（`+1`）与 `403/404/444` 失败（`-2`），高可用站与内置直连站优先起跑，失效站延后 `350ms` 起跑。
  - **流式搜片与精度控制**：`searchSitesConcurrently` 限制 `6–10` 并发（`10` 线程固定池，最多 `36` 站：`28` 直连 + `8` 网盘优先 Jar 站），高相关命中（包含完整关键词）随搜随上屏不重排，低相关变体在搜索结束后按严格字符重合率（75%+ 且连续 ≥3 字）过滤后追加到末尾。
  - **豆瓣首页热榜与缓存**：`fetchDoubanHot` 为 12 个分类拉取豆瓣数据（`连续剧`、`电影`、`综艺` 为中国大陆近期热榜 `sort=U` + 最新 `sort=T` 交替聚合），带 6 小时本地磁盘缓存实现冷启动与切榜秒开。
  - **多平台联网联想**：`fetchOnlineTitleSuggestions` 并发请求爱奇艺、腾讯视频、豆瓣联想接口，支持中文与拼音首字母（120 条 LRU 缓存）。
- **`TvBoxSpiderManager.kt`**：
  - 通过 `DexClassLoader` 加载配置中的 `spider.jar`（伪装图头扫描放宽至 4MB，单包上限 40MB，失败冷却 60s），反射调用 `Init.init`（兼容 `Context` / `Application`）与 `Proxy.init()` 启动插件内置 `9978` 本地代理，并支持 XBPQ / XYQ 规则回退。
  - 限制同时运行的 Jar 插件为 `2` 个，支持启动/切源后后台静默预热（`prewarmPlugins`）。
  - `playerContentWithHeaders` 兼容返回数组格式的 `url` 并提取 `header`（`Referer` / `User-Agent` / `Cookie`）透传给播放器。
- **`TvBoxCloudDriveAuthManager.kt`**：支持阿里、夸克、UC、百度四大网盘扫码登录与 Cookie/Token 凭证同步到插件常见读取路径。
- **`PinyinSearchHelper.kt`**：基于 GB2312 区间 + 常见影视多音字映射，支持全字母首字母及 T9 九宫格数字匹配，内置 160+ 热门片名。
- **`LanPushServer.kt`**：局域网手机扫码遥控与推送服务（监听 `9988..9995` 端口，刻意避让 `9978` 给插件 `Proxy` 使用）。
- **`TvBoxDanmakuManager.kt` / `TvBoxPlayerPreferences.kt` / `AppUpdateChecker.kt`**：弹幕搜索与缓存、按片名记忆片头片尾跳过时间及全屏时间/小进度开关、GitHub Release 启动更新检查。

### UI 与界面模块 (`app/src/main/java/com/jaben/jtv/ui/`)
- **`screens/TvBoxScreen.kt`**：
  - 全局根框架、顶栏（`JTV` + 完整多仓源名称不截断 + `影视库` / `搜片` / `源配置` / `设置`）与全局右上角 `94.dp` 窄白边二维码（除全屏外所有页面展示）。
  - 首页 12 分类横向栏 + `最近观看` 横向无限右滑行 + 6 列等比例大海报墙。
  - 详情页（左侧 `275.dp` 16:9 预览小窗仅保留中央加载圈与左下角时长、右侧紧凑简介与操作按钮、下方线路与选集网格）及全屏播放器。
  - 播放器 `httpFactory`：修复了 `BaseDataSource.transferEnded()` 空指针崩溃（通过 `started` 标志严格配对）；重定向后更新 `openedUri` 为 `resp.request.url` 解决 M3U8 切片 404/403；遇 `403`/`444`/`404` 自动回退 `HTTP/1.1` + `okhttp/3.12.11` / `Lavf` / 桌面 UA 重试；自动注入网盘 Cookie/Referer；禁用 `DTS` 源码直通并优先双声道音轨，`AudioTrack` 失败时回退系统 `MediaPlayer`。
  - 弹幕层 `TvBoxDanmakuOverlay`：已解除低同屏上限造成的波次断层，连续流式渲染。
- **`screens/TvSearchPane.kt`**：
  - 左侧：搜索输入框（默认获焦，按确认键唤醒系统输入法，按方向键下跳至 `搜片` 按钮）、全字母/T9 键盘（点击输入后钉住焦点防丢失）、`扫码输入`。
  - 右侧：`历史搜索` 在上、`热搜推荐与首字母联想` 在下（空输入时自动剔除历史词，输入首字母时保留全部精确匹配最多 60 条）；左侧移入右侧时按输入框是否为空分别落到第一条历史或第一条联想。
  - 搜索结果：隐藏左栏，展示 6 列大海报（带下载速度与延迟对称灰底角标），后台继续完成未搜完站点；退出详情后焦点自动回到刚才播放的那张海报。
- **`screens/TvPlayerOverlay.kt`**：全屏控制栏，包含记住上次焦点、右上角 `88.dp` 二维码，以及「显示时间」（右上角 `HH:mm`）、「显示小进度」（左上角 `已播 / 总时长`，不足 1 小时仅显示分秒）开关。
- **`components/TvFocusComponents.kt`**：`TvFocusCard`（支持海报单独传入 `focusScale = 1.05f` 与半透明淡边框）、`TvActionButton`（支持 `marqueeWhenFocused` 选集走马灯）、`TvSingleLineText`（全应用严格单行文本）。

### 配置与资源 (`app/`)
- **`proguard-rules.pro`**：Release 开启了代码压缩，已保留 `com.github.catvod.**`、`okhttp3.**`、`okio.**`、`com.google.gson.**`、`org.jsoup.**`、`com.google.zxing.**`、`androidx.preference.**` 供动态加载的 `spider.jar` 调用。
- **`res/values/themes.xml`**：`Theme.JTV` 为深色，但单独为 `android:alertDialogTheme` / `android:dialogTheme` 指定了纯白底色 `Theme.JTV.LightDialog`，使第三方网盘插件弹出的透明二维码自动带清晰白底。
- **`JtvApplication.kt`**：全局捕获第三方 `com.github.catvod.*` 后台线程未捕获异常记日志，防止插件轮询线程拖垮主进程。

---

## 3. 重点遥控器焦点交互规则（修改代码时请务必保持）

1. **启动/切回首页**：默认焦点落在顶栏 `搜片`；但从详情/播放页按返回退回首页或搜索结果页时，焦点必须恢复到刚才点击播放的那张海报。
2. **首页顶栏与分类栏联动**：
   - 从顶栏任意按钮按下、或从右上角二维码按左/下，焦点落到**当前正在浏览的分类**。
   - 从分类栏任意标签按上，焦点落到顶栏 `搜片`。
   - 光标移动到分类标签上即自动切换海报墙（120ms 防抖），无需再按确认键。
   - 从海报墙最顶排（或最近观看行）按上，回到**当前正在浏览的分类**。
3. **搜片页联动**：
   - 默认光标在输入框，按确认唤醒系统输入法，按下跳到 `搜片` 按钮。
   - 从结果页点击 `返回键盘` 或按返回键回到搜片页时，清空输入框并聚焦输入框。
4. **纯单行原则**：所有按钮、标签文字均需保持 `maxLines = 1, softWrap = false`；超长选集名仅在获焦时启用走马灯。
