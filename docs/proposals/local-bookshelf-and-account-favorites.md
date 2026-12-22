# 退出阅读时确认「加入书架」后找不到书，希望分开显示本地书架和账号收藏

### 复现步骤

1. 打开一本尚未加入书架的 Novelia 小说，进入正文阅读。
2. 退出阅读器，在「是否加入书架」弹窗里点「是」。
3. 回到书架，找不到刚加入的书。

### 源码里看到的行为

在 `0.1.0` 中，退出弹窗确认后会把当前阅读对象保存到本地，并移除临时书标记。作品详情页里的「加入书架」则会在登录时写入 Novelia 账号收藏。两个入口都叫「加入书架」，但退出弹窗保存的书可能没有地方可见。[退出弹窗的保存逻辑](https://github.com/LaterSpring356/novelia-legado/blob/7060ad2/app/src/main/java/io/novelia/app/ui/book/read/ReadBookViewModel.kt#L2661-L2681) · [详情页收藏逻辑](https://github.com/LaterSpring356/novelia-legado/blob/7060ad2/app/src/main/java/io/novelia/app/ui/book/info/BookInfoViewModel.kt#L752-L799)

按源码推断，文库小说保存的是当前分卷，书架查询的是整部作品。网文即使暂时在「全部」里出现，如果账号没有收藏它，后续云同步也可能移除这条本地记录。[文库书架查询](https://github.com/LaterSpring356/novelia-legado/blob/7060ad2/app/src/main/java/io/novelia/app/data/dao/BookDao.kt#L347-L351) · [云书架同步逻辑](https://github.com/LaterSpring356/novelia-legado/blob/7060ad2/app/src/main/java/io/novelia/app/data/novelia/NoveliaShelfSync.kt#L117-L145)

### 建议

能否在书架侧边栏分出 **「本地书架」** 和 **「账号收藏」** 两个入口？

- **本地书架**显示在这台设备上主动加入的书。退出弹窗可以写成「加入本地书架」，确认后立即可见。文库按整部作品展示，并保留读到的分卷和位置。
- **账号收藏**继续显示 Novelia 账号的收藏及分组。刷新账号收藏时保留本地书架里的书。需要跨设备同步的书，可以继续从作品详情页收藏。
