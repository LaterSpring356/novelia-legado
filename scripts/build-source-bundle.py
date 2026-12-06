#!/usr/bin/env python3
"""Build the GPL corresponding-source archive for a Novelia release.

The archive includes the main repository and every pinned UI fork submodule.
Files listed in scripts/private-public-paths.txt are excluded from the public archive.
It intentionally does not execute the application or publish anything.
"""

from __future__ import annotations

import argparse
import datetime
import hashlib
import io
import pathlib
import subprocess
import sys
import tarfile
import time
import zipfile


def run_git(repo: pathlib.Path, *args: str, binary: bool = False) -> bytes | str:
    command = ["git", "-C", str(repo), *args]
    result = subprocess.run(command, capture_output=True, check=False)
    if result.returncode != 0:
        error = result.stderr.decode("utf-8", errors="replace").strip()
        raise RuntimeError(f"git command failed: {' '.join(command)}\n{error}")
    return result.stdout if binary else result.stdout.decode("utf-8", errors="replace")


def resolve_commit(repo: pathlib.Path, revision: str) -> str:
    return str(run_git(repo, "rev-parse", f"{revision}^{{commit}}")).strip()


def gitmodules_entries(root: pathlib.Path) -> list[tuple[str, str]]:
    raw = str(run_git(root, "config", "-f", ".gitmodules", "--get-regexp", r"^submodule\..*\.path$"))
    entries: list[tuple[str, str]] = []
    for line in raw.splitlines():
        key, path = line.split(maxsplit=1)
        name = key.removeprefix("submodule.").removesuffix(".path")
        url = str(run_git(root, "config", "-f", ".gitmodules", "--get", f"submodule.{name}.url")).strip()
        entries.append((path.strip(), url))
    return entries


def private_public_paths(root: pathlib.Path) -> tuple[str, ...]:
    listing = root / "scripts/private-public-paths.txt"
    if not listing.is_file():
        raise RuntimeError(f"private public-path list is missing: {listing}")
    paths = tuple(
        line.strip()
        for line in listing.read_text(encoding="utf-8").splitlines()
        if line.strip() and not line.strip().startswith("#")
    )
    if "plans" not in paths:
        raise RuntimeError("scripts/private-public-paths.txt must include plans")
    return paths


def zip_time(timestamp: int | None) -> tuple[int, int, int, int, int, int]:
    return time.gmtime(timestamp)[:6] if timestamp else (1980, 1, 1, 0, 0, 0)


PRIVATE_FILENAMES = {
    "AGENTS.md",
    "CLAUDE.md",
    "GEMINI.md",
    "RELEASE.md",
    "CONTEXT.md",
    "CONTRIBUTING.md",
    "SECURITY.md",
    "SUPPORT.md",
    "CODE_OF_CONDUCT.md",
    ".cursorrules",
    ".windsurfrules",
    "copilot-instructions.md",
}


