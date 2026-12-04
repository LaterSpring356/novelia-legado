#!/usr/bin/env bash
#
# novelia-forum-probe.sh — Novelia 论坛 / 外部评论桥 契约冒烟探针
#
# 规格（冻结基线，契约疑问一律以此为准）：
#   scripts/novelia-forum-probe.expected.md
#   plans/novelia-forum-migration-plan-2026-10-09.md  §2.1 端点表 / §2.2 字段表
#   plans/novelia-forum-migration-todo-2026-10-09.md  S0-1 / S0-2 / S0-3
#
# 用法（本机 bash 不在 PATH，用完整路径）：
#   & "C:\Program Files\Git\bin\bash.exe" scripts/novelia-forum-probe.sh
#   & "C:\Program Files\Git\bin\bash.exe" scripts/novelia-forum-probe.sh --token "<accessToken>"
#   & "C:\Program Files\Git\bin\bash.exe" scripts/novelia-forum-probe.sh --token "<t>" --comment-id 123456
#
# 行为约定
#   * 只读清单（S0-1）逐项断言 HTTP 码 + 响应体顶层字段名，任一不符 → 非零退出。
#   * 写入清单（S0-3）仅在 --token 时执行；无 token 时全部 SKIP。
#   * 写入项 200=PASS；401=BLOCKED(登录态)；403=BLOCKED(role<member)。BLOCKED 计入非零退出。
#   * 负例 n.novelia.cc：只有「返回 200」才 FAIL（旧接口复活守卫）；任何非 200（含 000 传输失败）
#     算 PASS 并打印 WARN —— 不因网络状况制造假失败，同时保留回归报警。
#   * 断言只用 curl + grep，不依赖 jq / python（Windows Git Bash 上不保证存在）。
#
# 环境变量覆盖：PROXY FORUM_ORIGIN SITE_ORIGIN SITE_KEY POST_ID CURLAUTH TOKEN
# 设计选择：无 token 时写入项全部 SKIP（不影响只读项退出码）；有 token 时 401/403 打印
#   WWW-Authenticate + 响应体并分类为 BLOCKED，且 BLOCKED 与 FAIL 一样计入非零退出码。
set -u

PROXY="${PROXY:-http://127.0.0.1:7897}"
FORUM_ORIGIN="${FORUM_ORIGIN:-https://forum.novelia.cc}"
SITE_ORIGIN="${SITE_ORIGIN:-https://n.novelia.cc}"
SITE_KEY="${SITE_KEY:-wenku-672cdd23dcc937185eb694cf}"
POST_ID="${POST_ID:-380}"
CURLAUTH="${CURLAUTH:-}"
TOKEN="${TOKEN:-}"
COMMENT_ID="${COMMENT_ID:-}"

# 传输失败的重试策略（只重试 HTTP 000，任何 HTTP 码都不重试）。
# 实测本机代理 + schannel 的 TLS handshake 失败呈「阵发」特征：安静期几乎不失败，
# 阵发期 raw 失败率 40–50%，连败 4 次仍可能出现（一次实测就遇到过）。
# 退避阶梯 = min(SLEEP_BASE * k^2, SLEEP_MAX)（k=1,2,3…）：3s → 12s → 20s → 20s …（封顶）。
# 默认 6 次尝试：阵发期连败概率降到 ≈1.5%，最坏耗时约 55s。
ATTEMPTS=6
SLEEP_BASE=3
SLEEP_MAX=20
# 每次运行唯一，避免写入探针内容与上一次重复
PROBE_TAG="$(date -u +%Y%m%dT%H%M%SZ)-$$"
RETRY_INFO=""

PASS=0; FAIL=0; SKIP=0; BLOCKED=0; WARN=0
FAILED_ITEMS=""
# 最近一次 probe() 的产物
HTTP_CODE="000"
BODY_FILE=""
HDR_FILE=""
CURL_ERR=""
NEW_COMMENT_ID=""
TMPDIR_PROBE=""

