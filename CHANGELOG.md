## 本次更新

- 针对 `com.github.catvod.spider.DexNative.getSpider(Object, String)` 原生 `SIGABRT` (`obj == null`) 崩溃新增检测与并发保护（`TvBoxSpiderManager.kt`）：
  - 在加载 JAR 时直接扫描 `classes.dex` 字节检测 `Lcom/github/catvod/spider/DexNative;` 保护壳并记录 `[DEXNATIVE-JAR]` / `[DEXNATIVE-INIT]` 追踪日志（不触发静态初始化）。
  - 对含 `DexNative` 的 JAR 延长 `Init.init` 等待时间并二次确认 `Init.context()` 非空，避免原生 `CallObjectMethod` 收到 `null` 对象触发 `SIGABRT`。
  - 对含 `DexNative` 的 JAR 按 URL 加 `Mutex` 串行化爬虫实例化，防止多线程搜片并发初始化竞争。
  - 将 `classLoaderOrder` 缓存上限从 `5` 提升至 `12`，避免多源搜片过程中回收仍在使用的 JAR `ClassLoader`。
