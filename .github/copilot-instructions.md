# Copilot Instructions for Novelia

本仓库的权威开发约定见 [AGENTS.md](../AGENTS.md)。以下内容只提供快速上下文；如与 `AGENTS.md` 冲突，以 `AGENTS.md` 为准。

## Project

- Novelia 是 Android 阅读器，基于 Legado / legado-with-MD3 的阅读内核独立演进。
- 主模块：`:app`
- 扩展模块：`:modules:book`、`:modules:performance`、`:modules:rhino`
- Web 管理端：`modules/web/`，Vue 3 + TypeScript + pnpm。
- 包名与 applicationId：`io.novelia.app`

## Architecture

- `data/`：Room、DataStore、Repository 实现。
- `domain/`：Gateway、UseCase、纯领域模型。
- `ui/`：Jetpack Compose、Navigation 3、ViewModel。
- `feature/reader/`：Canvas 阅读器核心、分页、渲染、手势和设置快照。
- `help/`：HTTP、内容处理、备份、JS 引擎与配置。
- `model/`：运行时协调器，不是数据库实体。
- `service/`：朗读、音频、缓存、Web 服务等 Android Service。

## UI Rules

- 新界面必须使用 Jetpack Compose，不新增 View/XML 页面。
- 新 Compose 页面遵循 MVI/UDF：
  - `XxxContract.kt`：`XxxUiState`、`XxxIntent`、`XxxEffect`
  - `XxxViewModel.kt`
  - `XxxScreen.kt`
  - 需要 Activity Result 时增加 `XxxRouteScreen.kt`
- UiState 和 UI item 使用 `@Stable`，列表使用 `ImmutableList`。
- 不在 Composable 中直接访问数据库、网络或全局配置。

## Build and Test

需要 JDK 21、Android SDK 37 和 Python 3.11+。

```bash
python scripts/prepare-ui-forks.py
./gradlew :app:compileAppDebugKotlin
./gradlew :app:testAppDebugUnitTest
./gradlew :app:assembleAppDebug
```

Windows 使用：

```powershell
python scripts/prepare-ui-forks.py
.\gradlew.bat :app:compileAppDebugKotlin
```

## Branches and Releases

```text
upstream/main → main        upstream mirror only
dev                         integration
stable                      public release line and GitHub default branch
codex/<topic>               short-lived tasks
hotfix/<version>            release hotfixes
```

- `codex/*` 只合回 `dev`。
- 已验证批次从 `dev` 以 `--no-ff` 合入 `stable`。
- 发布 tag 只从 `stable` 创建。
- 不提交 keystore、Token、Cookie、用户数据或本地 SDK 路径。

## Important Constraints

- 新 Novelia Kotlin/Java 文件使用 `// SPDX-License-Identifier: GPL-3.0-only`。
- 不升级 jsoup 1.16.2 和 hutool 5.8.22 的固定上限。
- Release 使用 R8；`noR8` 变体仅用于调试。
- 修改 UI 时至少检查 Material、COUI、Miuix、Mochi、OxygenX 的共享组件影响。
