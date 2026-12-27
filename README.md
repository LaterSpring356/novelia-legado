<div align="center">

<img src=".github/assets/brand/avatar.png" width="144" alt="Novelia" />

<h1>Novelia</h1>

<p><strong>面向绿站的 Android 阅读器</strong></p>

<p>
  基于 Legado 阅读内核，提供网络小说与文库阅读、日中双语对照、社区与可定制阅读体验。
</p>

<p>
  <img src="https://img.shields.io/badge/Android-8.0%2B-006C4C?style=flat-square&logo=android&logoColor=white" alt="Android 8.0+">
  <img src="https://img.shields.io/badge/Kotlin-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin">
  <img src="https://img.shields.io/badge/Jetpack_Compose-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose">
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-GPL--3.0--only-365B48?style=flat-square" alt="GPL-3.0-only"></a>
</p>

<p>
  <a href="#功能">功能</a> ·
  <a href="#截图">截图</a> ·
  <a href="#构建">构建</a>
</p>

<a href="https://github.com/LaterSpring356/novelia-legado/releases">
  <img src="https://img.shields.io/badge/下载_Android_版-GitHub_Releases-2563eb?style=for-the-badge" alt="下载 Android 版" />
</a>

<p><sub><code>stable</code> 构建为正式版；<code>dev</code> 构建为开发测试版，并在 Releases 中标记为 Pre-release。</sub></p>

</div>

## 功能

- **网络与文库**：发现、排行、收藏、分卷与离线缓存统一管理。
- **跨语言阅读**：日中双语对照、多引擎翻译、即时切换阅读语言。
- **阅读体验**：Jetpack Compose 阅读器、全书页码、字体排版、翻页动画和朗读。
- **个性化界面**：Material 3 Expressive、Miuix、COUI、Mochi 多主题引擎。
- **社区**：论坛、评论与个人管理。

## 截图

<table>
  <tr>
    <td width="33%" align="center"><img src=".github/assets/readme/screens/discover-web.webp" width="270" alt="网络小说发现"><br><sub>网络小说发现</sub></td>
    <td width="33%" align="center"><img src=".github/assets/readme/screens/wenku-detail.webp" width="270" alt="文库详情"><br><sub>文库详情</sub></td>
    <td width="33%" align="center"><img src=".github/assets/readme/screens/forum.webp" width="270" alt="社区论坛"><br><sub>社区论坛</sub></td>
  </tr>
  <tr>
    <td width="33%" align="center"><img src=".github/assets/readme/screens/discover-wenku-20261227.webp" width="270" alt="文库发现"><br><sub>文库发现</sub></td>
    <td width="33%" align="center"><img src=".github/assets/readme/screens/web-detail-20261227.webp" width="270" alt="网络小说详情"><br><sub>网络小说详情</sub></td>
    <td width="33%" align="center"><img src=".github/assets/readme/screens/forum-20261227.webp" width="270" alt="论坛帖子"><br><sub>论坛帖子</sub></td>
  </tr>
</table>

## 构建

环境要求：

- JDK 21
- Android SDK 37
- Python 3.11+
- Git 子模块（COUI、Mochi）

```powershell
git -c protocol.file.allow=always submodule update --init --recursive modules/coui modules/mochi
python scripts/prepare-ui-forks.py
.\gradlew.bat :app:assembleAppDebug
```

常用验证命令：

```powershell
.\gradlew.bat :app:compileAppDebugKotlin
.\gradlew.bat :app:testAppDebugUnitTest
.\gradlew.bat :app:lint
```

在仓库根目录配置 `local.properties`：

```properties
sdk.dir=C\:\\path\\to\\Android\\Sdk
```


## 许可证

原创代码和文档采用 [GPL-3.0-only](LICENSE)。第三方依赖与素材保留各自权利，详见 [NOTICE.md](NOTICE.md)。

## 致谢

- [gedoor/legado](https://github.com/gedoor/legado)
- [HapeLee/legado-with-MD3](https://github.com/HapeLee/legado-with-MD3)
- [ThrDay / Novelia 标签搜索助手](https://forum.novelia.cc/p/667)：内置标签词典数据来源
- [feice11/mochi-compose](https://github.com/feice11/mochi-compose)：Mochi Compose 与 Nothing 字库资源
- [Rasmus Andersson](https://rsms.me/inter/)：Inter 字体
- [Colophon Foundry](https://www.colophon-foundry.org/) / [Nothing](https://nothing.tech/)：NType 82、Ndot 57 字体
