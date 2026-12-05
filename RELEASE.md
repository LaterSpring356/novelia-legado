# Release Process

本文是 Novelia 发布的强制执行清单。发布构建由本机执行 `scripts/release-local.ps1`，完成后直接上传 GitHub Release。Gitea Actions 只保留 CI 和手动发布入口，不再对 tag 自动构建。

## Remote Model

```text
upstream  HapeLee/legado-with-MD3
origin    本地 Gitea（开发真源、CI 和 tag 真源）
github    LaterSpring356/novelia-legado（公开源码镜像与 Release 下载页）
local     本机发布执行器（Windows + JDK 21 + Android SDK）
```

- 日常开发、CI、`dev`、`stable` 和 tag 都在 Gitea。
- GitHub 只接收经过公共树过滤的 `stable` 和发布 tag。
- 禁止向 GitHub 执行 `git push --all`、`--tags` 或 `--mirror`。
- 发布镜像统一执行：

```powershell
.\scripts\publish-github.ps1 -Tag 0.1.0-beta.9
# 检查输出无误后再执行：
.\scripts\publish-github.ps1 -Tag 0.1.0-beta.9 -Push
```

## 1. Preconditions

- [ ] `stable` 工作区干净。
- [ ] `:app:compileAppDebugKotlin` 通过。
- [ ] `:app:testAppDebugUnitTest` 通过。
- [ ] 资源、Manifest 或 R8 相关改动已执行 `:app:assembleAppDebug`。
- [ ] 手机和平板关键路径已验收。
- [ ] 发布签名 keystore、alias 和密码已离线备份。
- [ ] 本机 JDK 21、Python 3.11+ 和 Android SDK 37 可用。
- [ ] `origin` 指向 Gitea，`github` 指向公开 GitHub 镜像。
- [ ] GitHub token 可由 `GH_RELEASE_TOKEN` 或 Git Credential Manager 提供。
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
4. 使用独立的 Novelia 版本线，例如 `0.1.0-beta.9`。

## 3. Tag and Local Build Rules

只接受：

```text
X.Y.Z
X.Y.Z-beta.N
```

- Tag 必须位于 `stable` 的历史上。
- Beta 序号必须连续递增。
- 不能在 CI 中自动创建或推送 tag。
- 不得从 `dev`、`codex/*` 或 `main` 打发布 tag。
- 先在 Gitea 创建并推送 tag，再用 `publish-github.ps1 -Push` 镜像同一 tag 到 GitHub。
- 在对应 tag 的干净本地检出上运行：

```powershell
$env:NOVELIA_KEYSTORE_PATH = "C:\path\to\legado.jks"
$env:NOVELIA_KEYSTORE_PASSWORD = "..."
$env:NOVELIA_KEY_ALIAS = "legado"
$env:NOVELIA_KEY_PASSWORD = "..."

.\scripts\release-local.ps1 -Tag 0.1.0-beta.9
```

- `release-local.ps1` 会准备 UI fork、执行 Release/R8、验证签名、生成源码归档与校验和，并上传 GitHub Release。
- 只打包不上传时追加 `-SkipUpload`。
- `.gitea/workflows/release.yml` 仅保留手动运行入口，避免 7 GiB runner 自动超时。
- 不重写已发布 tag；需要修复时递增 beta 序号。

## 4. Signing

Release 构建必须使用与历史公开 APK 相同的签名。若签名丢失或更换：

- 老用户无法覆盖升级。
- 必须发布明确迁移说明。
- 不允许静默更换签名。

本机发布使用以下环境变量：

- `NOVELIA_KEYSTORE_PATH`
- `NOVELIA_KEYSTORE_PASSWORD`
- `NOVELIA_KEY_ALIAS`
- `NOVELIA_KEY_PASSWORD`
- `GH_RELEASE_TOKEN`（可选；缺省时从 Git Credential Manager 读取）

签名材料不得提交到仓库。发布脚本会验证 APK 证书 SHA-256。

## 5. Release Artifacts

每个 GitHub Release 必须同时包含：

- ABI 拆分 APK
- universal APK
- R8 mapping
- `novelia-<tag>-source.zip`（必须包含 root 与 UI fork 子模块源码，排除 `plans/`）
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
