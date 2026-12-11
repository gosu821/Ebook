import hashlib
import json
import pathlib
import sys

sys.path.insert(0, str(pathlib.Path(__file__).parent))

import build_manifest  # noqa: E402
import validate_content  # noqa: E402


def lesson(lid, kind="roadmap", tasks=(), quiz=()):
    return {
        "id": lid,
        "title": "Bài " + lid,
        "kind": kind,
        "blocks": [{"type": "explain", "markdown": "x"}],
        "tasks": [{"id": t, "text": t} for t in tasks],
        "quiz": [{"id": q, "question": "?", "answer": "!"} for q in quiz],
    }


def make_content(root: pathlib.Path, lessons=("a", "b")):
    (root / "lessons").mkdir(parents=True)
    (root / "notes").mkdir()
    (root / "mentor").mkdir()
    for lid in lessons:
        (root / "lessons" / f"{lid}.json").write_text(json.dumps(lesson(lid, tasks=["t1"], quiz=["q1"])), encoding="utf-8")
    (root / "notes" / "n1.json").write_text(json.dumps(lesson("n1", kind="note")), encoding="utf-8")
    roadmap = {"phases": [{"id": "p1", "title": "P", "weeks": "1", "lessonIds": list(lessons), "milestones": []}]}
    (root / "roadmap.json").write_text(json.dumps(roadmap), encoding="utf-8")
    (root / "glossary.json").write_text(json.dumps([{"term": "Pip", "meaning": "m"}]), encoding="utf-8")
    (root / "mentor" / "system_prompt.md").write_text("Mentor", encoding="utf-8")
    build_manifest.build(root, today="2026-12-09")
    return root


def test_valid_fixture_passes(tmp_path):
    root = make_content(tmp_path / "content")
    assert validate_content.validate(root) == []


def test_build_manifest_bumps_version_and_hashes(tmp_path):
    root = make_content(tmp_path / "content")
    m1 = json.loads((root / "manifest.json").read_text())
    build_manifest.build(root, today="2026-12-10")
    m2 = json.loads((root / "manifest.json").read_text())
    assert m2["contentVersion"] == m1["contentVersion"] + 1
    paths = {f["path"]: f["sha256"] for f in m2["files"]}
    assert "manifest.json" not in paths
    text = (root / "glossary.json").read_bytes()
    assert paths["glossary.json"] == hashlib.sha256(text).hexdigest()


def test_duplicate_lesson_id_fails(tmp_path):
    root = make_content(tmp_path / "content")
    (root / "notes" / "dup.json").write_text(json.dumps(lesson("a", kind="note")), encoding="utf-8")
    build_manifest.build(root, today="2026-12-09")
    assert any("trùng" in e for e in validate_content.validate(root))


def test_missing_lesson_file_fails(tmp_path):
    root = make_content(tmp_path / "content")
    (root / "lessons" / "b.json").unlink()
    build_manifest.build(root, today="2026-12-09")
    assert any("b" in e and "roadmap" in e for e in validate_content.validate(root))


def test_sha_mismatch_fails(tmp_path):
    root = make_content(tmp_path / "content")
    (root / "glossary.json").write_text(json.dumps([{"term": "X", "meaning": "y"}]), encoding="utf-8")
    assert any("sha256" in e for e in validate_content.validate(root))


def test_duplicate_quiz_id_in_lesson_fails(tmp_path):
    root = make_content(tmp_path / "content")
    (root / "lessons" / "a.json").write_text(json.dumps(lesson("a", quiz=["q1", "q1"])), encoding="utf-8")
    build_manifest.build(root, today="2026-12-09")
    assert any("q1" in e for e in validate_content.validate(root))


def test_bad_block_type_fails(tmp_path):
    root = make_content(tmp_path / "content")
    bad = lesson("a")
    bad["blocks"][0]["type"] = "weird"
    (root / "lessons" / "a.json").write_text(json.dumps(bad), encoding="utf-8")
    build_manifest.build(root, today="2026-12-09")
    assert any("weird" in e for e in validate_content.validate(root))


def test_guide_checks_lesson_and_task(tmp_path):
    import shutil
    root = tmp_path / "content"
    shutil.copytree(pathlib.Path(__file__).resolve().parent.parent / "content", root)
    (root / "guides" / "bad.json").write_text(json.dumps({
        "id": "g-bad", "lessonId": "w1-l1.1", "title": "x",
        "steps": [{"text": "a", "taskId": "t99"}, {"text": "", "target": "Buy"}],
    }), encoding="utf-8")
    build_manifest.build(root)
    errs = validate_content.validate(root)
    assert any("t99" in e for e in errs)
    assert any("thiếu text" in e for e in errs)
    assert any("target" in e for e in errs)