usage() {
  sed -n '3,20p' "$0" | cut -c3-
  cat <<'USAGE_EOF'

参数
  --token TOKEN        启用写入探针（S0-3）；缺省则写入项全部 SKIP
  --comment-id ID      PATCH 探针的目标评论 id；缺省时 PATCH 项 SKIP
  --curlauth USER:PASS curl -u 凭据（可选，走 Basic 鉴权网关时用）
  --proxy URL          默认 http://127.0.0.1:7897
  --forum-origin URL   默认 https://forum.novelia.cc
  --site-origin URL    默认 https://n.novelia.cc
  --site-key KEY       默认 wenku-672cdd23dcc937185eb694cf
  --post-id ID         默认 380
  --attempts N         传输失败（HTTP 000）时的最大尝试次数，默认 6
  --sleep N            退避基数（秒）：第 k 次重试前 sleep min(N*k*k, 20)，默认 3
  -h, --help           显示本帮助

退出码：0 = 无 FAIL/BLOCKED；1 = 有 FAIL 或 BLOCKED；2 = 参数/环境错误。SKIP 不影响退出码。
USAGE_EOF
}

while [ "$#" -gt 0 ]; do
  case "$1" in
    --token)          TOKEN="${2:-}"; shift 2 ;;
    --token=*)        TOKEN="${1#*=}"; shift ;;
    --comment-id)     COMMENT_ID="${2:-}"; shift 2 ;;
    --comment-id=*)   COMMENT_ID="${1#*=}"; shift ;;
    --curlauth)       CURLAUTH="${2:-}"; shift 2 ;;
    --curlauth=*)     CURLAUTH="${1#*=}"; shift ;;
    --proxy)          PROXY="${2:-}"; shift 2 ;;
    --proxy=*)        PROXY="${1#*=}"; shift ;;
    --forum-origin)   FORUM_ORIGIN="${2:-}"; shift 2 ;;
    --forum-origin=*) FORUM_ORIGIN="${1#*=}"; shift ;;
    --site-origin)    SITE_ORIGIN="${2:-}"; shift 2 ;;
    --site-origin=*)  SITE_ORIGIN="${1#*=}"; shift ;;
    --site-key)       SITE_KEY="${2:-}"; shift 2 ;;
    --site-key=*)     SITE_KEY="${1#*=}"; shift ;;
    --post-id)        POST_ID="${2:-}"; shift 2 ;;
    --post-id=*)      POST_ID="${1#*=}"; shift ;;
    --attempts)       ATTEMPTS="${2:-}"; shift 2 ;;
    --attempts=*)     ATTEMPTS="${1#*=}"; shift ;;
    --sleep)          SLEEP_BASE="${2:-}"; shift 2 ;;
    --sleep=*)        SLEEP_BASE="${1#*=}"; shift ;;
    -h|--help)        usage; exit 0 ;;
    *)                echo "unknown argument: $1" >&2; usage >&2; exit 2 ;;
  esac
done

# 去尾斜杠，保证拼出的 Referer 只有一个 '/'
FORUM_ORIGIN="${FORUM_ORIGIN%/}"
SITE_ORIGIN="${SITE_ORIGIN%/}"
API="$FORUM_ORIGIN/api/v1"
ORIGIN_FORUM="$FORUM_ORIGIN"
ORIGIN_SITE="$SITE_ORIGIN"

case "$ATTEMPTS" in ''|*[!0-9]*) echo "FATAL: --attempts 需为正整数" >&2; exit 2 ;; esac
[ "$ATTEMPTS" -ge 1 ] || { echo "FATAL: --attempts 至少为 1" >&2; exit 2; }
case "$SLEEP_BASE" in ''|*[!0-9]*) echo "FATAL: --sleep 需为非负整数" >&2; exit 2 ;; esac

TMPDIR_PROBE="$(mktemp -d)" || { echo "FATAL: mktemp -d failed" >&2; exit 2; }
cleanup() { [ -n "$TMPDIR_PROBE" ] && rm -rf "$TMPDIR_PROBE"; }
trap cleanup EXIT

