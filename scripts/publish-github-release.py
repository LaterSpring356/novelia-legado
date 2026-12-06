#!/usr/bin/env python3
"""Create or update a public GitHub release for an already mirrored tag."""

from __future__ import annotations

import argparse
import json
import mimetypes
import os
from pathlib import Path
import subprocess
import sys
import time
from typing import Any
from urllib import error, parse, request


API_ROOT = "https://api.github.com"
UPLOAD_ROOT = "https://uploads.github.com"
USER_AGENT = "novelia-gitea-release"


class PublishError(RuntimeError):
    pass


def run_git(*args: str) -> str:
    return subprocess.check_output(
        ["git", *args],
        text=True,
        encoding="utf-8",
        errors="replace",
    ).strip()


def api_request(
    method: str,
    url: str,
    token: str,
    *,
    payload: dict[str, Any] | None = None,
    timeout: int = 60,
) -> tuple[int, Any]:
    data = None
    headers = {
        "Accept": "application/vnd.github+json",
        "Authorization": f"Bearer {token}",
        "User-Agent": USER_AGENT,
        "X-GitHub-Api-Version": "2022-11-28",
    }
    if payload is not None:
        data = json.dumps(payload, ensure_ascii=False).encode("utf-8")
        headers["Content-Type"] = "application/json"
    req = request.Request(url, data=data, headers=headers, method=method)
    try:
        with request.urlopen(req, timeout=timeout) as response:
            body = response.read()
            return response.status, json.loads(body) if body else None
    except error.HTTPError as exc:
        body = exc.read().decode("utf-8", errors="replace")
        try:
            parsed = json.loads(body)
        except json.JSONDecodeError:
            parsed = body
        return exc.code, parsed


def wait_for_tag(repository: str, tag: str, token: str, seconds: int) -> None:
    deadline = time.monotonic() + seconds
    url = f"{API_ROOT}/repos/{repository}/git/ref/tags/{parse.quote(tag, safe='')}"
    while True:
        status, body = api_request("GET", url, token)
        if status == 200:
            print(f"GitHub mirror tag is available: {tag}")
            return
        if status != 404:
            raise PublishError(f"GitHub tag lookup failed ({status}): {body}")
        if time.monotonic() >= deadline:
            raise PublishError(
                f"GitHub mirror tag {tag} was not published within {seconds} seconds; "
                "run scripts/publish-github.ps1 first"
            )
        print(f"Waiting for GitHub mirror tag {tag}...", flush=True)
        time.sleep(15)


def previous_property(commit: str, key: str) -> str:
    if not commit:
        return ""
    try:
        content = run_git("show", f"{commit}:app/upstream.properties")
    except subprocess.CalledProcessError:
        return ""
    for line in content.splitlines():
        if line.startswith(f"{key}="):
            return line.split("=", 1)[1].strip()
    return ""


