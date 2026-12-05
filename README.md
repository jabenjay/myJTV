# JTV (Android TV 专版影视)

JTV 是专为 Android TV 与电视盒子打造的大屏影视应用（包名：`com.jaben.jtv`），支持纯遥控器 D-Pad 操作、首字母拼音/T9 联想搜片、局域网手机扫码推送、多源聚合测速与增量重排、XBPQ/XYQ/Jar 爬虫解析、弹幕渲染与剧集本地缓存。

## 核心特性

- **Android TV 规范适配**：声明 `LEANBACK_LAUNCHER` 与 TV Banner，主界面锁定横屏沉浸式显示，零触屏依赖。
- **纯遥控器交互与焦点记忆**：支持 D-Pad 方向键、OK 键、菜单键与返回键；获焦控件具备高亮边框与 `1.05x` 微放大动效，切换 Tab / 关闭弹窗 / 返回列表自动恢复原焦点。
- **TV 端搜索与局域网推送**：内置 26 字母 / T9 九宫格首字母联想键盘；启动后自动开启局域网 HTTP 服务（默认 `:9978`），手机扫码即可推送搜索词、影视源配置 URL、弹幕关键词或直链播放。
- **高稳定播放与大屏增强**：支持硬件解码失败自动回退软件解码（`c2.android.*` / `OMX.google.*`）、M3U8 广告切片过滤、片头/片尾跳过秒数记忆、自动连播下一集与低内存盒子缓存优化。

## 本地编译

使用 JDK 17 与 Gradle 8.11.1+：

```bash
gradle assembleRelease
```

输出产物位于 `app/build/outputs/apk/release/`。也可直接通过 `.github/workflows/build-jtv.yml` 在 GitHub Actions 中手动触发构建并发布 Release。
