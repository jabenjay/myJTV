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