def add_tar_to_zip(
    zip_file: zipfile.ZipFile,
    tar_bytes: bytes,
    prefix: str,
    skipped_prefixes: tuple[str, ...],
) -> None:
    with tarfile.open(fileobj=io.BytesIO(tar_bytes), mode="r:") as archive:
        for member in archive:
            name = member.name.rstrip("/")
            if not name or pathlib.PurePosixPath(name).name in PRIVATE_FILENAMES:
                continue
            if any(name == item or name.startswith(item + "/") for item in skipped_prefixes):
                continue
            archive_name = f"{prefix}{member.name}"
            if member.isdir():
                info = zipfile.ZipInfo(archive_name.rstrip("/") + "/", date_time=zip_time(member.mtime))
                info.external_attr = (0o40755 & 0xFFFF) << 16
                zip_file.writestr(info, b"")
                continue
            if not member.isfile():
                continue
            payload = archive.extractfile(member)
            if payload is None:
                raise RuntimeError(f"unable to read archive member: {member.name}")
            info = zipfile.ZipInfo(archive_name, date_time=zip_time(member.mtime))
            info.external_attr = (member.mode & 0xFFFF) << 16
            info.compress_type = zipfile.ZIP_DEFLATED
            zip_file.writestr(info, payload.read())


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--tag", required=True, help="Release tag used in the archive prefix")
    parser.add_argument("--commit", default="HEAD", help="Root repository commit; defaults to HEAD")
    parser.add_argument("--output", required=True, help="Output zip path")
    parser.add_argument("--force", action="store_true", help="Replace an existing output archive")
    args = parser.parse_args()

    root = pathlib.Path(__file__).resolve().parents[1]
    output = pathlib.Path(args.output)
    if not output.is_absolute():
        output = root / output
    if output.exists() and not args.force:
        raise RuntimeError(f"output already exists: {output}")

    commit = resolve_commit(root, args.commit)
    source_time = int(str(run_git(root, "show", "-s", "--format=%ct", commit)).strip())
    prefix = f"novelia-{args.tag}/"
    submodules = gitmodules_entries(root)

    source_time_text = datetime.datetime.fromtimestamp(source_time, datetime.timezone.utc).isoformat()
    manifest_lines = [
        "Novelia corresponding source",
        f"Tag: {args.tag}",
        f"Root commit: {commit}",
        f"Source commit time (UTC): {source_time_text}",
        "",
        "Submodules:",
    ]
    archived_submodules: list[tuple[str, str, str]] = []
    for relative_path, url in submodules:
        submodule_root = root / relative_path
        if not submodule_root.is_dir():
            raise RuntimeError(f"submodule is not initialized: {relative_path}")
        submodule_commit = resolve_commit(submodule_root, "HEAD")
        status = str(run_git(submodule_root, "status", "--porcelain")).strip()
        if status:
            raise RuntimeError(f"submodule worktree is dirty: {relative_path}\n{status}")
        index_line = str(run_git(root, "ls-files", "--stage", relative_path)).strip().split()
        if len(index_line) < 2 or index_line[0] != "160000" or index_line[1] != submodule_commit:
            raise RuntimeError(f"submodule HEAD does not match the root gitlink: {relative_path}")
        archived_submodules.append((relative_path, url, submodule_commit))
        manifest_lines.append(f"- {relative_path}: {url} @ {submodule_commit}")

    manifest_lines.extend(
        [
            "",
            "The archive contains the root repository and complete source trees for every",
            "pinned UI fork submodule above. Build instructions and third-party notices are",
            "included from the corresponding commits.",
            "",
        ]
    )

    output.parent.mkdir(parents=True, exist_ok=True)
    skipped = private_public_paths(root) + tuple(path for path, _, _ in archived_submodules)
    with zipfile.ZipFile(output, "w", compression=zipfile.ZIP_DEFLATED, compresslevel=9) as zip_file:
        root_tar = run_git(root, "archive", "--format=tar", commit, binary=True)
        add_tar_to_zip(zip_file, root_tar, prefix, skipped)
        for relative_path, _, submodule_commit in archived_submodules:
            submodule_root = root / relative_path
            submodule_tar = run_git(
                submodule_root,
                "archive",
                "--format=tar",
                submodule_commit,
                binary=True,
            )
            add_tar_to_zip(zip_file, submodule_tar, f"{prefix}{relative_path}/", ())
        manifest = "\n".join(manifest_lines).encode("utf-8")
        manifest_info = zipfile.ZipInfo(
            f"{prefix}SOURCE-MANIFEST.txt",
            date_time=zip_time(source_time),
        )
        manifest_info.external_attr = (0o100644 & 0xFFFF) << 16
        manifest_info.compress_type = zipfile.ZIP_DEFLATED
        zip_file.writestr(manifest_info, manifest)

    digest = hashlib.sha256(output.read_bytes()).hexdigest()
    checksum = output.with_name(output.name + ".sha256")
    checksum.write_text(f"{digest}  {output.name}\n", encoding="utf-8")
    print(output)
    print(checksum)
    return 0


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except Exception as error:
        print(f"error: {error}", file=sys.stderr)
        raise SystemExit(1)
