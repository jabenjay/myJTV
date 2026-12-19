# JTV 更新日志

## 2026-12-19

- **修复主网盘 JAR 下载失败（SSL 握手异常 / 单斜杠地址）与末尾数字季号搜空问题**：
  - 修复嵌套 GitHub 代理地址中协议头被折叠为单斜杠（如 `https://ghfast.top/https:/raw.githubusercontent.com/...`）导致 `SSLHandshakeException` 的问题。
  - 在 `TvBoxSpiderManager` 新增 `buildMirrorCandidates`：自动解包已带 `ghfast.top` 等前缀的 GitHub 链接，优先改走实测可用的 `gh-proxy.com` / `gh-proxy.org` 多镜像回退下载（直接解决 `aa4bef14...` 主网盘 JAR 中蜡笔、闪电、虎斑、木偶、多多、玩偶 • 4K、立播 • 4K、盘搜 • 搜索全部加载失败的问题）。
  - 扩展主剧名回退规则：原词带末尾 1–2 位数字季号（如“铁齿铜牙纪晓岚2”“庆余年 2”“流浪地球2”）返回空列表时，自动去掉末尾数字季号并用主剧名重试一次，不误伤“1917”“749局”等纯数字/非尾数片名。
