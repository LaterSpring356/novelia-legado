# Novelia 论坛契约基线（冻结规格）

> **契约变更时：先改本文件，再改代码。**
> 本文件是 S1–S4 期间所有论坛/评论字段与路径疑问的**唯一基准**。若探针
> `scripts/novelia-forum-probe.sh` 发现与基线不符（上游又改版），**先修基线再继续**，
> 不要就地绕过（TODO S0-2 验收条款）。

- 来源：`plans/novelia-forum-migration-plan-2026-10-09.md` §2.1 端点表 / §2.2 字段表
- 配套探针：`scripts/novelia-forum-probe.sh`（S0-1 只读清单 + S0-3 写入清单）
- 基线冻结日期：2026-10-10

---

## 1. 探测方式（环境事实）

| 项 | 值 |
|---|---|
| 直连 | ❌ 被 SNI 重置，**必须走代理** |
| 代理 | `http://127.0.0.1:7897`（环境变量 `PROXY` 可覆盖） |
| 代理稳定性 | 代理 + schannel 的 TLS handshake 失败呈**阵发**特征：安静期 15 次请求仅 1 次失败，阵发期 raw 失败率 40–50%（`curl: (35)`，HTTP 000）。**非代码问题**，拉长秒级间隔可成功；探针内置退避重试（§5），阵发期仍可能重试耗尽 |
| 协议 | **必须 `--http1.1`**（HTTP/2 经该代理不稳定） |
| bash | 不在 PATH；本机 Git Bash 为 `C:\Program Files\Git\bin\bash.exe` |
| 断言工具 | 只用 `curl.exe` + `grep`，**不依赖 jq / python** |
| Origin/Referer | forum 请求带 `Referer: https://forum.novelia.cc/` + `Origin: https://forum.novelia.cc`；负例用阅读站 origin |

---

## 2. 冻结规格 · 端点（§2.1）

Base：`https://forum.novelia.cc/api/v1/`，鉴权 `Authorization: Bearer <accessToken>`。

| 用途 | 方法 + 路径 | 备注 |
|---|---|---|
| 分类 | `GET category` | 返回**裸数组** `[{id,slug,tags[{id,name,color,sortOrder}]}]` |
| 帖子列表 | `GET post` | query：`page`、`page_size`、`category`(slug)、`q`、`tag`(逗号分隔 id)、`sort` |
| 帖子详情 | `GET post/{id}` | 含 `content` |
| 发帖 / 改帖 / 删帖 | `POST post` · `PATCH post/{id}` · `DELETE post/{id}` | body `{categoryId,title,content,tagIds}` |
| 帖子收藏 | `PUT` / `DELETE post/{id}/favorite` | 需登录；无业务 body；成功为 **204 空响应**，操作幂等 |
| 评论列表 | `GET post/{id}/comment` | query：`page`、`page_size` |
| 回复列表 | `GET post/{id}/comment/{cid}/reply` | 分页 20/页 |
| 发评论 | `POST post/{id}/comment` | body `{content, rootId?}` |
| 改 / 删评论 | `PATCH comment/{id}` · `DELETE comment/{id}` | body `{content}` |
| 我的 | `GET me/post` · `me/favorite` · `me/blacklist`（+ `/{userID}` PUT/DELETE） | 需登录；帖子列表 `{total,items}`；黑名单 `{total,items:[{userId,createdAt}]}` |
| 认证服务 | `GET me/attention-status` · `GET me/strikes` · `PUT me/strikes/read-state` | **基址是 `https://auth.novelia.cc/api/v1/`，不是 forum 域**；已读 body `{throughId}` |
| 管理 | `PUT admin/post/{id}/{status,lock,pin}` · `PUT admin/comment/{id}/status` · `DELETE admin/comment/author/{id}` · `POST admin/{strikes,user/ban}` | app 不做 |
| **外部评论桥** | `GET/POST external/comment/novel/{siteKey}` | 书评/文库评论；body `{content, rootId?}` |
| 外部评论回复 | `GET external/comment/novel/{siteKey}/{rootId}/reply` | 分页 20/页 |
| 外部评论改/删/状态 | `PATCH`/`DELETE external/comment/novel/{commentId}` · `PUT external/comment/novel/{commentId}/status` | **只带 commentId，不带 siteKey**；status 为字符串 `published`/`hidden`/`deleted` |