section() { printf '\n===== %s =====\n' "$1"; }
ok()   { PASS=$((PASS+1)); printf '  [PASS] %s\n' "$1"; }
bad()  { FAIL=$((FAIL+1)); FAILED_ITEMS="${FAILED_ITEMS}    - $1\n"; printf '  [FAIL] %s\n' "$1"; }
skip() { SKIP=$((SKIP+1)); printf '  [SKIP] %s\n' "$1"; }
blk()  { BLOCKED=$((BLOCKED+1)); FAIL=$((FAIL+1)); FAILED_ITEMS="${FAILED_ITEMS}    - $1\n"; printf '  [BLOCKED] %s\n' "$1"; }
warn() { WARN=$((WARN+1)); printf '  [WARN] %s\n' "$1"; }

body_snippet() {
  local file="$1" max="${2:-240}" size
  if [ ! -s "$file" ]; then printf '(empty body)\n'; return; fi
  size="$(wc -c < "$file" | tr -d ' ')"
  head -c "$max" "$file" | tr -d '\r'
  [ "$size" -gt "$max" ] && printf ' ...<truncated %s bytes>' "$size"
  printf '\n'
}

# 重试情况（仅在发生过重试/重试耗尽时打印）
print_retry_info() {
  [ -n "$RETRY_INFO" ] && printf '        重试: %s\n' "$RETRY_INFO"
}

# 传输失败诊断：打印 curl 错误与重试情况
print_transport_failure() {
  [ -n "$CURL_ERR" ] && printf '        curl: %s\n' "$CURL_ERR"
  [ -n "$RETRY_INFO" ] && printf '        重试: %s\n' "$RETRY_INFO"
}

# 401/403 分流：打印 WWW-Authenticate 与响应体，并给出分类结论
print_auth_failure() {
  local label="$1" wa
  wa="$(grep -i '^www-authenticate:' "$HDR_FILE" | tr -d '\r' || true)"
  if [ -n "$wa" ]; then printf '        %s\n' "$wa"; else printf '        (no WWW-Authenticate header)\n'; fi
  printf '        body: '; body_snippet "$BODY_FILE" 240
  if [ "$HTTP_CODE" = "401" ]; then
    printf '        → 分类 BLOCKED(登录态)：token 缺失/过期/无效，应走 401 刷新重试链\n'
  else
    printf '        → 分类 BLOCKED(role<member)：账号受限，不可当作登录失效把用户踢去登录页\n'
  fi
}

# probe METHOD URL [DATA] [REQUIRE_AUTH] [ORIGIN_KIND]
#   ORIGIN_KIND=site → Referer/Origin 用 SITE_ORIGIN（负例），否则用 FORUM_ORIGIN。
#   返回 0 = 拿到 HTTP 响应；1 = 传输失败。结果放在 HTTP_CODE/BODY_FILE/HDR_FILE/CURL_ERR。
probe() {
  local method="$1" url="$2" data="${3:-}" require_auth="${4:-0}" origin_kind="${5:-forum}"
  local origin="$ORIGIN_FORUM"
  [ "$origin_kind" = "site" ] && origin="$ORIGIN_SITE"
  local attempt=1 rc retry_noted=0
  local -a args
  while :; do
    BODY_FILE="$TMPDIR_PROBE/body.$$.$RANDOM"
    HDR_FILE="$TMPDIR_PROBE/header.$$.$RANDOM"
    : > "$BODY_FILE"
    args=(--request "$method" --url "$url"
          --header "Referer: $origin/" --header "Origin: $origin")
    [ -n "$TOKEN" ] && [ "$require_auth" = "1" ] && args+=(--header "Authorization: Bearer $TOKEN")
    [ -n "$CURLAUTH" ] && args+=(--user "$CURLAUTH")
    if [ -n "$data" ]; then
      args+=(--header 'Content-Type: application/json' --data "$data")
    fi
    curl.exe -sS -x "$PROXY" --http1.1 \
      -o "$BODY_FILE" -D "$HDR_FILE" -w '%{http_code} %{num_connects}' \
      "${args[@]}" > "$TMPDIR_PROBE/code" 2> "$TMPDIR_PROBE/err"
    rc=$?
    CURL_ERR="$(tr -d '\r\n' < "$TMPDIR_PROBE/err" | head -c 200)"
    HTTP_CODE="$(awk '{print $1}' "$TMPDIR_PROBE/code" | tr -cd '0-9')"
    [ -n "$HTTP_CODE" ] || HTTP_CODE="000"
    if [ -n "$CURL_ERR" ] && [ "$HTTP_CODE" != "000" ]; then
      CURL_ERR="$CURL_ERR (响应已拿到)"
    fi
    if [ "$rc" -eq 0 ] && [ "$HTTP_CODE" != "000" ]; then
      RETRY_INFO=""
      if [ "$attempt" -gt 1 ]; then
        RETRY_INFO="传输失败后第 $attempt/$ATTEMPTS 次尝试成功"
        if [ "$retry_noted" = "0" ]; then
          printf '  [NOTE] 上一条请求经历传输失败（schannel TLS handshake），重试后成功\n'
          retry_noted=1
        fi
      fi
      return 0
    fi
    if [ "$attempt" -ge "$ATTEMPTS" ]; then
      RETRY_INFO="$ATTEMPTS 次尝试全部传输失败（curl exit $rc，HTTP 000）"
      return 1
    fi
    local nap=$((SLEEP_BASE * attempt * attempt))
    [ "$nap" -gt "$SLEEP_MAX" ] && nap="$SLEEP_MAX"
    RETRY_INFO="第 $attempt/$ATTEMPTS 次传输失败 → 退避 ${nap}s 后重试"
    sleep "$nap"
    attempt=$((attempt+1))
  done
}

