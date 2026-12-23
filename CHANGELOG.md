# 更新日志

- 修复 OpenList 中竖版刮削海报被裁切的问题：`OpenListThumb` 对文件夹/豆瓣海报改用 `ContentScale.Fit` 完整居中展示，不再截断上下画面；横向视频帧缩略图仍保持 `ContentScale.Crop` 铺满显示。
