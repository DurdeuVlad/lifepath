#!/usr/bin/env python3
"""Upload one Lifepath jar to CurseForge through the upload API.

Replaces Kir-Antipov/mc-publish@v3.3, which stopped resolving game versions
(v1.1.1 and v1.1.2 both failed with "At least one game version should be
specified"). This is the same approach Straja's tools/ci/publish.py uses:

* game version names ("1.21.1", "NeoForge", "Client", "Java 21") are
  resolved to ids through the upload API's own catalogue
  (/api/game/version-types + /api/game/versions), keeping only file-level
  types (minecraft-*, modloader, environment, java-*). Any name that does
  not resolve fails the run before anything is uploaded.
* re-running is safe: if the project already has a file with the same name
  and the same sha1 or md5, the upload is skipped.
* the file changelog is only this version's section of CHANGELOG.md, not
  the whole file.

Standard library only. The token comes from CURSEFORGE_API_TOKEN and is
never printed. --dry-run resolves everything and checks for duplicates but
uploads nothing.
"""

from __future__ import annotations

import argparse
import hashlib
import json
import os
import re
import sys
import time
import urllib.error
import urllib.request

UPLOAD_API = "https://minecraft.curseforge.com/api"
CORE_API = "https://api.curseforge.com/v1"
# CurseForge's public read key (the one mc-publish embeds). Upload tokens are
# refused by the Core API; file listings are public data.
CORE_READ_KEY = "$2a$10$QI/yeSnjiEZHZmFlmiJVI.2xmWYlPbkAXW8rQ.xM65vktAssaJpmi"
USER_AGENT = "lifepath release pipeline (github.com/DurdeuVlad/lifepath)"
FILE_TYPE_PREFIXES = ("minecraft", "modloader", "environment", "java")


class UploadError(Exception):
    pass


def http(url, *, headers=None, method="GET", body=None, timeout=120):
    h = {"User-Agent": USER_AGENT, "Accept": "application/json"}
    h.update(headers or {})
    req = urllib.request.Request(url, data=body, method=method, headers=h)
    last = None
    for attempt in range(4):
        try:
            with urllib.request.urlopen(req, timeout=timeout) as resp:
                raw = resp.read()
            try:
                return json.loads(raw)
            except ValueError:
                return raw.decode("utf-8", "replace")
        except urllib.error.HTTPError as exc:
            text = exc.read()[:400].decode("utf-8", "replace")
            last = UploadError(f"{method} {url} -> HTTP {exc.code}: {text}")
            if exc.code < 500 and exc.code != 429:
                raise last from exc
        except urllib.error.URLError as exc:
            last = UploadError(f"{method} {url} -> {exc.reason}")
        time.sleep(5 * (2 ** attempt))
    raise last


def token_headers(token):
    return {"X-Api-Token": token.strip()}


def resolve_game_versions(token, names):
    types = http(f"{UPLOAD_API}/game/version-types", headers=token_headers(token))
    versions = http(f"{UPLOAD_API}/game/versions", headers=token_headers(token))
    if not isinstance(types, list) or not isinstance(versions, list):
        raise UploadError("unexpected game version payload from CurseForge")
    allowed = {t["id"] for t in types
               if str(t.get("slug", "")).startswith(FILE_TYPE_PREFIXES)}
    ids, found = [], {}
    for v in versions:
        name = v.get("name")
        if name in names and name not in found \
                and v.get("gameVersionTypeID") in allowed:
            found[name] = v["id"]
    missing = [n for n in names if n not in found]
    if missing:
        raise UploadError(f"game versions not found on CurseForge: {missing}")
    for n in names:
        ids.append(found[n])
    return ids, found


def existing_file(project_id, jar):
    raw = open(jar, "rb").read()
    sha1 = hashlib.sha1(raw).hexdigest()
    md5 = hashlib.md5(raw).hexdigest()
    name = os.path.basename(jar)
    index = 0
    while True:
        page = http(f"{CORE_API}/mods/{project_id}/files?index={index}&pageSize=50",
                    headers={"x-api-key": CORE_READ_KEY})
        data = page.get("data", []) if isinstance(page, dict) else []
        for f in data:
            if f.get("fileName") != name:
                continue
            remote = {(h.get("algo"), h.get("value")) for h in f.get("hashes", [])}
            if (1, sha1) in remote or (2, md5) in remote:
                return f
        total = (page.get("pagination") or {}).get("totalCount", 0)
        index += len(data)
        if not data or index >= total:
            return None