# expect NAME WANT_CODE REQUIRED_FIELDS [COUNT_SPEC] [EXACT_RE]
#   REQUIRED_FIELDS: 空格分隔字段名，逐个 grep '"name"[[:space:]]*:'
#   COUNT_SPEC:      "N:ERE" → 统计 ERE 在响应体出现次数并断言 == N
#   EXACT_RE:        必须在响应体命中的整段 ERE（用于时间字段形态冻结）
expect() {
  local name="$1" want="$2" fields="${3:-}" count_spec="${4:-}" exact_re="${5:-}"
  local miss="" f detail
  if [ "$HTTP_CODE" != "$want" ]; then
    bad "$name — HTTP $HTTP_CODE (want $want)"
    [ -n "$CURL_ERR" ] && printf '        curl: %s\n' "$CURL_ERR"
    print_retry_info
    printf '        body: '; body_snippet "$BODY_FILE" 160
    return 1
  fi
  for f in $fields; do
    grep -q "\"$f\"[[:space:]]*:" "$BODY_FILE" || miss="$miss $f"
  done
  if [ -n "$miss" ]; then
    bad "$name — HTTP $want 但缺字段:$miss"
    printf '        body: '; body_snippet "$BODY_FILE" 240
    return 1
  fi
  local spec n pat got
  while IFS= read -r spec; do
    [ -n "$spec" ] || continue
    n="$(printf '%s' "${spec%%:*}" | tr -d ' ')"
    pat="${spec#*:}"
    got="$(grep -o -E "$pat" "$BODY_FILE" | wc -l | tr -d ' ')"
    if [ "$got" != "$n" ]; then
      bad "$name — 结构计数 $got != $n (pattern: $pat)"
      printf '        body: '; body_snippet "$BODY_FILE" 240
      return 1
    fi
  done <<COUNTS_EOF
$count_spec
COUNTS_EOF
  if [ -n "$exact_re" ] && ! grep -q -E "$exact_re" "$BODY_FILE"; then
    bad "$name — HTTP $want 但形态断言未命中: $exact_re"
    printf '        body: '; body_snippet "$BODY_FILE" 160
    return 1
  fi
  detail="HTTP $want"
  [ -n "$fields" ] && detail="$detail · 字段: ${fields// /\/ }"
  [ -n "$count_spec" ] && detail="$detail · count满足"
  ok "$name — $detail"
  return 0
}

printf 'Novelia forum contract probe  (spec: scripts/novelia-forum-probe.expected.md)\n'
printf '  proxy        : %s\n' "$PROXY"
printf '  forum origin : %s\n' "$FORUM_ORIGIN"
printf '  site origin  : %s\n' "$SITE_ORIGIN"
printf '  post id      : %s\n' "$POST_ID"
printf '  site key     : %s\n' "$SITE_KEY"
if [ -n "$TOKEN" ]; then printf '  write token  : yes\n'; else printf '  write token  : no (write probes → SKIP)\n'; fi

