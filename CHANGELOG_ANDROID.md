# JTV Android TV 更新日志

## 本次更新
- **修复全屏播放时点击暂停 / 继续播放画面闪黑的问题**：
  - 为 `PlayerView` 配置透明快门背景（`setShutterBackgroundColor(Color.TRANSPARENT)`）与画面帧保留（`setKeepContentOnPlayerReset(true)`），消除状态切换瞬间的黑帧闪烁。
  - 移除弹幕视图额外强制开启的离屏 FBO 层（`LAYER_TYPE_HARDWARE`），避免与底层 `SurfaceView` 合成穿孔冲突导致暂停/恢复时黑屏闪一下。
  - 消除 `LaunchedEffect(userPaused)` 中的重复 `doPause()`/`doPlay()` 调用。
- **Apple TV 外观主题、手机控制台与原生弹幕引擎**：
  - 含新增「苹果极光」「冰川银雾」主题、胶囊按钮与焦点微光、手机端长按编辑订阅源及原生 `Choreographer` 弹幕引擎。
