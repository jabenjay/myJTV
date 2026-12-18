# 更新日志

- 彻底修复搜片刚出 1~2 个结果即无报错直接闪退、且网盘结果出得慢的问题：
  - 根据真机搜片追踪日志定位到根因：并发搜索中命中了 `*Guard` / `csp_Wex*` 加固壳爬虫（如 `csp_WoGGGuard`、`csp_WexAiYueYueGuard`、`csp_MyDriveGuard` 等，其在非原版壳环境中会触发反寄生强杀进程或原生崩溃）、配置工具站（如 `阿里｜设置token (csp_KungFu404)`），以及同时冷启动 5 个 `.py` 网盘脚本拖慢全机并挤占 JAR 加载通道。
  - `TvBoxRepository` 新增 `isUnsafeOrConfigSearchSite` 过滤，在批量并发搜片中自动跳过 `*Guard` / `csp_Wex*` 加固壳与配置/Token 工具站，且批量搜片优先直连无壳主力 JAR 网盘源（完整保留 `玩偶 • 4K (csp_Wogg)`、`玩偶哥哥┃4K弹幕 (csp_WoGG)`、`木偶`、`蜡笔`、`闪电`、`虎斑`、`多多`、`米盘`、`夸搜`、`易搜`、`盘搜`、`立播` 等），跳过冷启动重型 `.py`/`.js` 脚本，既消除进程强杀闪退，又大幅提升网盘资源出结果速度。
  - 在 `last_search_trace.txt` 补充每个插件的 `[DONE]` 完成记录，便于进一步追踪耗时与稳定性。
