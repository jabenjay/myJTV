# 更新日志

- 新增 `OpenListPosterScraper` 零配置影视封面刮削器（直连豆瓣 `subject_suggest`，无需 API Key），自动清洗文件名与父文件夹名（剥离分辨率、编码、压制组、集数及后缀），支持 `S01/E01` 等纯集数文件自动回退到父目录片名匹配。
- 新增内存 + `SharedPreferences` 持久化缓存（未命中结果 24 小时负缓存，并发限流 `Semaphore(2)`），避免浏览大目录时重复请求。
- OpenList 文件夹与视频缩略图优先展示刮削到的高清封面（自动附加豆瓣 `Referer` 防盗链）；若未匹配到封面，视频仍自动回退至原有的本地视频帧缩略图。
- 观看历史自动为缺失封面的记录（含 OpenList 网盘影片）后台刮削封面并持久化保存（`TvBoxRepository.updateWatchHistoryPic`），在首页历史横排与「观看历史」弹窗中同步显示封面缩略图。