- `sort` 合法值：`active`（默认）`newest` `updated` `views` `comments`。
- 分类 slug 与数字 id：`novel`(100) / `announcements`(1) / `feedback`(2)；`novel` 下标签：书单/工具/教程/资源。

### 2.1 尾斜杠规则（**必须遵守**）

| 路径 | 带尾斜杠 |
|---|---|
| `POST`/GET `post`、`post/{id}`、`category` | ✅ 通（两种斜杠都通） |
| `/post/{id}/comment` | ❌ **404** |

→ 现有 `NoveliaHttpClient.staticPathSegments()`（`split('/').filter{isNotBlank()}`）恰好产出无尾斜杠形式，**S1-2 不要动它**。
→ 探针已把「`/post/{id}/comment/` → 404」固化为反例断言（防路径退化）。

---

## 3. 冻结规格 · 字段（§2.2）

旧 → 新映射：

| app 现有 DTO 字段 | 新契约 | 迁移动作 |
|---|---|---|
| `createAt`/`updateAt`：`Long` | `createdAt`/`updatedAt`/`activeAt`：**ISO-8601 字符串** | `Instant.parse()` → `toEpochMilli()`；minSdk 26 可直接用 `java.time` |
| `numComments`/`numViews` | `commentsCount`/`viewsCount` | 改名 |
| `user{id,name,username}` | `authorId`/`authorUsername`/`authorBlocked` | 扁平化 |
| `pinned`/`locked` | `pinOrder`（0=未置顶）/`commentsLocked`/新增 `status` | `pinned = pinOrder > 0` |
| `id`：24-hex ObjectId | **数字**（如 `380`） | id 类型放宽为字符串承载数字；连带影响 `NoveliaLink` 的 ObjectId 校验（§4） |
| 评论 `parentId`/`parent` | `rootId`（顶层为 `null`；回复时取被回复者的 `rootId ?: id`，**扁平两层**） | `parentId ← rootId` |
| 评论 `replies: List` | `replies: {total, items}` 信封 + `replyCount` | 解信封；超 20 条走 `/{id}/reply` 分页 |

### 3.1 `status` 语义（数值）

`0` = 正常，`1` = 已隐藏，`2` = 已删除（服务端软删，非管理员看到的内容被清空）。
**实测列表里 `0` 与 `2` 并存 → 列表需按 status 决定是否渲染占位文案。**
（外部评论的 status 是字符串：`published`/`hidden`/`deleted`。）

### 3.2 作者编辑窗口

作者的改/删入口仅在 `createdAt + 20 分钟`内出现（管理员不受限）。app 目前无此限制，需补（D5）。

### 3.3 探针冻结的字段清单（逐项 `grep '"字段名":'`）

| 端点 | 断言字段 |
|---|---|
| `GET category` | `id slug tags name color sortOrder`；裸数组（非 `{total,items}`），至少 1 个分类对象；另断言 novel(100)/announcements(1)/feedback(2) 三个已知映射存在（**不断言分类总数**：分类属服务端数据） |
| `GET post` | `total items id categoryId title authorId authorUsername authorBlocked status viewsCount commentsCount commentsLocked pinOrder favorited createdAt updatedAt activeAt tags` |
| `GET post/{id}` | `id title content commentsCount` |
| `GET post/{id}/comment` | `total items id postId rootId content authorId authorUsername authorBlocked status createdAt updatedAt replyCount replies` |
| `GET external/comment/novel/{siteKey}` | `total items id subjectKey content authorId authorUsername status createdAt updatedAt rootId replyCount replies` |
| 时间形态 | `"createdAt":"YYYY-MM-DDTHH:MM:SS(\.[0-9]{1,6})?Z"` |

