# JTV Android TV 更新日志

## 本次更新
- **修复首页海报墙上下切换行时光标跑到屏幕外却不翻页的问题**：
  - 改用基于 `homeListState.layoutInfo.visibleItemsInfo` 的可视区域完整性校验（`focusHomeListTarget`）：仅当目标行完全处于可视区域内时直接获焦；若目标行部分被遮挡或位于屏幕外（即使已被预加载），先精准滚动至完全露面再移动焦点，彻底解决「综合」等分类上下键翻页失灵或跳行的问题。