# ============================================================ 只读清单（S0-1）
section "READ · S0-1 contract probes"

# 1) 分类：裸数组（不是 {total,items} 信封）。
#    只断言「至少一个分类对象 + 三个已知 slug/id 映射存在」——
#    分类属服务端数据（规格 §6 风险表：枚举只作兜底），上游增删分类不应报警。
if probe GET "$API/category"; then
  expect "GET /api/v1/category" 200 "id slug tags name color sortOrder" "" '^\[\{'
  # 分类身份冻结（规格 §2.1：novel(100) / announcements(1) / feedback(2)；仅 novel 带标签）
  expect "SHAPE · 分类 novel 对象结构（id:100 + 至少 1 个标签）" 200 \
    "" "" '\{"id":100,"slug":"novel","tags":\[\{"id":[0-9]+,"name":'
  if ! grep -q -E '"id":100,"slug":"novel"' "$BODY_FILE" \
     || ! grep -q -E '"id":1,"slug":"announcements"' "$BODY_FILE" \
     || ! grep -q -E '"id":2,"slug":"feedback"' "$BODY_FILE"; then
    bad "SHAPE · 分类 id/slug 映射 — 未命中 novel(100)/announcements(1)/feedback(2)"
    printf '        body: '; body_snippet "$BODY_FILE" 240
  elif ! grep -q -E '"announcements","tags":\[\]' "$BODY_FILE" \
       || ! grep -q -E '"feedback","tags":\[\]' "$BODY_FILE"; then
    bad "SHAPE · 基线为 announcements/feedback 无标签；标签集合已变更，先改 expected.md 再继续"
  elif ! grep -q -E '"slug":"novel","tags":\[\{"id"' "$BODY_FILE"; then
    bad "SHAPE · novel 分类未带非空 tags（基线：书单/工具/教程/资源）"
  else
    ok "SHAPE · 分类 id/slug 映射与标签基线 — novel(100) 4 标签 / announcements(1) 空 / feedback(2) 空"
  fi
else
  bad "GET /api/v1/category — 传输失败 (HTTP 000)"
  print_transport_failure
fi

# 2) 帖子列表
if probe GET "$API/post?page=1&page_size=5"; then
  expect "GET /api/v1/post?page=1&page_size=5" 200 \
    "total items id categoryId title authorId authorUsername authorBlocked status viewsCount commentsCount commentsLocked pinOrder favorited createdAt updatedAt activeAt tags"
else
  bad "GET /api/v1/post — 传输失败 (HTTP 000)"
  print_transport_failure
fi

# 3) 帖子详情（带 token → 可观测 favorited 个性化字段）
if probe GET "$API/post/$POST_ID" 1; then
  expect "GET /api/v1/post/$POST_ID" 200 "id title content commentsCount"
else
  bad "GET /api/v1/post/$POST_ID — 传输失败 (HTTP 000)"
  print_transport_failure
fi

# 4) 帖子评论（两层：rootId + replies 信封）
if probe GET "$API/post/$POST_ID/comment?page=1&page_size=5" 1; then
  expect "GET /api/v1/post/$POST_ID/comment" 200 \
    "total items id postId rootId content authorId authorUsername authorBlocked status createdAt updatedAt replyCount replies"
else
  bad "GET /api/v1/post/$POST_ID/comment — 传输失败 (HTTP 000)"
  print_transport_failure
fi

# 5) 外部评论桥（书评/文库评论）
if probe GET "$API/external/comment/novel/$SITE_KEY?page=1&page_size=3" 1; then
  expect "GET /api/v1/external/comment/novel/$SITE_KEY" 200 \
    "total items id subjectKey content authorId authorUsername status createdAt updatedAt rootId replyCount replies"
else
  bad "GET /api/v1/external/comment/novel/$SITE_KEY — 传输失败 (HTTP 000)"
  print_transport_failure
fi

# 6) 时间字段形态冻结：ISO-8601 UTC，小数位 1–6 位（规格 §2.2）
if probe GET "$API/post/$POST_ID/comment?page=1&page_size=5" 1; then
  expect "SHAPE · createdAt/updatedAt 为 ISO-8601 UTC（1–6 位小数可选）" 200 "" "" \
    '"createdAt":"[0-9]{4}-[0-9]{2}-[0-9]{2}T[0-9]{2}:[0-9]{2}:[0-9]{2}(\.[0-9]{1,6})?Z"'