---

## 4. 鉴权与错误分流（§2.3）

`app=n` 的 token **可直接用于 forum**（共享密钥 JWT，无 `app` 受众校验）——已从服务端源码确认，不是假设。

| 操作 | 门槛 |
|---|---|
| 所有 `GET` | 匿名可读（带 token 用于 `favorited` 等个性化字段） |
| 发帖 / 改帖 / 发评论 / 改评论 / 外部评论 POST·PATCH | `RequireMember`（role ≥ member） |
| 删帖 / 删评论 / 收藏 PUT·DELETE | `RequireAccessToken`（登录即可） |
| 外部评论状态 / `admin/*` | `RequireAdmin`（app 不做） |

role 等级：`banned 0` / `restricted 1` / `member 2` / `trusted 3` / `admin 4`。

**401 / 403 分流（app 必须分开处理）**

- **401** → `BLOCKED(登录态)`：token 缺失/过期/无效，走现有 401 刷新重试链；服务端会回 `WWW-Authenticate: Bearer error="invalid_token"`。
- **403** → `BLOCKED(role<member)`：账号受限/无发帖权限，提示"账号受限"，**不可当作登录失效把用户踢去登录页**。

---

## 5. 探针行为约定

```
& "C:\Program Files\Git\bin\bash.exe" scripts/novelia-forum-probe.sh
& "C:\Program Files\Git\bin\bash.exe" scripts/novelia-forum-probe.sh --token "<accessToken>"
& "C:\Program Files\Git\bin\bash.exe" scripts/novelia-forum-probe.sh --token "<t>" --comment-id 123456
```

覆盖项：`--proxy` `--forum-origin` `--site-origin` `--site-key` `--post-id` `--attempts` `--sleep` `--curlauth`（或同名环境变量 `PROXY/FORUM_ORIGIN/SITE_ORIGIN/SITE_KEY/POST_ID/TOKEN`）。

| 约定 | 说明 |
|---|---|
| 退出码 | `0` = 无 FAIL/BLOCKED；`1` = 有 FAIL 或 BLOCKED；`2` = 参数错误。SKIP 不影响退出码 |
| 只读项 | 无 token 也照跑，任何一项失败即非零退出 |
| 写入项 | **无 token → 全部 SKIP**；有 token → 按 200 PASS / 401 BLOCKED(登录态) / 403 BLOCKED(role<member) 分类，**BLOCKED 计入非零退出** |
| `--comment-id` | 缺省时只有 `PATCH /comment/{id}` 一项 SKIP，其余写入项照跑 |
| 自清理 | `POST` 评论成功后会尽力 `DELETE /api/v1/comment/{id}`（INFO 行，不影响计数）；收藏是 PUT/DELETE 成对执行 |
| 传输失败重试 | 只对 HTTP 000 重试；默认最多 **6 次尝试**，退避阶梯 = `min(SLEEP_BASE × k², 20s)`（3s → 12s → 20s → 20s…，可 `--attempts`/`--sleep` 覆盖）；**任何 HTTP 码都不重试**；最坏耗时约 55s/项 |
| 传输失败 ≠ 契约失败 | 重试耗尽（HTTP 仍为 000）时报告会打印 `重试: N 次尝试全部传输失败`，说明这是**传输层问题、不是契约回归**；单次成功匹配不需要重试 |

> **设计选择（写明）**：写入项在**无 token 时全部 SKIP**（不阻塞只读项的退出码）；**有 token 时**
> 401/403 打印 `WWW-Authenticate` + 响应体并分类为 `BLOCKED`，**BLOCKED 与 FAIL 一样计入非零退出码**。
> 理由：有了账号还失败，说明契约或权限模型与基线不符，必须立刻可见——这是 S0 的价值所在。

### 5.1 负例断言的特殊规则（**重要**）