def render_body(
    repository: str,
    tag: str,
    source_commit: str,
    previous_tag: str,
    upstream_base: str,
    channel: str = "stable",
) -> str:
    revision = f"{previous_tag}..{tag}" if previous_tag else tag
    try:
        commit_log = run_git(
            "log", revision, "--no-merges", "--pretty=format:* %s"
        ).strip()
    except subprocess.CalledProcessError:
        commit_log = ""

    previous_upstream = previous_property(previous_tag, "UPSTREAM_BASE_COMMIT")
    upstream_log = ""
    if previous_upstream and previous_upstream != upstream_base:
        try:
            upstream_log = run_git(
                "log",
                f"{previous_upstream}..{upstream_base}",
                "--no-merges",
                "--pretty=format:* %s",
            ).strip()
        except subprocess.CalledProcessError:
            upstream_log = ""

    lines = []
    if channel == "dev":
        lines.extend(
            [
                "**此版本由 `dev` 分支构建，是开发测试版，不属于正式版本。**",
                "",
            ]
        )
    elif "-beta." in tag:
        lines.extend(["**此版本为测试版，可能存在不稳定问题。**", ""])
    lines.extend(
        [
            "### 下载哪个包",
            "",
            f"- `novelia-{tag}-arm64-v8a.apk`：适用于绝大多数 64 位 ARM Android 设备。",
            f"- `novelia-{tag}-armeabi-v7a.apk`：适用于较旧的 32 位 ARM 设备。",
            f"- `novelia-{tag}-universal.apk`：兼容包，包含全部 ABI，体积较大。",
            f"- `novelia-{tag}-mapping.txt`：R8 混淆映射，用于问题诊断。",
            f"- `novelia-{tag}-source.zip`：构建该版本使用的完整对应源代码。",
            "",
            "### 更新内容",
            "",
            commit_log or "* 本批次没有新的提交记录。",
            "",
            "### 注意事项",
            "",
            "- 使用与历史版本相同的正式签名，已安装用户可直接覆盖升级。",
            "- 开发测试版只用于验证最新变化，可能存在未发现的兼容性或稳定性问题。",
            "- 正式版本只从 `stable` 分支构建；开发测试版不得作为正式版本依据。",
            "- 同一 tag 可以重复构建，版本信息和 `versionCode` 不会因重新编译而变化。",
            "",
            "### 对应源代码",
            "",
            f"- Tag: `{tag}`",
            f"- Source commit: `{source_commit}`",
            f"- Repository: https://github.com/{repository}/tree/{tag}",
            f"- Source archive: `novelia-{tag}-source.zip`",
            "",
            "### 构建与签名",
            "",
            "- 构建：本机 Gitea-workflow 执行器",
            "- GitHub 仅用于公开源码镜像与 Release 下载。",
            "- APK 证书 SHA-256: `93:A2:84:68:B0:F6:9E:8D:14:C8:A9:9A:B4:58:41:CE:F9:02:BB:BA:37:61:BB:FE:E0:2E:67:CB:A8:01:56:3E`",
            "",
            "### 上游基线",
            "",
            f"- Previous: `{previous_upstream or 'unknown'}`",
            f"- Current: `{upstream_base}`",
        ]
    )
    if upstream_log:
        lines.extend(["", "### 上游同步提交", "", upstream_log])
    if previous_tag:
        lines.extend(
            [
                "",
                f"**Full Changelog**: https://github.com/{repository}/compare/{previous_tag}...{tag}",
            ]
        )
    return "\n".join(lines).strip() + "\n"


def get_or_create_release(
    repository: str,
    tag: str,
    title: str,
    body: str,
    prerelease: bool,
    token: str,
) -> dict[str, Any]:
    encoded_tag = parse.quote(tag, safe="")
    lookup = f"{API_ROOT}/repos/{repository}/releases/tags/{encoded_tag}"
    status, release = api_request("GET", lookup, token)
    if status == 200:
        status, updated = api_request(
            "PATCH",
            f"{API_ROOT}/repos/{repository}/releases/{release['id']}",
            token,
            payload={
                "name": title,
                "body": body,
                "prerelease": prerelease,
                "draft": False,
            },
        )
        if status != 200:
            raise PublishError(f"GitHub release update failed ({status}): {updated}")
        print(f"Updated existing GitHub release: {tag}")
        return updated
    if status != 404:
        raise PublishError(f"GitHub release lookup failed ({status}): {release}")

    status, created = api_request(
        "POST",
        f"{API_ROOT}/repos/{repository}/releases",
        token,
        payload={
            "tag_name": tag,
            "name": title,
            "body": body,
            "prerelease": prerelease,
            "draft": False,
        },
    )
    if status not in (200, 201):
        raise PublishError(f"GitHub release creation failed ({status}): {created}")
    print(f"Created GitHub release: {tag}")
    return created


def upload_asset(repository: str, release_id: int, asset: Path, token: str) -> None:
    query = parse.urlencode({"name": asset.name})
    url = f"{UPLOAD_ROOT}/repos/{repository}/releases/{release_id}/assets?{query}"
    media_type = mimetypes.guess_type(asset.name)[0] or "application/octet-stream"
    command = [
        "curl",
        "-sS",
        "--fail-with-body",
        "--retry",
        "3",
        "--retry-delay",
        "3",
        "-X",
        "POST",
        "-H",
        f"Authorization: Bearer {token}",
        "-H",
        "Accept: application/vnd.github+json",
        "-H",
        f"Content-Type: {media_type}",
        "-H",
        f"User-Agent: {USER_AGENT}",
        "--data-binary",
        f"@{asset}",
        url,
    ]
    result = subprocess.run(command, capture_output=True, text=True)
    if result.returncode != 0:
        raise PublishError(
            f"GitHub asset upload failed for {asset.name}: {result.stderr or result.stdout}"
        )
    try:
        payload = json.loads(result.stdout)
    except json.JSONDecodeError:
        payload = {}
    if payload.get("state") not in (None, "uploaded"):
        raise PublishError(f"GitHub asset upload incomplete for {asset.name}: {payload}")
    print(f"Uploaded {asset.name} ({asset.stat().st_size} bytes)")


