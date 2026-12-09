# JTV Android TV 更新日志

## 本次更新
- **修复按钮边框错位与文字未居中问题**：
  - 修复 `TvFocusComponents.kt` 中 `TvFocusCard` 将玻璃高光与边框挂载在内层自适应 `Box` 导致 `fillMaxWidth` / `weight(1f)` 按钮出现“内层小边框套在按钮中间、文字偏左”的视觉错位问题。
  - 将边框与液态玻璃高光直接应用到外层主容器，并设置 `contentAlignment = Alignment.Center`，使所有按钮边框完整贴合外边缘且文字严格居中。