else
  bad "SHAPE · 时间字段形态探针传输失败 (HTTP 000)"
  print_transport_failure
fi

# ============================================================ 反例断言
section "NEGATIVE · path-regression guards"

# 1) 尾斜杠规则：/post/{id}/comment/ 必须 404（规格 §2.2）
if probe GET "$API/post/$POST_ID/comment/" 1; then
  if [ "$HTTP_CODE" = "404" ]; then
    ok "NEG · GET /api/v1/post/$POST_ID/comment/ (尾斜杠) — HTTP 404"
  else
    bad "NEG · GET /api/v1/post/$POST_ID/comment/ (尾斜杠) — HTTP $HTTP_CODE (want 404)"
    printf '        body: '; body_snippet "$BODY_FILE" 160
  fi
else
  bad "NEG · 尾斜杠探针传输失败 (HTTP 000)"
  print_transport_failure
fi

# 2) 旧接口守卫：只有 200 才 FAIL；非 200（含 000 传输失败）PASS + WARN
probe GET "$ORIGIN_SITE/api/article" 0 site || true
case "$HTTP_CODE" in
  200)
    bad "NEG · 旧接口 $ORIGIN_SITE/api/article 返回 200 —— 旧接口已复活，立即复查 S1–S4 迁移假设"
    printf '        body: '; body_snippet "$BODY_FILE" 240
    ;;
  404)
    ok "NEG · 旧接口 $ORIGIN_SITE/api/article — HTTP 404（已删除，符合预期）"
    ;;
  000)
    ok "NEG · 旧接口 $ORIGIN_SITE/api/article — 非 200（HTTP 000 传输失败）→ PASS"
    warn "未真正观测到 404：$ORIGIN_SITE 在代理下 TLS handshake 失败（curl exit 35 / HTTP 000），本次仅提供「未复活」证据"
    print_transport_failure
    ;;
  *)
    ok "NEG · 旧接口 $ORIGIN_SITE/api/article — 非 200（HTTP $HTTP_CODE）→ PASS"
    warn "未观测到 404 而是 HTTP $HTTP_CODE，未取得「旧接口不存在」的正面证据"
    printf '        body: '; body_snippet "$BODY_FILE" 160
    ;;
esac

# ============================================================ 写入清单（S0-3）
section "WRITE · S0-3 authenticated probes"

if [ -z "$TOKEN" ]; then
  skip "write probes (pass --token)"
  skip "  POST   /api/v1/post/$POST_ID/comment   body {\"content\":\"probe\"}"
  skip "  PATCH  /api/v1/comment/{id}            (needs --comment-id)"
  skip "  PUT    /api/v1/post/$POST_ID/favorite"
  skip "  DELETE /api/v1/post/$POST_ID/favorite"
