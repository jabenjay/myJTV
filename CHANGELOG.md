# 更新日志

- 修复搜索转圈刚出现 1~3 个结果时闪退的问题：
  - `TvBoxSpiderManager` 为 QuickJS（`.js` 爬虫）与 Chaquopy（`.py` 爬虫）分别创建专属单线程后台调度器（`jsDispatcher` / `pyDispatcher`），并用 `NonCancellable` 保护 `quickJs` 生命周期，修复此前传入多线程 `Dispatchers.IO` 并在超时取消时半路释放 `JSRuntime` 导致的 native `SIGSEGV` 闪退。
  - `TvBoxRepository` 在批量搜索时检测设备实时可用内存（`ActivityManager.MemoryInfo`），低内存电视盒子自动跳过非网盘普通插件（保留全部 HTTP 直连与玩偶哥哥等网盘节点），且批量搜索不再为非网盘站点冷启动 CPython 解释器，避免搜索瞬间内存飙升被系统强杀。
  - `TvBoxScreen` 为海报位图渲染增加 `!isRecycled` 防护；`JtvApplication` 新增致命崩溃堆栈落盘（`last_crash.txt` + `AppLogManager`）以便后续排查。
