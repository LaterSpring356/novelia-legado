# Release Process

本文是 Novelia 发布的强制执行清单。发布构建和 GitHub Release 上传由 Gitea Actions 完成，GitHub Actions 不参与构建。

## Remote Model

```text
upstream  HapeLee/legado-with-MD3
origin    本地 Gitea（开发真源、CI、构建和发布控制面）
github    LaterSpring356/novelia-legado（公开源码镜像与 Release 下载页）
```

- 日常开发、CI、`dev`、`stable` 和 tag 都在 Gitea。
- GitHub 只接收经过公共树过滤的 `stable` 和发布 tag。
- 禁止向 GitHub 执行 `git push --all`、`--tags` 或 `--mirror`。
- 发布镜像统一执行：

```powershell
.\scripts\publish-github.ps1 -Tag 0.1.0-beta.5
# 检查输出无误后再执行：
.\scripts\publish-github.ps1 -Tag 0.1.0-beta.5 -Push
```

## 1. Preconditions

- [ ] `dev` 工作区干净。
- [ ] `:app:compileAppDebugKotlin` 通过。
- [ ] `:app:testAppDebugUnitTest` 通过。
- [ ] 资源、Manifest 或 R8 相关改动已执行 `:app:assembleAppDebug`。
- [ ] 手机和平板关键路径已验收。
- [ ] 发布签名 keystore、alias 和密码已离线备份。
- [ ] Gitea Actions Secrets 已配置且权限最小化。
- [ ] Gitea 的 `coui`、`mochi` 私有镜像包含当前固定子模块提交。
- [ ] 全历史 secret scan 无未处理问题。
- [ ] `origin` 指向 Gitea，`github` 指向公开 GitHub 镜像。
- [ ] README、截图、Release Notes 和隐私说明已更新。

## 2. Version and Branch

```text
main       upstream mirror only
dev        integration
stable     release line and GitHub default branch
```

1. 将已验证的 `dev` 批次以 `--no-ff` 合入 `stable`。
2. 在 `stable` 上更新：
   - `app/version.properties`
   - `app/upstream.properties`
   - `CHANGELOG.md`
3. 确认 tag 基础版本与 `app/version.properties` 完全一致。
4. 首个公开版本使用独立 Novelia 版本线，例如 `0.1.0-beta.5`。

## 3. Tag and Build Rules

只接受：

```text
X.Y.Z
X.Y.Z-beta.N
```

- Tag 必须位于 `stable` 的历史上。
- Beta 序号必须连续递增。
- 不能在 CI 中自动创建或推送 tag。
- 不得从 `dev`、`codex/*` 或 `main` 打发布 tag。
- 先推送 Gitea tag；`.gitea/workflows/release.yml` 随即开始构建。
- Gitea 构建会等待 `scripts/publish-github.ps1` 将同一 tag 镜像到 GitHub，然后创建 Release 并上传资产。
- 不重写已发布 tag；需要修复时递增 beta 序号。

## 4. Signing

Release 构建必须使用与历史公开 APK 相同的签名。若签名丢失或更换：

- 老用户无法覆盖升级。
- 必须发布明确迁移说明。
- 不允许静默更换签名。

Gitea Actions Secrets 需要：

- `SIGNING_KEY`：JKS 文件的 Base64，不带换行
- `KEYSTORE_PASSWORD`
- `KEY_ALIAS`
- `KEY_PASSWORD`
- `GH_RELEASE_TOKEN`：仅用于创建 GitHub Release 和上传资产
- `UI_MIRROR_TOKEN`：只读访问 Gitea 私有 UI 子模块镜像

`SIGNING_KEY`、密码和 token 不得提交到仓库。Release 工作流会在上传前验证 APK 证书。

Telegram 通知不属于当前发布阻断条件。

## 5. Release Artifacts

每个 GitHub Release 必须同时包含：

- ABI 拆分 APK
- universal APK
- R8 mapping
- `novelia-<tag>-source.zip`（必须包含 root 与三个 UI fork 子模块源码，排除 `plans/`）
- `novelia-<tag>-source.zip.sha256`
- 全部资产的 SHA-256 汇总文件
- 用户可读 Release Notes

Release Notes 至少包含：

- 用户可见变化
- 已知问题
- tag 和完整 commit
- 对应源码链接
- 上游基线 commit
- 构建来源和签名证书指纹
- 升级/签名注意事项

## 6. Post-release Verification

- [ ] 下载 arm64 APK 并从上一版本覆盖安装。
- [ ] 验证登录、书架、阅读、搜索、备份和恢复。
- [ ] `apksigner verify` 通过。
- [ ] Release 的 tag、commit、源码归档和 APK 一致。
- [ ] 应用内“关于 > 源代码”指向正确 tag。
- [ ] 若发现阻断问题，优先发布 hotfix，不重写已发布 tag。
