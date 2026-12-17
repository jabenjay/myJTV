# 更新日志

- 彻底修复未观看剧集继承上一集末尾进度并触发连环秒切下一集（如 39 → 40 → 41 → 42）的问题：
  - `TvBoxScreen` 换集前立即停止并清空底层播放器媒体，且 `onPositionUpdate` 强制携带并校验 `episodeKey`，彻底杜绝切集瞬间旧集残余进度写入新集。
  - `TvBoxRepository` 新增 `clearEpisodeProgress` 并在 `saveEpisodeProgress` 中过滤已接近片尾（距离总时长不足 20 秒）的进度，同时优化 `normalizeEpisodeKeyForProgress` 避免季号、年份或中文清晰度标签引发集号碰撞。
  - `TvBoxPlayerSection` 切集时立即重置 `durationMs` 与进度条状态，自动连播下一集增加“当前剧集已正常播放满 5 秒”的保护期，彻底阻止刚切集就秒切下一集的死循环。
  - 新增已污染旧断点的自动自愈机制：进入任意一集加载出真实时长后，若读取到的历史断点超过本集时长或落入片尾最后 20 秒内，自动归零从头播放并清除该条坏断点。
