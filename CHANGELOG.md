# 更新日志

- 修复 `TvBoxScreen.kt` 缺失 `import com.jaben.jtv.data.OpenListPosterScraper` 导致的 Release 编译报错（`Unresolved reference 'OpenListPosterScraper'` 与 `Argument type mismatch`）。
- 保留本轮全部改动：OpenList 封面刮削器、持久化 `filesDir/openlist_thumbs` 缩略图缓存、播放期硬解避让与防闪退优化、目录返回精准焦点记忆。
