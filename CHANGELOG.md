# Changelog

所有用户可见变化记录在此文件。发布时以对应 Git tag 和 GitHub Release 为准。

## 0.2.0

- 退出阅读器“加入书架”统一到账号收藏链路，支持选择收藏夹并刷新本地书架。
- 修复 Mochi 更多操作面板停靠及配置列表宽度。
- 恢复阅读器顶栏动作配置与更多操作菜单。
- 修复液态进度滑块取消与预览去重。
- 增强备份/恢复校验与失败汇总。
- 修复透明主题滚动残影、息屏及后台朗读后的深浅色恢复。
- 阅读菜单配置迁入 DataStore。
- 兼容 AI 模型列表对象型 `context_window` 等字段。
- 修复带图片标记的无扩展名图片渲染。
- 修复登录态网络异常、详情 429 重试与刷新令牌持久化。

## 0.1.0-beta.5

- 发布构建、签名、APK/源码打包和 GitHub Release 上传迁移到 Gitea Actions。
- GitHub Actions 工作流已移除；GitHub 只保留公开源码镜像与 Release 下载。
- 修复 AndroidX 测试依赖 `concurrent-futures` 1.1.0 / 1.2.0 冲突。

## 0.1.0-beta.4

- 修复 Auto Release workflow 的 YAML 步骤顺序错误，恢复 GitHub Actions 手动/tag 发布能力。
- 应用功能与 `0.1.0-beta.1` 相同。

## 0.1.0-beta.3

- 修复 GitHub Actions 标准 runner 因 Gradle/Kotlin daemon 总内存超过 16 GiB 而丢失通信的问题。
- Release CI 使用 6 GiB Gradle heap、4 GiB Kotlin daemon、2 个 worker 和 60 分钟 job 上限。
- 应用功能与 `0.1.0-beta.1` 相同。

## 0.1.0-beta.2

- 修复 GitHub Actions 发行构建在默认 15 分钟限制内被取消的问题；Release job 现在显式允许 60 分钟构建时间。
- 应用功能与 `0.1.0-beta.1` 相同。

## 0.1.0-beta.1

计划中的首个公开 Beta。日期、tag 和最终文件在 Release 创建时确定。

### Added

- 首页最近阅读支持最多 8 本书的 3D 轮播，并使用封面主色作为强调色。
- 首页与书架可分别选择隐藏、立体书架、斜列封面三种顶部展示样式。
- 无封面书籍使用新的文字封面，展示来源、书名、作者、书脊强调线和“文”字水印。
- 缓存维护新增孤立缓存恢复预览、冲突保护、私密书授权门槛和 busy 状态协调。
- TXT/EPUB 导出新增文件完整性检查、未完成章节统计和缺图提示。
- 朗读支持更高倍速：系统 TTS 最高 8.5×，HTTP 播放器上限跟随 Media3。
- 全局电纸书模式可在外观设置中统一控制主题、分页和正文渲染。
- 书架支持按本地文件大小排序。

### Changed

- 同步 AGP 9.5.3、COUI、Miuix、Mochi 目标版本及 Android compileSdk 37.2。
- 阅读会话改为按 `bookUrl` 隔离，同名同作者副本不再共享阅读进度。
- 页面颜色统一使用项目主题令牌，改善 Material 3、Miuix、Mochi、COUI、OxygenX 一致性。
- 书内链接跳转后会保留原阅读位置，返回时恢复原页。

### Fixed

- 修复同名同作者书籍互相覆盖阅读进度。
- 修复朗读媒体面板在段落/章节模式下显示错误控制项。
- 修复无封面书籍回落到随机默认封面并叠印书名的问题。
- 修复 Miuix/COUI 书架顶栏标题截断、正文透顶栏和操作入口缺失。
- 修复缓存恢复可能覆盖已有章节缓存的问题。
