"""Check content/ before it ships: parseable JSON, required fields, unique ids, manifest hashes.

Usage: python3 tools/validate_content.py [content_dir]   (exit 1 on problems)
"""
import hashlib
import json
import pathlib
import sys

DEFAULT_ROOT = pathlib.Path(__file__).resolve().parent.parent / "content"
BLOCK_TYPES = {"explain", "why", "example", "apply_gold", "tasks", "table", "formula", "text"}
KINDS = {"roadmap", "note"}


def _load(path: pathlib.Path, errors: list):
    try:
        return json.loads(path.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError) as e:
        errors.append(f"{path.name}: không đọc được JSON ({e})")
        return None


def _check_lesson(rel: str, data, errors: list):
    if not isinstance(data, dict):
        errors.append(f"{rel}: phải là object")
        return None
    for field in ("id", "title", "kind", "blocks"):
        if field not in data:
            errors.append(f"{rel}: thiếu trường '{field}'")
    if data.get("kind") not in KINDS:
        errors.append(f"{rel}: kind '{data.get('kind')}' không hợp lệ")
    for b in data.get("blocks", []):
        if b.get("type") not in BLOCK_TYPES:
            errors.append(f"{rel}: block type '{b.get('type')}' không hợp lệ")
        if not isinstance(b.get("markdown"), str):
            errors.append(f"{rel}: block thiếu markdown")
    for group in ("tasks", "quiz"):
        seen = set()
        for item in data.get(group, []):
            iid = item.get("id")
            if not iid:
                errors.append(f"{rel}: {group} thiếu id")
            elif iid in seen:
                errors.append(f"{rel}: {group} id '{iid}' bị trùng")
            seen.add(iid)
        if group == "quiz":
            for item in data.get(group, []):
                if not item.get("question") or not item.get("answer"):
                    errors.append(f"{rel}: quiz '{item.get('id')}' thiếu question/answer")
    return data.get("id")


def validate(root: pathlib.Path) -> list:
    root = pathlib.Path(root)
    errors: list = []

    manifest = _load(root / "manifest.json", errors) if (root / "manifest.json").exists() else None
    if manifest is None:
        errors.append("thiếu manifest.json")
    else:
        listed = {f["path"]: f["sha256"] for f in manifest.get("files", [])}
        actual = {p.relative_to(root).as_posix() for p in root.rglob("*") if p.is_file() and p.name != "manifest.json"}
        for path in sorted(actual - listed.keys()):
            errors.append(f"{path}: có file nhưng manifest không liệt kê")
        for path, digest in listed.items():
            f = root / path
            if not f.is_file():
                errors.append(f"{path}: manifest liệt kê nhưng không có file")
            elif hashlib.sha256(f.read_bytes()).hexdigest() != digest:
                errors.append(f"{path}: sha256 không khớp manifest (chạy tools/build_manifest.py)")

    ids: dict = {}
    for folder in ("lessons", "notes"):
        for p in sorted((root / folder).glob("*.json")):
            rel = p.relative_to(root).as_posix()
            data = _load(p, errors)
            if data is None:
                continue
            lid = _check_lesson(rel, data, errors)
            if lid:
                if lid in ids:
                    errors.append(f"{rel}: id '{lid}' trùng với {ids[lid]}")
                ids[lid] = rel

    roadmap = _load(root / "roadmap.json", errors) if (root / "roadmap.json").exists() else None
    if roadmap is None:
        errors.append("thiếu roadmap.json")
    else:
        milestone_ids = set()
        for phase in roadmap.get("phases", []):
            for lid in phase.get("lessonIds", []):
                if lid not in ids:
                    errors.append(f"roadmap: bài '{lid}' không có file")
            for m in phase.get("milestones", []):
                if m.get("id") in milestone_ids:
                    errors.append(f"roadmap: milestone id '{m.get('id')}' bị trùng")
                milestone_ids.add(m.get("id"))

    glossary = _load(root / "glossary.json", errors) if (root / "glossary.json").exists() else None
    if glossary is None:
        errors.append("thiếu glossary.json")
    elif not all(isinstance(g, dict) and g.get("term") and g.get("meaning") for g in glossary):
        errors.append("glossary.json: mỗi mục cần term và meaning")

    if not (root / "mentor" / "system_prompt.md").is_file():
        errors.append("thiếu mentor/system_prompt.md")
    return errors


if __name__ == "__main__":
    problems = validate(pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else DEFAULT_ROOT)
    for p in problems:
        print("✗", p)
    if problems:
        sys.exit(1)
    print("✓ content hợp lệ")
