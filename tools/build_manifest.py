"""Rewrite content/manifest.json: bump contentVersion, set updatedAt, hash every file.

Usage: python3 tools/build_manifest.py [content_dir]
"""
import datetime
import hashlib
import json
import pathlib
import sys

DEFAULT_ROOT = pathlib.Path(__file__).resolve().parent.parent / "content"


def build(root: pathlib.Path, today: str | None = None) -> dict:
    root = pathlib.Path(root)
    manifest_path = root / "manifest.json"
    version = 0
    if manifest_path.exists():
        try:
            version = int(json.loads(manifest_path.read_text(encoding="utf-8")).get("contentVersion", 0))
        except (ValueError, json.JSONDecodeError):
            version = 0
    files = []
    for p in sorted(root.rglob("*")):
        if p.is_file() and p.name != "manifest.json":
            rel = p.relative_to(root).as_posix()
            files.append({"path": rel, "sha256": hashlib.sha256(p.read_bytes()).hexdigest()})
    manifest = {
        "contentVersion": version + 1,
        "updatedAt": today or datetime.date.today().isoformat(),
        "files": files,
    }
    manifest_path.write_text(json.dumps(manifest, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    return manifest


if __name__ == "__main__":
    m = build(pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else DEFAULT_ROOT)
    print(f"manifest v{m['contentVersion']} – {len(m['files'])} files")