| 负例 | 规则 |
|---|---|
| `GET /api/v1/post/{id}/comment/`（尾斜杠） | 断言 `404`；非 404（含 000 传输失败）→ FAIL（该项不受网络豁免，因为必须确认路径未退化） |
| `GET {SITE_ORIGIN}/api/article`（旧接口守卫） | **只有返回 200 才 FAIL**；任何非 200（含 **000 传输失败**）算 **PASS + WARN** |

负例 2 的原因：2026-10-10 实测 `n.novelia.cc` **整站在代理下 TLS handshake 失败**
（`curl: (35) schannel: failed to receive handshake`，HTTP 000），无法观测到 404。
若把 000 判 FAIL，会因网络状况产生**假失败**；而"旧接口是否复活"的守卫价值仍然保留——
**只要它回 200 就立刻报警**。WARN 行会明确写出"未真正观测到 404，本次仅为「未复活」证据"。

---

## 6. 2026-10-10 实测基线

命令（全部经代理 + HTTP/1.1）：

```bash
curl.exe -sS -x http://127.0.0.1:7897 --http1.1 \
  -H "Referer: https://forum.novelia.cc/" -H "Origin: https://forum.novelia.cc" \
  "https://forum.novelia.cc/api/v1/category"
```

| 请求 | 实测结果 |
|---|---|
| `GET /api/v1/category` | **200**，裸数组，3 个元素：`{"id":100,"slug":"novel","tags":[…4 个标签…]}`、`{"id":1,"slug":"announcements","tags":[]}`、`{"id":2,"slug":"feedback","tags":[]}` |
| `GET /api/v1/post?page=1&page_size=5` | **200**，`total`=**1101**（会增长，探针**不断言**具体数字）；item 字段实测：`id,categoryId,title,authorId,authorUsername,authorBlocked,status,viewsCount,commentsCount,commentsLocked,pinOrder,favorited,createdAt,updatedAt,activeAt,tags` |
| `GET /api/v1/post/380` | **200**，含 `content`；`commentsCount`=**4720** 量级（会增长，不断言） |
| `GET /api/v1/post/380/comment?page=1&page_size=5` | **200**，`total`=**3454** 量级；item 含 `id,postId,rootId,content,authorId,authorUsername,authorBlocked,status,createdAt,updatedAt,replyCount,replies{total,items}` |
| `GET /api/v1/external/comment/novel/wenku-672cdd23dcc937185eb694cf?page=1&page_size=3` | **200**，`total`=**22**；item 含 `id,subjectKey,content,authorId,authorUsername,status,createdAt,updatedAt,rootId,replyCount,replies` |
| `GET /api/v1/post/380/comment/`（尾斜杠） | **404**，body `404 page not found` |
| `GET https://n.novelia.cc/api/article` | **HTTP 000 / curl exit 35**（TLS handshake 失败，4 次尝试全部失败）→ 按 §5.1 规则 PASS + WARN |

### 6.1 观测到的 ISO-8601 小数位形态

| 样例 | 小数位 |
|---|---|
| `2026-08-08T20:51:26.252Z` | 3 |
| `2025-02-16T19:31:28.672Z` | 3 |
| `2026-10-10T06:22:11.263473Z` | 6 |
| `2026-10-10T04:38:08.83171Z` | **5** |
| 无小数位 `…:08Z` | 0 |

→ **解析必须容忍 0–6 位小数**（探针的形态断言允许 `(\.[0-9]{1,6})?`）。
→ Go `time.Time` 的 RFC3339Nano 会**裁剪末尾 0**，所以位数不稳定，禁止按固定长度切字符串。

### 6.2 基线数字的使用规则

`total`/`commentsCount` 等**计数是会增长的活数据**，只作量级参考；探针只断言
`total` 字段存在、`category` 为裸数组且含三个已知 slug/id 映射——**不断言任何可能自然增长的数字，也不断言分类总数**。
分类属服务端数据（规格 §6 风险表：枚举只作兜底），上游增删分类**不应**让探针 FAIL；
只有三个已知 slug/id 映射被改（novel 100 / announcements 1 / feedback 2）才是契约回归，先复核并按 §2 更新本文件。