def remove_conflicting_assets(
    repository: str, release_id: int, assets: list[Path], token: str
) -> None:
    status, existing = api_request(
        "GET",
        f"{API_ROOT}/repos/{repository}/releases/{release_id}/assets?per_page=100",
        token,
    )
    if status != 200:
        raise PublishError(f"GitHub asset listing failed ({status}): {existing}")
    wanted = {path.name for path in assets}
    for asset in existing:
        if asset.get("name") in wanted:
            status, body = api_request(
                "DELETE",
                f"{API_ROOT}/repos/{repository}/releases/assets/{asset['id']}",
                token,
            )
            if status not in (200, 204):
                raise PublishError(
                    f"Unable to replace GitHub asset {asset.get('name')} ({status}): {body}"
                )
            print(f"Removed previous asset: {asset.get('name')}")


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--repository", required=True)
    parser.add_argument("--tag", required=True)
    parser.add_argument("--source-commit", required=True)
    parser.add_argument("--previous-tag", default="")
    parser.add_argument("--upstream-base", required=True)
    parser.add_argument("--wait-seconds", type=int, default=0)
    parser.add_argument("--asset", action="append", default=[])
    parser.add_argument("--create-only", action="store_true")
    parser.add_argument("--upload-only", action="store_true")
    parser.add_argument(
        "--channel",
        choices=("dev", "stable"),
        default="stable",
        help="Release channel; dev releases are always GitHub pre-releases",
    )
    parser.add_argument("--body-file", help="Use a pre-reviewed Markdown release body")
    parser.add_argument("--notes-out", help="Render review notes to this path and exit")
    args = parser.parse_args()

    if args.create_only and args.upload_only:
        raise PublishError("--create-only and --upload-only are mutually exclusive")
    if not args.notes_out and not args.upload_only and not args.body_file:
        raise PublishError("a user-authored --body-file is required; the agent must not generate release prose")

    if args.notes_out:
        body = render_body(
            args.repository,
            args.tag,
            args.source_commit,
            args.previous_tag,
            args.upstream_base,
            args.channel,
        )
        output = Path(args.notes_out).resolve()
        output.parent.mkdir(parents=True, exist_ok=True)
        output.write_text(body, encoding="utf-8")
        print(output)
        return 0

    token = os.environ.get("GH_RELEASE_TOKEN", "").strip()
    if not token:
        raise PublishError("GH_RELEASE_TOKEN is not configured")

    assets = [Path(path).resolve() for path in args.asset]
    if args.upload_only:
        if not assets or any(not path.is_file() for path in assets):
            raise PublishError("Every upload-only release asset must be an existing file")
    elif not args.create_only and (not assets or any(not path.is_file() for path in assets)):
        raise PublishError("Every release asset must be an existing file")

    if args.wait_seconds > 0:
        wait_for_tag(args.repository, args.tag, token, args.wait_seconds)

    encoded_tag = parse.quote(args.tag, safe="")
    lookup = f"{API_ROOT}/repos/{args.repository}/releases/tags/{encoded_tag}"
    if args.upload_only:
        status, release = api_request("GET", lookup, token)
        if status != 200:
            raise PublishError(f"GitHub release lookup failed ({status}): {release}")
    else:
        body = (
            Path(args.body_file).resolve().read_text(encoding="utf-8")
            if args.body_file
            else render_body(
                args.repository,
                args.tag,
                args.source_commit,
                args.previous_tag,
                args.upstream_base,
                args.channel,
            )
        )
        prerelease = args.channel == "dev" or "-beta." in args.tag
        release = get_or_create_release(
            args.repository,
            args.tag,
            args.tag,
            body,
            prerelease,
            token,
        )

    if not args.create_only:
        remove_conflicting_assets(args.repository, release["id"], assets, token)
        for asset in assets:
            upload_asset(args.repository, release["id"], asset, token)

    print(release.get("html_url", f"https://github.com/{args.repository}/releases/tag/{args.tag}"))
    return 0


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except (PublishError, subprocess.CalledProcessError) as exc:
        print(f"error: {exc}", file=sys.stderr)
        raise SystemExit(1)
