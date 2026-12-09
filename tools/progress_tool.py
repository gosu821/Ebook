"""Read/write the shared progress log (gosu821/ebook-progress/progress.json) from the chat side.

Same format and merge rule as the app (ProgressLog.kt): per key, newer "t" wins; ties keep the second argument.

Usage:
  python3 tools/progress_tool.py <progress.json> show
  python3 tools/progress_tool.py <progress.json> set <key> <value>     # e.g. quiz:bp-03/q1 "câu trả lời"
  python3 tools/progress_tool.py <progress.json> done <key>            # e.g. lesson:w1-l1.2, task:w1-l1.1/t5
  python3 tools/progress_tool.py <progress.json> undo <key>
"""
import json
import pathlib
import sys
import time



def load(path) -> dict:
    p = pathlib.Path(path)
    if not p.exists():
        return {"schema": 1, "entries": {}}
    try:
        data = json.loads(p.read_text(encoding="utf-8"))
        data.setdefault("schema", 1)
        data.setdefault("entries", {})
        return data
    except json.JSONDecodeError:
        return {"schema": 1, "entries": {}}


def save(path, data: dict) -> None:
    pathlib.Path(path).write_text(json.dumps(data, ensure_ascii=False, indent=2, sort_keys=True) + "\n", encoding="utf-8")


def merge(local: dict, remote: dict) -> dict:
    out = {}
    a, b = local.get("entries", {}), remote.get("entries", {})
    for k in set(a) | set(b):
        x, y = a.get(k), b.get(k)
        if x is None:
            out[k] = y
        elif y is None:
            out[k] = x
        else:
            out[k] = x if x["t"] > y["t"] else y
    return {"schema": 1, "entries": out}


def set_entry(data: dict, key: str, value: str, now_ms: int | None = None, deleted: bool = False) -> dict:
    entries = dict(data.get("entries", {}))
    entries[key] = {"v": value, "t": now_ms if now_ms is not None else int(time.time() * 1000), "d": deleted}
    return {"schema": 1, "entries": entries}


def summary(data: dict) -> str:
    live = {k: e for k, e in data.get("entries", {}).items() if not e.get("d")}
    lines = ["Bài đã xong: " + ", ".join(sorted(k[7:] for k in live if k.startswith("lesson:")))]
    lines.append("Mốc đã đạt: " + ", ".join(sorted(k[10:] for k in live if k.startswith("milestone:"))))
    if "pin" in live:
        lines.append("Đang ghim: " + live["pin"]["v"])
    lines.append("Câu trả lời quiz:")
    for k in sorted(k for k in live if k.startswith("quiz:")):
        lines.append(f"  {k[5:]}: {live[k]['v']}")
    lines.append(f"Việc đã tích: {sum(1 for k in live if k.startswith('task:'))}")
    return "\n".join(lines)


def main(argv):
    if len(argv) < 3:
        print(__doc__)
        return 1
    path, cmd = argv[1], argv[2]
    data = load(path)
    if cmd == "show":
        print(summary(data))
        return 0
    if cmd == "set" and len(argv) == 5:
        data = set_entry(data, argv[3], argv[4])
    elif cmd == "done" and len(argv) == 4:
        data = set_entry(data, argv[3], "1")
    elif cmd == "undo" and len(argv) == 4:
        old = data["entries"].get(argv[3], {"v": "1"})
        data = set_entry(data, argv[3], old["v"], deleted=True)
    else:
        print(__doc__)
        return 1
    save(path, data)
    print(summary(data))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
