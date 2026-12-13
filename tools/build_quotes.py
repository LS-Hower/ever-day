#!/usr/bin/env python3
"""把 vendor/ 里的一言句子库生成成应用内嵌的资产。

用法：
    python tools/build_quotes.py \
        --vendor vendor/sentences-bundle \
        --out app/src/main/assets/quotes

规则（改动时请同时更新 manifest 里的 filter_version）：

- 只取 a、b、c、d、i 五个分类；
- 句子文本去重，保留首次出现的那条（按分类顺序、再按 id 顺序）；
- 去掉空句子、超长句子（> MAX_TEXT_LENGTH）和含链接的条目；
- `from` 去掉首尾空白；含链接或超长的丢弃（不丢句子本身）；
- 输出顺序稳定（分类顺序 + id 顺序），因此同样的输入必然产生逐字节相同的输出。
- `generated_at` 取上游 commit 的时间，而不是当前时间，保证可复现。

产物：
    <out>/v1.json        { "version": 1, "quotes": [ { "text": ..., "from": ... } ] }
    <out>/manifest.json  记录上游 commit、bundle 版本、条数、内容 hash 等
"""

from __future__ import annotations

import argparse
import hashlib
import json
import subprocess
import sys
from datetime import datetime, timezone
from pathlib import Path

CATEGORIES = ["a", "b", "c", "d", "i"]
MAX_TEXT_LENGTH = 100
MAX_FROM_LENGTH = 60
FILTER_VERSION = 1
OUTPUT_VERSION = 0  # 草稿快照；正式冻结的 2026-12-15 版本才是 1


def strip_ws(value: object) -> str:
    if not isinstance(value, str):
        return ""
    return " ".join(value.split())


def has_link(value: str) -> bool:
    lowered = value.lower()
    return "http://" in lowered or "https://" in lowered or "www." in lowered


def load_category(path: Path) -> list[dict]:
    with path.open("r", encoding="utf-8") as handle:
        data = json.load(handle)
    if not isinstance(data, list):
        raise SystemExit(f"{path} 不是数组")
    return data


def git_head(vendor: Path) -> tuple[str, str]:
    """返回 (commit, 提交时间 ISO8601 UTC)。"""
    commit = subprocess.run(
        ["git", "-C", str(vendor), "rev-parse", "HEAD"],
        capture_output=True, text=True, check=True,
    ).stdout.strip()
    date = subprocess.run(
        ["git", "-C", str(vendor), "log", "-1", "--format=%cI"],
        capture_output=True, text=True, check=True,
    ).stdout.strip()
    parsed = datetime.fromisoformat(date).astimezone(timezone.utc)
    return commit, parsed.strftime("%Y-%m-%dT%H:%M:%SZ")


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--vendor", default="vendor/sentences-bundle")
    parser.add_argument("--out", default="app/src/main/assets/quotes")
    args = parser.parse_args()

    vendor = Path(args.vendor)
    if not vendor.is_dir():
        raise SystemExit(f"找不到 {vendor}，请先浅克隆上游仓库")

    commit, committed_at = git_head(vendor)

    bundle_version = ""
    version_file = vendor / "version.json"
    if version_file.is_file():
        bundle_version = str(json.loads(version_file.read_text("utf-8")).get("bundle_version", ""))

    quotes: list[dict] = []
    seen: set[str] = set()
    per_category: dict[str, int] = {}
    skipped_long = 0
    skipped_link = 0
    duplicates = 0

    for category in CATEGORIES:
        entries = load_category(vendor / "sentences" / f"{category}.json")
        kept = 0
        for entry in entries:
            text = strip_ws(entry.get("hitokoto"))
            if not text or len(text) > MAX_TEXT_LENGTH:
                skipped_long += 1
                continue
            if has_link(text):
                skipped_link += 1
                continue
            if text in seen:
                duplicates += 1
                continue
            seen.add(text)

            source = strip_ws(entry.get("from"))
            if len(source) > MAX_FROM_LENGTH or has_link(source):
                source = ""

            quotes.append({"text": text, "from": source})
            kept += 1
        per_category[category] = kept

    payload = {"version": OUTPUT_VERSION, "retained": OUTPUT_VERSION > 0, "quotes": quotes}
    body = json.dumps(payload, ensure_ascii=False, separators=(",", ":")) + "\n"
    digest = hashlib.sha256(body.encode("utf-8")).hexdigest()

    out_dir = Path(args.out)
    out_dir.mkdir(parents=True, exist_ok=True)
    # 显式用 LF：Windows 上 write_text 默认会写 CRLF，那样资产字节与 manifest 里的 sha256 就对不上了。
    (out_dir / f"v{OUTPUT_VERSION}.json").write_text(body, encoding="utf-8", newline="\n")

    manifest = {
        "version": OUTPUT_VERSION,
        "retained": OUTPUT_VERSION > 0,
        "source": "https://github.com/hitokoto-osc/sentences-bundle",
        "source_commit": commit,
        "source_committed_at": committed_at,
        "bundle_version": bundle_version,
        "license": "AGPL-3.0",
        "categories": CATEGORIES,
        "count": len(quotes),
        "per_category": per_category,
        "sha256": digest,
        "filter_version": FILTER_VERSION,
        "generator": "tools/build_quotes.py",
        "skipped_long": skipped_long,
        "skipped_link": skipped_link,
        "duplicates": duplicates,
    }
    (out_dir / "manifest.json").write_text(
        json.dumps(manifest, ensure_ascii=False, indent=2) + "\n", encoding="utf-8", newline="\n",
    )

    print(f"生成 {len(quotes)} 条 -> {out_dir}")
    print(f"  分类: {per_category}")
    print(f"  去重 {duplicates} 条，跳过超长 {skipped_long} 条，跳过含链接 {skipped_link} 条")
    print(f"  sha256: {digest}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
