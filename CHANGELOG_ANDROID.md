# JTV Android TV 更新日志

## 本次更新
- **修复手动选弹幕后的切集记忆联动**：
  - 在绑定剧集弹幕时同步记录绑定时的弹幕源 ID 与列表集数索引偏移（`indexDelta`），切集至下一集时优先按绑定的弹幕源与集数偏移顺延匹配。
  - 为 `playEpisode` 异步弹幕加载增加 `activePlaybackToken` 校验，防止旧集数请求回写覆盖新集数弹幕。
- **彻底消除暂停与播放时的黑屏闪烁**：
  - 新增 `tv_texture_player_view.xml` 将 `ExoPlayer` 的 `PlayerView` 从 `SurfaceView` 切换为 `TextureView`（并同步将原生 `MediaPlayer` 兜底渲染切换为 `TextureView`），消除 Compose 浮层切换时触发底层 `Surface` 打洞重绘导致的黑屏闪烁。
- **修复弹幕一阵一阵、中间空一段断层的问题**：
  - 放宽 `TvDanmakuRenderView` 滚动弹幕入场窗口（`0.16s` → `2.2s`）与每帧补充上限，避免满屏达到上限后等待空位的后续弹幕被直接丢弃造成长段空白。
