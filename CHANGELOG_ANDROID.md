# JTV Android 更新日志

## 本次更新内容

- **本地 Python (`.py`) 爬虫引擎（Chaquopy 17.2.0 / Python 3.11）**：
  - 集成 Chaquopy 插件并预置 `requests`、`beautifulsoup4`、`pycryptodome`、`lxml` 依赖，保留 `arm64-v8a` 与 `armeabi-v7a` ABI 兼容。
  - 新增 `app/src/main/python/base/spider.py`（实现 TVBox 标准 `Spider` 基类与网络/HTML/正则/缓存/代理工具方法）与 `app/src/main/python/py_spider_runner.py`（动态加载 `.py` 爬虫、按 `(script_path, ext)` 缓存实例、自动适配 2 参/3 参 `searchContent` 与 `playerContent`）。
  - `TvBoxSpiderManager` 增加线程安全懒加载初始化与 `.py` 脚本缓存（`codeCacheDir/tvbox_py_spiders/`，支持 GitHub 镜像加速回退）。
- **本地 QuickJS (`.js` / `drpy2` / `__JS_SPIDER__`) 爬虫引擎（`quickjs-kt:1.0.15`）**：
  - 新增 `app/src/main/assets/tvbox_drpy_runner.js` 桥接层，提供 `req`/`request`/`fetch`、`local.get/set`、`atob`/`btoa`、`urljoin`、`urlencode` 与 `pdfa`/`pdfh`/`pd`/`jsp` 选择器，同时兼容现代 `__JS_SPIDER__`（自动剥离 `import` 并转换 `export default`）与经典 `drpy2` `var rule` 规则对象。
  - `TvBoxSpiderManager` 通过 `quickJs(Dispatchers.IO)` 注入同步 HTTP 桥接 `__jools_req`（底层基于 `HttpURLConnection`），并缓存 `.js` 脚本至 `codeCacheDir/tvbox_js_spiders/`。
- **站点识别与业务全链路接入**：
  - `TvBoxSite` 新增 `isPythonSpider` 与 `isJsSpider` 判定属性，在 `isHttpDirectSupported` 中排除 `.py`/`.js` 脚本站点并在 `isAnySupported` 中纳入支持。
  - `TvBoxRepository`（首页、分类、并发聚合搜索、单站搜索、详情、播放解析）与 `TvBoxScreen` 播放流程全面接入 `.py` 与 `.js` 站点调度。
- **工程配置与 CI 构建**：
  - 补充 `app/proguard-rules.pro` 对 Chaquopy 与 QuickJS 的 Release 混淆保留规则。
  - 更新 `.github/workflows/build-jtv.yml`，在 JDK 17 后新增 Python 3.11 环境配置以支持云端 CI 构建。
  - 升级 Kotlin 至 `2.4.10` 以匹配 `quickjs-kt:1.0.15` 的二进制元数据版本并保持与 Gradle `8.11.1` / AGP `8.9.1` 兼容。