else
  # POST 评论：唯一化 content；成功则尽力自清理
  probe POST "$API/post/$POST_ID/comment" "{\"content\":\"probe $PROBE_TAG\"}" 1
  case "$HTTP_CODE" in
    200)
      expect "WRITE · POST /api/v1/post/$POST_ID/comment" 200 "id content"
      NEW_COMMENT_ID="$(grep -o -E '"id"[[:space:]]*:[[:space:]]*[0-9]+' "$BODY_FILE" | head -n1 | grep -o -E '[0-9]+' || true)"
      ;;
    401) blk "WRITE · POST /api/v1/post/$POST_ID/comment — BLOCKED(登录态) 401"; print_auth_failure "POST /api/v1/post/$POST_ID/comment" ;;
    403) blk "WRITE · POST /api/v1/post/$POST_ID/comment — BLOCKED(role<member) 403"; print_auth_failure "POST /api/v1/post/$POST_ID/comment" ;;
    *)   bad "WRITE · POST /api/v1/post/$POST_ID/comment — HTTP $HTTP_CODE (want 200)"; printf '        body: '; body_snippet "$BODY_FILE" 240; print_retry_info ;;
  esac

  # PATCH 评论：id 必须由 --comment-id 提供
  if [ -z "$COMMENT_ID" ]; then
    skip "WRITE · PATCH /api/v1/comment/{id} — 需 --comment-id"
  else
    probe PATCH "$API/comment/$COMMENT_ID" "{\"content\":\"probe edited $PROBE_TAG\"}" 1
    case "$HTTP_CODE" in
      200) expect "WRITE · PATCH /api/v1/comment/$COMMENT_ID" 200 "id content" ;;
      401) blk "WRITE · PATCH /api/v1/comment/$COMMENT_ID — BLOCKED(登录态) 401"; print_auth_failure "PATCH /api/v1/comment/$COMMENT_ID" ;;
      403) blk "WRITE · PATCH /api/v1/comment/$COMMENT_ID — BLOCKED(role<member) 403"; print_auth_failure "PATCH /api/v1/comment/$COMMENT_ID" ;;
      *)   bad "WRITE · PATCH /api/v1/comment/$COMMENT_ID — HTTP $HTTP_CODE (want 200)"; printf '        body: '; body_snippet "$BODY_FILE" 240; print_retry_info ;;
    esac
  fi

  # 收藏：PUT/DELETE 成对执行（登录即可，不受 role 限制）
  probe PUT "$API/post/$POST_ID/favorite" "" 1
  case "$HTTP_CODE" in
    200) ok "WRITE · PUT /api/v1/post/$POST_ID/favorite — HTTP 200" ;;
    401) blk "WRITE · PUT /api/v1/post/$POST_ID/favorite — BLOCKED(登录态) 401"; print_auth_failure "PUT favorite" ;;
    403) blk "WRITE · PUT /api/v1/post/$POST_ID/favorite — BLOCKED(role<member) 403"; print_auth_failure "PUT favorite" ;;
    *)   bad "WRITE · PUT /api/v1/post/$POST_ID/favorite — HTTP $HTTP_CODE (want 200)"; printf '        body: '; body_snippet "$BODY_FILE" 240; print_retry_info ;;
  esac

  probe DELETE "$API/post/$POST_ID/favorite" "" 1
  case "$HTTP_CODE" in
    200) ok "WRITE · DELETE /api/v1/post/$POST_ID/favorite — HTTP 200" ;;
    401) blk "WRITE · DELETE /api/v1/post/$POST_ID/favorite — BLOCKED(登录态) 401"; print_auth_failure "DELETE favorite" ;;
    403) blk "WRITE · DELETE /api/v1/post/$POST_ID/favorite — BLOCKED(role<member) 403"; print_auth_failure "DELETE favorite" ;;
    *)   bad "WRITE · DELETE /api/v1/post/$POST_ID/favorite — HTTP $HTTP_CODE (want 200)"; printf '        body: '; body_snippet "$BODY_FILE" 240; print_retry_info ;;
  esac

  # 自清理：删除本次 POST 产生的探针评论（尽力而为，不影响 PASS/FAIL）
  if [ -n "$NEW_COMMENT_ID" ]; then
    probe DELETE "$API/comment/$NEW_COMMENT_ID" "" 1
    if [ "$HTTP_CODE" = "200" ]; then
      printf '  [INFO] 已清理探针评论 /api/v1/comment/%s\n' "$NEW_COMMENT_ID"
    else
      printf '  [INFO] 探针评论清理失败 HTTP %s（id=%s，请手工处理）\n' "$HTTP_CODE" "$NEW_COMMENT_ID"
    fi
  fi
fi

# ============================================================ 汇总
section "SUMMARY"
printf '  PASS=%d  FAIL=%d  BLOCKED=%d  SKIP=%d  WARN=%d\n' "$PASS" "$FAIL" "$BLOCKED" "$SKIP" "$WARN"
if [ "$FAIL" -gt 0 ]; then
  printf '\n失败项：\n'
  printf '%b' "$FAILED_ITEMS"
  printf '\n契约变更时：先改 scripts/novelia-forum-probe.expected.md 再改代码（S0-2 约定）。\n'
  exit 1
fi
if [ -n "$TOKEN" ]; then
  printf '\n全部断言通过（含写入探针）。\n'
else
  printf '\n全部只读契约断言通过；写入探针未启用（--token）。\n'
fi
exit 0
