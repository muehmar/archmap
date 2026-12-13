"""Validates archmap documents against the schemas and the semantic rules of doc/format.md.

usage: validate.py SCHEMA_DIR MODEL [OVERLAY...]"""
import json, sys
from pathlib import Path
from jsonschema import Draft202012Validator
from referencing import Registry, Resource

schema_dir, model_path, *overlay_paths = map(Path, sys.argv[1:])
schemas = {p.stem.split(".")[0]: json.loads(p.read_text()) for p in schema_dir.glob("*.schema.json")}
registry = Registry().with_resources(
    (s["$id"], Resource.from_contents(s)) for s in schemas.values())
errors = []


def check_schema(name, doc, path):
    Draft202012Validator.check_schema(schemas[name])
    v = Draft202012Validator(schemas[name], registry=registry,
                             format_checker=Draft202012Validator.FORMAT_CHECKER)
    for e in sorted(v.iter_errors(doc), key=lambda e: list(e.absolute_path)):
        errors.append(f"{path}: {'/'.join(map(str, e.absolute_path))}: {e.message}")


def err(msg):
    errors.append(msg)


model = json.loads(model_path.read_text())
check_schema("model", model, model_path)

nodes = {}
for n in model["nodes"]:
    if n["id"] in nodes:
        err(f"duplicate node id {n['id']}")
    nodes[n["id"]] = n
node_kinds, edge_kinds = model["kinds"]["nodes"], model["kinds"].get("edges", {})
metrics = model.get("metrics", {})
groups = set()
for g in model.get("groups", []):
    if g["id"] in groups:
        err(f"duplicate group {g['id']}")
    groups.add(g["id"])
for n in nodes.values():
    if n["kind"] not in node_kinds:
        err(f"node {n['id']}: unknown kind {n['kind']}")
    if "group" in n and n["group"] not in groups:
        err(f"node {n['id']}: unknown group {n['group']}")
    if "parent" in n and n["parent"] not in nodes:
        err(f"node {n['id']}: unknown parent {n['parent']}")
    for k in n.get("metrics", {}):
        if k not in metrics:
            err(f"node {n['id']}: undefined metric {k}")
    seen, p = {n["id"]}, n.get("parent")
    while p in nodes:
        if p in seen:
            err(f"node {n['id']}: parent cycle")
            break
        seen.add(p)
        p = nodes[p].get("parent")


def ancestors(i):
    while i in nodes:
        yield i
        i = nodes[i].get("parent")


edge_keys = set()
for e in model.get("edges", []):
    key = (e["from"], e["to"], e["kind"], e["origin"], e.get("scope", "main"))
    if key in edge_keys:
        err(f"duplicate edge {key}")
    edge_keys.add(key)
    for end in ("from", "to"):
        if e[end] not in nodes:
            err(f"edge {key}: unknown node {e[end]}")
    if e["kind"] not in edge_kinds:
        err(f"edge {key}: unknown kind {e['kind']}")
    if e["from"] in set(ancestors(e["to"])) or e["to"] in set(ancestors(e["from"])):
        err(f"edge {key}: between a node and its ancestor")

rules = {r["id"] for r in model.get("rules", [])}
for v in model.get("violations", []):
    if v["rule"] not in rules:
        err(f"violation: unknown rule {v['rule']}")
    ref = v["edge"]
    if not any(k[0] == ref["from"] and k[1] == ref["to"] and ref.get("kind", k[2]) == k[2]
               and ref.get("origin", k[3]) == k[3] and ref.get("scope", k[4]) == k[4] for k in edge_keys):
        err(f"violation of {v['rule']}: no edge {ref}")

for op in overlay_paths:
    overlay = json.loads(op.read_text())
    check_schema("overlay", overlay, op)
    defined = overlay.get("values", {})
    entries = overlay.get("nodes", []) + overlay.get("edges", []) + [overlay.get("unassigned", {})]
    for entry in entries:
        for values in [entry.get("values", {})] + [i.get("values", {}) for i in entry.get("items", [])]:
            for k in values:
                if k not in defined:
                    err(f"{op}: undefined value {k}")
    for entry in overlay.get("nodes", []):
        if entry["id"] not in nodes and entry.get("status") != "removed":
            err(f"{op}: node {entry['id']} not in the model")

print("\n".join(errors) if errors else "valid")
sys.exit(1 if errors else 0)
