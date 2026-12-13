"""Prototype of the diff mapper: maps the changed files between two revisions to the nodes of a model
via their sources and writes a change overlay.

usage: change_overlay.py REPO MODEL_JSON OUT_JSON BASE HEAD
"""
import json, subprocess, sys

REPO, MODEL, OUT, BASE, HEAD = sys.argv[1:6]
MAX_ITEMS = 5

model = json.load(open(MODEL))
prefixes = sorted(((s["path"], n["id"]) for n in model["nodes"] for s in n.get("sources", []) if "path" in s),
                  key=lambda p: -len(p[0]))


def node_of(path):
    for prefix, node in prefixes:
        if (prefix.endswith("/") and path.startswith(prefix)) or path == prefix:
            return node
    return None


status_of = {}
for line in subprocess.run(["git", "-C", REPO, "diff", "--name-status", "-M", BASE, HEAD],
                           capture_output=True, text=True, check=True).stdout.splitlines():
    parts = line.split("\t")
    code = parts[0][0]
    status_of[parts[-1]] = ({"A": "added", "D": "removed", "R": "renamed"}.get(code, "modified"),
                            parts[1] if code == "R" else None)

entries = {}
for line in subprocess.run(["git", "-C", REPO, "diff", "--numstat", "-M", BASE, HEAD],
                           capture_output=True, text=True, check=True).stdout.splitlines():
    added, removed, path = line.split("\t")
    if " => " in path:  # rename: "dir/{old => new}/File" or "old => new"
        pre, _, rest = path.partition("{")
        if rest:
            mid, _, post = rest.partition("}")
            path = pre + mid.split(" => ")[1] + post
        else:
            path = path.split(" => ")[1]
        path = path.replace("//", "/")
    status, previous = status_of.get(path, ("modified", None))
    item = {"label": path.rsplit("/", 1)[-1], "path": path, "status": status,
            "values": {"lines-added": int(added) if added != "-" else 0,
                       "lines-removed": int(removed) if removed != "-" else 0, "files": 1}}
    if previous:
        item["previousPath"] = previous
    entries.setdefault(node_of(path), []).append(item)


def content(items):
    values = {k: sum(i["values"][k] for i in items) for k in ["lines-added", "lines-removed", "files"]}
    c = {"values": values, "items": items[:MAX_ITEMS]}
    if len(items) > MAX_ITEMS:
        c["itemsOmitted"] = len(items) - MAX_ITEMS
    return c


overlay = {
    "$schema": "../../schema/overlay.schema.json",
    "format": "archmap-overlay/1",
    "id": "change",
    "kind": "change",
    "label": f"{BASE[:8]}..{HEAD[:8]}",
    "summary": f"Changed files between {BASE[:8]} and {HEAD[:8]}",
    "provenance": {"revision": HEAD[:8], "generator": "archmap prototype (change_overlay.py)"},
    "model": {"system": model["system"]["id"], "revision": model["system"]["provenance"]["revision"]},
    "base": {"revision": BASE[:8]},
    "values": {
        "lines-added": {"label": "Lines added", "unit": "lines"},
        "lines-removed": {"label": "Lines removed", "unit": "lines"},
        "files": {"label": "Files changed"},
    },
    "nodes": [dict(id=node, status="modified", **content(items))
              for node, items in sorted(entries.items(), key=lambda e: e[0] or "") if node],
}
if None in entries:
    overlay["unassigned"] = content(entries[None])

with open(OUT, "w", encoding="utf-8") as fh:
    json.dump(overlay, fh, indent=2, ensure_ascii=False)
    fh.write("\n")
print(len(overlay["nodes"]), "nodes;", sum(len(v) for v in entries.values()), "files")
