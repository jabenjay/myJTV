# JTV 更新日志

## 2026-12-19

- **修复主网盘 JAR 全部初始化失败（补全 `Spider.safeDns()` 兼容方法）**：
  - 根据实机诊断日志，`闪电 • 4K`、`蜡笔 • 4K`、`木偶 • 4K`、`虎斑 • 4K`、`多多 • 4K`、`玩偶 • 4K`、`立播 • 4K` 在 `aa4bef14...` 主网盘 JAR 加载成功后，均因宿主基类缺少静态方法报错：`NoSuchMethodError: No static method safeDns()Lokhttp3/Dns; in class Lcom/github/catvod/crawler/Spider;`。
  - 在 `com.github.catvod.crawler.Spider` 中补齐 `safeDns()`（返回 `Dns.SYSTEM`）、`client()`（复用带 `safeDns()` 与 15s 超时的 `OkHttpClient`）、`action(String)` 及 `proxy(Map<String, String>)`，彻底打通主网盘插件初始化与搜片链路。
