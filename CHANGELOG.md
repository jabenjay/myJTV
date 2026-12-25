## 本次更新

- 优化 OpenList 选视频文件时的流畅度（`OpenListPane.kt`）：
  - 将 `LazyColumn` / `LazyVerticalGrid` 内每帧重算的视频索引与观看进度查询改为按目录 `remember` 缓存，避免每次遥控器移动焦点都反复执行正则匹配与 `SharedPreferences` 读取。
  - 将远程视频抽帧并发由 `Semaphore(3)` 降为 `Semaphore(1)`，并在获取直链前增加轻微防抖（视频 220ms / 图片 120ms），快速滚过时自动跳过未停留卡片。
  - 将 `OpenListThumb` 中的 `ImageRequest` 改为 `remember` 复用，关闭 `crossfade` 动画并限制解码尺寸为 `320×200`，显著降低电视端 CPU/GPU 渲染压力。
- 保留本轮已完成的遥控中心诊断日志增强（`LanPushServer.kt`：新增 `SYSTEM EXIT REASONS` / `RUNTIME LOGS` 与复制回退）与 OpenList「刷新」按钮状态反馈修复。