def changelog_section(path, version):
    """The '## [version]' section of a Keep-a-Changelog file, heading
    included. Falls back to a one-line note if the section is missing."""
    try:
        text = open(path, encoding="utf-8").read()
    except OSError:
        return f"Lifepath {version}"
    heading = re.compile(r"^## \[?" + re.escape(version) + r"\]?(\s|$)", re.M)
    m = heading.search(text)
    if not m:
        return f"Lifepath {version}. See CHANGELOG.md on GitHub."
    rest = text[m.start():]
    nxt = re.search(r"^## ", rest[3:], re.M)
    return (rest[:nxt.start() + 3] if nxt else rest).strip()


def multipart(metadata, jar):
    boundary = f"----lifepath{int(time.time() * 1000)}"
    out = bytearray()
    out += (f"--{boundary}\r\nContent-Disposition: form-data; name=\"metadata\""
            f"\r\n\r\n{json.dumps(metadata)}\r\n").encode()
    out += (f"--{boundary}\r\nContent-Disposition: form-data; name=\"file\"; "
            f"filename=\"{os.path.basename(jar)}\"\r\n"
            "Content-Type: application/java-archive\r\n\r\n").encode()
    out += open(jar, "rb").read()
    out += f"\r\n--{boundary}--\r\n".encode()
    return bytes(out), f"multipart/form-data; boundary={boundary}"


def main(argv=None):
    p = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    p.add_argument("--project-id", required=True)
    p.add_argument("--jar", required=True)
    p.add_argument("--name", required=True, help="display name on CurseForge")
    p.add_argument("--version", required=True, help="mod version, for the changelog")
    p.add_argument("--release-type", choices=["release", "beta", "alpha"], required=True)
    p.add_argument("--game-versions", required=True,
                   help="comma-separated names, e.g. '1.21.1,NeoForge,Client,Server,Java 21'")
    p.add_argument("--changelog-file", default="CHANGELOG.md")
    p.add_argument("--required-dependency", action="append", default=[],
                   help="CurseForge project slug of a required dependency")
    p.add_argument("--dry-run", action="store_true")
    args = p.parse_args(argv)

    token = os.environ.get("CURSEFORGE_API_TOKEN", "").strip()
    if not token:
        raise UploadError("CURSEFORGE_API_TOKEN is not set")
    if not os.path.isfile(args.jar):
        raise UploadError(f"jar not found: {args.jar}")

    names = [n.strip() for n in args.game_versions.split(",") if n.strip()]
    ids, found = resolve_game_versions(token, names)
    print(f"game versions: {found}")

    dup = existing_file(args.project_id, args.jar)
    if dup:
        print(f"already on CurseForge as file {dup['id']} ({dup.get('displayName')}); skipping")
        return 0

    metadata = {
        "changelog": changelog_section(args.changelog_file, args.version),
        "changelogType": "markdown",
        "displayName": args.name,
        "gameVersions": ids,
        "releaseType": args.release_type,
    }
    if args.required_dependency:
        metadata["relations"] = {"projects": [
            {"slug": s, "type": "requiredDependency"} for s in args.required_dependency]}
    print("metadata: " + json.dumps({k: v for k, v in metadata.items() if k != "changelog"}))
    print("changelog:\n" + metadata["changelog"])
    if args.dry_run:
        print(f"dry run: would upload {os.path.basename(args.jar)}")
        return 0

    body, ctype = multipart(metadata, args.jar)
    created = http(f"{UPLOAD_API}/projects/{args.project_id}/upload-file",
                   headers={**token_headers(token), "Content-Type": ctype},
                   method="POST", body=body, timeout=300)
    fid = created.get("id") if isinstance(created, dict) else None
    if not fid:
        raise UploadError(f"upload returned no file id: {created!r}")
    print(f"uploaded {os.path.basename(args.jar)} as CurseForge file {fid}")
    return 0


if __name__ == "__main__":
    try:
        sys.exit(main())
    except UploadError as exc:
        print(f"::error::{exc}", file=sys.stderr)
        sys.exit(1)
