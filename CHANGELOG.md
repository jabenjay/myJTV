# 更新日志

- 修复 OpenList 点击「刷新」按钮报权限错误导致失败的问题：当 `/api/fs/list` 携带 `refresh=true` 返回 `401`/`403` 时，自动重新登录刷新 Token 重试；若账号本身未开启「强制刷新」权限，则自动回退 `refresh=false` 正常拉取最新目录列表。
