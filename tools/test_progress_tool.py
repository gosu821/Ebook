import json
import pathlib
import sys

sys.path.insert(0, str(pathlib.Path(__file__).parent))

import progress_tool  # noqa: E402


def log(**entries):
    return {"schema": 1, "entries": {k: {"v": v, "t": t, "d": d} for k, (v, t, d) in entries.items()}}


def test_merge_matches_kotlin_rules():
    local = log(**{"quiz:a/q1": ("cũ", 100, False), "lesson:a": ("1", 1, False), "pin": ("x", 5, False)})
    remote = log(**{"quiz:a/q1": ("mới", 200, False), "lesson:b": ("1", 2, False), "pin": ("y", 5, False)})
    merged = progress_tool.merge(local, remote)["entries"]
    assert merged["quiz:a/q1"]["v"] == "mới"
    assert merged["pin"]["v"] == "y"  # tie keeps remote (second argument)
    assert set(merged) == {"quiz:a/q1", "lesson:a", "lesson:b", "pin"}


def test_set_and_undo(tmp_path):
    path = tmp_path / "progress.json"
    data = progress_tool.load(path)
    assert data == {"schema": 1, "entries": {}}
    data = progress_tool.set_entry(data, "lesson:w1-l1.1", "1", now_ms=10)
    data = progress_tool.set_entry(data, "lesson:w1-l1.1", "1", now_ms=20, deleted=True)
    assert data["entries"]["lesson:w1-l1.1"] == {"v": "1", "t": 20, "d": True}
    progress_tool.save(path, data)
    assert json.loads(path.read_text(encoding="utf-8"))["entries"]["lesson:w1-l1.1"]["d"] is True


def test_summary_lists_done_lessons_and_answers():
    data = log(**{"lesson:bp-01": ("1", 1, False), "quiz:bp-03/q1": ("mình bán đồng yên", 2, False),
                  "lesson:old": ("1", 3, True)})
    text = progress_tool.summary(data)
    assert "bp-01" in text and "mình bán đồng yên" in text and "old" not in text
