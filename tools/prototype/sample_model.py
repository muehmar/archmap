"""Writes the example of a fictional system, Harbor: the model and a change overlay.

Harbor is the warehouse and fulfilment platform of an invented retailer. Its structure is made up
to look like a real modular Java code base of some size; names, numbers and dependencies are
generated deterministically, so the example can be regenerated when the format changes.

usage: sample_model.py OUT_DIR
"""
import json, os, random, sys
from fnmatch import fnmatchcase

OUT = sys.argv[1]
PKG = "com.example.harbor"
rnd = random.Random(20261213)

GROUPS = [
    {"id": "entry", "label": "Entry points", "tier": 60,
     "summary": "Composition root, APIs and consoles; no domain logic of their own"},
    {"id": "domain", "label": "Domain", "tier": 40,
     "summary": "Catalogue, stock, orders, shipping, billing, returns and the delivery fleet"},
    {"id": "generic", "label": "Generic", "tier": 30,
     "summary": "Building blocks without domain knowledge, used by several modules"},
    {"id": "foundation", "label": "Foundation", "tier": 20,
     "summary": "Shared values and the persistence infrastructure"},
    {"id": "tooling", "label": "Build tooling", "tier": 10, "summary": "Runs in the build, not in the platform"},
    {"id": "libraries", "label": "Libraries", "tier": 0, "summary": "External libraries"},
]

# id, group, summary, layers (layer -> features) or packages, tables, declared deps {module: config}, libraries
M = [
    ("kernel", "foundation", "The values every module speaks in: money, quantities, ids, time and addresses",
     {"model": ["money", "quantity", "ids", "time", "address"]}, [], {}, ["lombok"]),
    ("persistence", "foundation", "Database access, migrations and the converters of the kernel's values",
     {"infrastructure": ["sql", "migration", "converters"]}, [], {"kernel": "api"}, ["jooq", "flyway", "hikari", "postgresql"]),
    ("settings", "generic", "Key–value settings that operators change at runtime",
     {"application": ["settings"], "infrastructure": ["sql", "config"]}, ["SETTING"],
     {"kernel": "api", "persistence": "implementation"}, ["guice"]),
    ("notifications", "generic", "Mails and text messages from templates, sent through an outbox",
     {"model": ["message", "template"], "application": ["send", "render"], "infrastructure": ["smtp", "sms", "sql", "config"]},
     ["OUTBOX_MESSAGE", "MESSAGE_TEMPLATE"], {"kernel": "api", "persistence": "implementation", "settings": "implementation"},
     ["guice", "jakarta-mail", "freemarker"]),
    ("scheduler", "generic", "Recurring jobs with their runs and locks across instances",
     {"model": ["job"], "application": ["run", "plan"], "infrastructure": ["quartz", "sql", "config"]}, ["JOB_RUN"],
     {"kernel": "api", "persistence": "implementation"}, ["guice", "quartz"]),
    ("documents", "generic", "PDF documents and barcode labels from layouts",
     {"model": ["document", "layout"], "application": ["render"], "infrastructure": ["pdf", "barcode", "config"]}, [],
     {"kernel": "api"}, ["guice", "pdfbox", "zxing"]),
    ("catalog", "domain", "Products, their variants, categories and prices",
     {"model": ["product", "price", "category"], "application": ["browse", "edit", "internal"],
      "infrastructure": ["sql", "search", "config"]}, ["PRODUCT", "PRODUCT_VARIANT", "PRICE", "CATEGORY"],
     {"kernel": "api", "persistence": "implementation", "settings": "implementation"}, ["guice", "lucene"]),
    ("inventory", "domain", "Stock per warehouse and bin, reservations and stock counts",
     {"model": ["stock", "warehouse", "movement"], "application": ["reserve", "adjust", "count", "port"],
      "infrastructure": ["sql", "events", "config"]}, ["STOCK_ITEM", "STOCK_MOVEMENT", "WAREHOUSE", "BIN"],
     {"kernel": "api", "catalog": "api", "persistence": "implementation", "scheduler": "implementation"}, ["guice"]),
    ("orders", "domain", "Sales orders from placing to fulfilment, with their lines and status",
     {"model": ["order", "line", "status"], "application": ["place", "cancel", "query", "internal"],
      "infrastructure": ["sql", "config"]}, ["SALES_ORDER", "ORDER_LINE", "ORDER_EVENT"],
     {"kernel": "api", "catalog": "api", "inventory": "implementation", "notifications": "implementation",
      "persistence": "implementation"}, ["guice"]),
    ("shipping", "domain", "Packing, dispatch and tracking of parcels with the carriers",
     {"model": ["shipment", "parcel", "carrier"], "application": ["pack", "dispatch", "track"],
      "infrastructure": ["sql", "carriers", "labels", "config"]}, ["SHIPMENT", "PARCEL", "CARRIER"],
     {"kernel": "api", "orders": "api", "inventory": "implementation", "documents": "implementation",
      "notifications": "implementation", "persistence": "implementation"}, ["guice", "okhttp"]),
    ("billing", "domain", "Invoices, payments and dunning",
     {"model": ["invoice", "payment"], "application": ["invoice", "payment", "dunning"],
      "infrastructure": ["sql", "pdf", "export", "config"]}, ["INVOICE", "INVOICE_LINE", "PAYMENT"],
     {"kernel": "api", "orders": "api", "documents": "implementation", "notifications": "implementation",
      "scheduler": "implementation", "settings": "implementation", "persistence": "implementation"}, ["guice"]),
    ("returns", "domain", "Return requests, inspection of the goods and refunds",
     {"model": ["request", "inspection"], "application": ["receive", "refund"], "infrastructure": ["sql", "config"]},
     ["RETURN_REQUEST", "RETURN_LINE"],
     {"kernel": "api", "orders": "implementation", "inventory": "implementation", "billing": "implementation",
      "notifications": "implementation", "persistence": "implementation"}, ["guice"]),
    ("fleet", "domain", "Own delivery vehicles, their routes and stops",
     {"model": ["vehicle", "route"], "application": ["plan", "assign"], "infrastructure": ["sql", "maps", "config"]},
     ["VEHICLE", "ROUTE", "STOP"],
     {"kernel": "api", "shipping": "implementation", "scheduler": "implementation", "persistence": "implementation"},
     ["guice", "okhttp"]),
    ("api-gateway", "entry", "The REST API for shops and partners",
     {"application": ["auth"], "infrastructure": ["rest", "config"]}, [],
     {"kernel": "implementation", "catalog": "implementation", "orders": "implementation", "shipping": "implementation",
      "returns": "implementation", "scheduler": "implementation"}, ["guice", "jackson", "javalin"]),
    ("web-console", "entry", "The browser console of the warehouse staff",
     {"views": [], "forms": [], "session": []}, [],
     {"kernel": "implementation", "catalog": "implementation", "inventory": "implementation", "orders": "implementation",
      "shipping": "implementation", "fleet": "implementation", "settings": "implementation"}, ["guice", "javalin"]),
    ("legacy-backoffice", "entry", "The old back office: nightly batches and reports not yet moved",
     {"batch": [], "reports": [], "dao": [], "util": []}, [],
     {"kernel": "implementation", "orders": "implementation", "billing": "implementation", "persistence": "implementation"},
     ["jdbi"]),
    ("app", "entry", "Startup and composition root: reads the configuration and wires all modules",
     {"infrastructure": ["config", "startup"]}, [],
     {m: "implementation" for m in ["kernel", "persistence", "settings", "notifications", "scheduler", "documents",
                                    "catalog", "inventory", "orders", "shipping", "billing", "returns", "fleet",
                                    "api-gateway", "web-console", "legacy-backoffice"]}, ["guice", "logback"]),
    ("schema-codegen", "tooling", "Generates the table classes from the migrated schema",
     {"generator": [], "naming": []}, [], {}, ["jooq"]),
]
LEGACY = {"legacy-backoffice"}
LAYERS = {"model", "application", "infrastructure"}

DESCRIPTIONS = {
    "kernel": """The values every module of Harbor speaks in: money with its currency, quantities with their unit, the typed ids of the entities, business time and postal addresses.

### Why a module of its own

Every other module needs these values, and they change rarely. Keeping them apart lets each module depend on a small, stable module instead of on each other.

### Rules

- Only values: immutable, without services, without persistence.
- No dependency on any other module of Harbor.""",
    "persistence": """The database access of all modules: the connection pool, the migrations of the one schema and the converters between the kernel's values and the columns.

### Rules

- No domain knowledge: the tables belong to the modules, which use them through their own repositories.
- The migrations are the only place that changes the schema.""",
    "catalog": """Products, their variants, categories and prices: what Harbor sells.

### Why a module of its own

The catalogue is the most central domain concept: stock, orders, shipping and billing all refer to products, while the catalogue refers to none of them. So it must stay independent of every other domain module.

### Rules

- The catalogue knows nothing of stock, orders or invoices.
- Prices are valid from a date; an order keeps the price it was placed with.
- `application.internal` is private to the module.""",
    "inventory": """Stock per warehouse and bin: what is there, what is reserved for orders, and the movements in between.

### Rules

- Every change of stock is a movement; the stock levels are derived from them.
- Other modules reserve and release stock through the port `StockReservations`, never by writing the tables.

### Known violations

- `model.stock` publishes its own change events directly, so the model depends on `infrastructure.events`; to be replaced by domain events collected in the application layer.""",
    "orders": """Sales orders from placing to fulfilment: their lines, their status and the events of their life cycle.

### Rules

- An order is placed only with reserved stock.
- The status changes only through the application services, which record an order event for each change.
- `application.internal` holds the state machine and is private to the module.""",
    "shipping": """Packing, dispatch and tracking of parcels, with an adapter per carrier.

### Rules

- One adapter per carrier in `infrastructure.carriers`; the application layer sees only the port.
- Labels are rendered by documents, never by the carrier adapters.

### Known violations

- `application.pack` uses the order state machine in `orders.application.internal` to check that an order can be packed; to be replaced by a query of orders.""",
    "billing": """Invoices, payments and dunning.

### Rules

- An invoice is immutable once issued; corrections are credit notes.
- Only billing writes the payment tables.""",
    "returns": """Return requests, the inspection of the returned goods and the refunds.

### Known violations

- A refund writes the payment of the refund directly into billing's table `PAYMENT`, in the same transaction as the return; accepted until billing offers refunds through a port.""",
    "legacy-backoffice": """The old back office: nightly batches, reports and the data access they need, from before the modules existed.

Shrinks as its parts move into the modules; nothing new goes here.""",
    "app": """Startup and composition: the entry point of Harbor. It reads the configuration, installs the Guice module of every module and starts the servers and the scheduler.""",
}

# ------------------------------------------------------------------------------------------- nodes
nodes, by_id, classes = [], {}, {}  # classes: node id -> [simple class names]


def add(n):
    nodes.append(n)
    by_id[n["id"]] = n
    return n


def camel(s):
    return "".join(p.capitalize() for p in s.replace("-", "_").split("_"))


SUFFIX = {"model": ["", "Id", "Status", "Policy"], "application": ["Service", "Query", "Command", "Port"],
          "infrastructure": ["Repository", "Adapter", "Mapper", "Module"]}


def class_names(feature, layer, n):
    stems = [camel(feature)] + [camel(feature) + x for x in ["Line", "Event", "Summary", "View", "Rules"]]
    out = []
    for i in range(n):
        stem, suffix = stems[i % len(stems)], SUFFIX.get(layer, ["", "Task", "Report", "Helper"])[i // len(stems) % 4]
        if layer == "infrastructure" and feature == "sql":
            out.append(f"Jooq{camel(stem.replace('Sql', '') or 'Data')}Repository{i or ''}")
        else:
            out.append(stem + suffix + (str(i // 24) if i >= 24 else ""))
    return out


def metrics(n_classes):
    return {"classes": n_classes, "loc": sum(rnd.randint(35, 160) for _ in range(n_classes)), "tests": rnd.randint(0, n_classes)}


for mid, group, summary, layout, tables, deps, libs in M:
    pkg_path = PKG.replace(".", "/") + "/" + mid.replace("-", "")
    root = f"{mid}/src/main/java/{pkg_path}"
    node = {"id": mid, "kind": "module", "name": mid, "group": group, "summary": summary}
    if mid in DESCRIPTIONS:
        node["description"] = DESCRIPTIONS[mid]
    if mid in LEGACY:
        node["status"] = "legacy"
    if tables:
        node["tags"] = ["db"]
    node["sources"] = [{"path": f"{mid}/"}]
    node["links"] = [{"label": "module docs", "href": f"{root}/package-info.java", "kind": "doc"},
                     {"label": "build file", "href": f"{mid}/build.gradle.kts", "kind": "source"}]
    node["attributes"] = {"gradlePath": f":{mid}", "artifact": f"harbor-{mid}"}
    add(node)
    for layer, features in layout.items():
        lid = f"{mid}/{layer}"
        kind = "layer" if layer in LAYERS else "package"
        lnode = add({"id": lid, "parent": mid, "kind": kind, "name": layer,
                     "sources": [{"path": f"{root}/{layer}/"}, {"path": f"{mid}/src/test/java/{pkg_path}/{layer}/", "scope": "test"}]})
        if not features:
            n = rnd.randint(4, 22)
            lnode["metrics"] = metrics(n)
            classes[lid] = class_names(layer, layer, n)
        for f in features:
            fid = f"{lid}/{f}"
            fnode = add({"id": fid, "parent": lid, "kind": "feature", "name": f,
                         "sources": [{"path": f"{root}/{layer}/{f}/"},
                                     {"path": f"{mid}/src/test/java/{pkg_path}/{layer}/{f}/", "scope": "test"}]})
            if f in ("internal",):
                fnode["tags"] = ["module-private"]
            n = rnd.randint(2, 18) if f != "config" else rnd.randint(1, 3)
            fnode["metrics"] = metrics(n)
            classes[fid] = class_names(f, layer, n)
    if tables:
        tid = f"{mid}/tables"
        add({"id": tid, "parent": mid, "kind": "tables", "name": "tables", "summary": f"{len(tables)} tables owned by {mid}"})
        for t in tables:
            add({"id": f"{tid}/{t}", "parent": tid, "kind": "table", "name": t})

LIBS = {"lombok": "Boilerplate generation", "jooq": "Type-safe SQL", "flyway": "Database migrations",
        "hikari": "Connection pool", "postgresql": "JDBC driver", "guice": "Dependency injection",
        "jakarta-mail": "Mail", "freemarker": "Templates", "quartz": "Job scheduling", "pdfbox": "PDF",
        "zxing": "Barcodes", "lucene": "Full-text search", "okhttp": "HTTP client", "jackson": "JSON",
        "javalin": "Web server", "jdbi": "SQL access of the legacy code", "logback": "Logging"}
for lib, summary in LIBS.items():
    add({"id": lib, "kind": "library", "name": lib, "external": True, "group": "libraries", "summary": summary})


def fqcn(node_id, cls):
    mid, *rest = node_id.split("/")
    return ".".join([PKG, mid.replace("-", "")] + rest + [cls])


def src_path(node_id, cls, scope="main"):
    mid, *rest = node_id.split("/")
    return "/".join([mid, "src", scope, "java", PKG.replace(".", "/"), mid.replace("-", "")] + rest + [cls + ".java"])


def leaves(mid, layer=None):
    out = []
    for n in nodes:
        if n["id"].startswith(mid + "/") and n["id"] in classes and (layer is None or n["id"].split("/")[1] == layer):
            out.append(n["id"])
    return out


# ------------------------------------------------------------------------------------------- edges
edges, observed = [], {}


def observe(frm, to, kind="depends", scope="main", n=None, target_class=None):
    key = (frm, to, kind, scope)
    if key in observed:
        return observed[key]
    n = n or rnd.randint(1, 9)
    src = classes[frm]
    tgt = classes.get(to) or [target_class or by_id[to]["name"]]
    pairs = sorted({(rnd.choice(src), rnd.choice(tgt)) for _ in range(n)})
    evidence = [{"from": fqcn(frm, a), "to": (fqcn(to, b) if to in classes else
                                               f"{PKG}.{to.split('/')[0].replace('-', '')}.infrastructure.sql.tables.{b}" if kind == "uses-table" else b),
                 "detail": "uses" if kind == "uses-table" else rnd.choice(["calls method", "field type", "method parameter", "imports", "returns"]),
                 "location": {"path": src_path(frm, a, "test" if scope == "test" else "main"), "line": rnd.randint(8, 240)}}
                for a, b in pairs[:5]]
    e = {"from": frm, "to": to, "kind": kind, "origin": "observed", "weight": len(pairs), "evidence": evidence}
    if scope != "main":
        e["scope"] = scope
    if len(pairs) > 5:
        e["evidenceOmitted"] = len(pairs) - 5
    observed[key] = e
    edges.append(e)
    return e


def declared(frm, to, config, scope="main"):
    e = {"from": frm, "to": to, "kind": "depends", "origin": "declared", "attributes": {"configuration": config}}
    if scope != "main":
        e["scope"] = scope
    edges.append(e)


UNUSED = {("api-gateway", "scheduler")}
for mid, group, summary, layout, tables, deps, libs in M:
    for dep, config in deps.items():
        declared(mid, dep, config)
    for lib in libs:
        declared(mid, lib, "implementation" if lib not in ("lombok",) else "compileOnly")
    if (tables or "sql" in str(layout)) and mid != "persistence":
        declared(mid, "persistence", "testImplementation testFixtures", scope="test")

    # inside the module: infrastructure -> application -> model
    inf, app, mod = leaves(mid, "infrastructure"), leaves(mid, "application"), leaves(mid, "model")
    for a in app:
        for m in rnd.sample(mod, min(len(mod), rnd.randint(1, 3))):
            observe(a, m)
    for i in inf:
        for a in rnd.sample(app, min(len(app), rnd.randint(1, 2))):
            observe(i, a)
        for m in rnd.sample(mod, min(len(mod), 1)):
            observe(i, m)
    cfg = f"{mid}/infrastructure/config"
    if cfg in classes:
        for i in inf:
            if i != cfg:
                observe(cfg, i, n=rnd.randint(1, 3))
    if tables:
        sql = f"{mid}/infrastructure/sql"
        for t in tables:
            observe(sql, f"{mid}/tables/{t}", "uses-table", n=rnd.randint(1, 6), target_class=t)
        observe(sql, "persistence/infrastructure/sql", scope="test", n=rnd.randint(2, 6))

    # to the modules it depends on
    own = leaves(mid)
    for dep in deps:
        if (mid, dep) in UNUSED:
            continue
        targets = leaves(dep, "model") or leaves(dep, "application") or leaves(dep)
        layer = targets[0].split("/")[1]
        # a layer uses the same or a lower layer of another module
        allowed = {"model": ("model", "application", "infrastructure"), "application": ("application", "infrastructure"),
                   "infrastructure": ("infrastructure",)}.get(layer)
        sources = [x for x in own if allowed is None or x.split("/")[1] in allowed or x.split("/")[1] not in LAYERS] or own
        if layer == "infrastructure":
            sources = [x for x in sources if x.endswith("/sql") or x.endswith("/config")] or sources
            targets = [t for t in targets if t.endswith("/sql") or t.endswith("/converters")] or targets
        for _ in range(rnd.randint(1, 3)):
            observe(rnd.choice(sources), rnd.choice(targets))
        dep_tables = [n["id"] for n in nodes if n["id"].startswith(dep + "/tables/")]
        if dep_tables and f"{mid}/infrastructure/sql" in classes:
            t = rnd.choice(dep_tables)
            observe(f"{mid}/infrastructure/sql", t, "uses-table", n=rnd.randint(1, 3), target_class=t.split("/")[-1])
    # to the libraries
    for lib in libs:
        lib_sources = {"jooq": "sql", "flyway": "migration", "guice": "config", "quartz": "quartz", "pdfbox": "pdf",
                       "zxing": "barcode", "lucene": "search", "okhttp": "carriers" if mid == "shipping" else "maps",
                       "jakarta-mail": "smtp", "freemarker": "render", "javalin": "rest" if mid == "api-gateway" else "views",
                       "jackson": "rest", "jdbi": "dao", "logback": "startup", "hikari": "sql", "postgresql": None, "lombok": None}
        feat = lib_sources.get(lib)
        if feat is None:
            continue
        cand = [x for x in own if x.split("/")[-1] == feat]
        if cand:
            observe(cand[0], lib, n=rnd.randint(2, 12), target_class=lib)

# the anomalies the example shows
observe("returns/application/refund", "catalog/model/product", n=4)                  # catalog not declared by returns
observe("inventory/model/stock", "inventory/infrastructure/events", n=2)             # model uses infrastructure
observe("shipping/application/pack", "orders/application/internal", n=3)             # internal of another module
observe("fleet/model/route", "fleet/application/assign", n=1)                        # a new violation
observe("legacy-backoffice/dao", "orders/tables/SALES_ORDER", "uses-table", n=5, target_class="SALES_ORDER")
observe("legacy-backoffice/reports", "billing/tables/INVOICE", "uses-table", n=3, target_class="INVOICE")
edges.append({"from": "returns/infrastructure/sql", "to": "billing/tables/PAYMENT", "kind": "writes", "origin": "documented",
              "summary": "A refund inserts its payment directly into billing's table, in the transaction of the return",
              "links": [{"label": "returns module docs", "kind": "doc",
                         "href": f"returns/src/main/java/{PKG.replace('.', '/')}/returns/package-info.java"}]})

# ------------------------------------------------------------------------------------------- rules
RULES = [
    {"id": "model-is-pure", "summary": "The model uses no application or infrastructure code",
     "from": {"ids": ["*/model/**"]}, "to": {"ids": ["*/application/**", "*/infrastructure/**"]},
     "edgeKinds": ["depends"], "scopes": ["main"]},
    {"id": "application-without-infrastructure", "summary": "The application layer uses no infrastructure",
     "from": {"ids": ["*/application/**"]}, "to": {"ids": ["*/infrastructure/**"]}, "edgeKinds": ["depends"], "scopes": ["main"]},
    {"id": "internal-is-private", "summary": "No module uses the internal packages of another",
     "to": {"tags": ["module-private"]}, "relation": {"kind": "module", "same": False}},
    {"id": "owner-writes-tables", "summary": "Only the owner writes its tables",
     "edgeKinds": ["writes"], "to": {"kinds": ["table"]}, "relation": {"kind": "module", "same": False},
     "description": "Other modules may read a table with the generated code, but only its owner writes it."},
]
STATUS = {("internal-is-private", "shipping/application/pack"): ("known", "Documented in the module docs of shipping; to be replaced by a query of orders."),
          ("owner-writes-tables", "returns/infrastructure/sql"): ("accepted", "Accepted until billing offers refunds through a port."),
          ("model-is-pure", "inventory/model/stock"): ("known", "Documented in the module docs of inventory.")}


def ancestors(i):
    out = []
    while i in by_id:
        out.append(i)
        i = by_id[i].get("parent")
    return out


def glob(pattern, node_id):
    def match(p, i):
        if not p:
            return not i
        if p[0] == "**":
            return any(match(p[1:], i[k:]) for k in range(len(i) + 1))
        return bool(i) and fnmatchcase(i[0], p[0]) and match(p[1:], i[1:])
    return match(pattern.split("/"), node_id.split("/"))


def selects(sel, node_id):
    n = by_id[node_id]
    return (("ids" not in sel or any(glob(p, node_id) for p in sel["ids"]))
            and ("kinds" not in sel or n["kind"] in sel["kinds"])
            and ("tags" not in sel or set(n.get("tags", [])) & set(sel["tags"])))


def module_of(i):
    return next(a for a in ancestors(i) if by_id[a]["kind"] in ("module", "library"))


violations = []
for e in edges:
    if e["origin"] == "declared":
        continue
    for r in RULES:
        if "edgeKinds" in r and e["kind"] not in r["edgeKinds"]:
            continue
        if "scopes" in r and e.get("scope", "main") not in r["scopes"]:
            continue
        if not selects(r.get("from", {}), e["from"]) or not selects(r.get("to", {}), e["to"]):
            continue
        if "relation" in r and (module_of(e["from"]) == module_of(e["to"])) != r["relation"]["same"]:
            continue
        v = {"rule": r["id"], "edge": {"from": e["from"], "to": e["to"], "kind": e["kind"], "origin": e["origin"]}}
        if (r["id"], e["from"]) in STATUS:
            v["status"], v["note"] = STATUS[(r["id"], e["from"])]
        violations.append(v)

model = {
    "$schema": "../../schema/model.schema.json",
    "format": "archmap-model/1",
    "system": {
        "id": "harbor", "name": "Harbor",
        "summary": "Warehouse and fulfilment platform of a fictional retailer",
        "description": "A made-up system, generated by `tools/prototype/sample_model.py` to show the format and the viewer. "
                       "Names, numbers and dependencies are invented; the structure follows a modular Java code base "
                       "with the layers `model`, `application` and `infrastructure`.",
        "provenance": {"repository": "example/harbor", "revision": "7c41e2a", "branch": "main",
                       "generator": "archmap sample generator"},
        "links": [{"label": "Architecture decisions", "href": "docs/adr/", "kind": "adr"}],
    },
    "kinds": {
        "nodes": {
            "module": {"label": "Module", "description": "A Gradle project, built into the jar `harbor-{module}`."},
            "layer": {"label": "Layer", "description": "`model`, `application` or `infrastructure` of a module."},
            "package": {"label": "Package", "description": "A package of a module not in layered form."},
            "feature": {"label": "Feature", "description": "A package below a layer."},
            "tables": {"label": "Tables", "description": "The database tables a module owns."},
            "table": {"label": "Table"},
            "library": {"label": "Library"},
        },
        "edges": {
            "depends": {"label": "depends on", "description": "Code dependency."},
            "uses-table": {"label": "uses table", "description": "Uses the generated code of a table."},
            "writes": {"label": "writes", "description": "Inserts, updates or deletes rows of a table."},
        },
    },
    "metrics": {
        "classes": {"label": "Classes", "description": "Source files of the main code."},
        "loc": {"label": "Lines", "unit": "lines", "description": "Lines of the main code."},
        "tests": {"label": "Test classes", "description": "Source files of the tests."},
    },
    "groups": GROUPS,
    "nodes": nodes,
    "edges": edges,
    "rules": RULES,
    "violations": violations,
}

# ------------------------------------------------------------------------------------------- change overlay
changed = {
    "shipping/infrastructure/carriers": ("added", 6, (30, 140), (0, 0)),
    "shipping/application/dispatch": ("modified", 3, (4, 60), (0, 25)),
    "shipping/model/carrier": ("modified", 2, (3, 20), (0, 8)),
    "shipping/infrastructure/sql": ("modified", 2, (5, 40), (0, 12)),
    "shipping/infrastructure/config": ("modified", 1, (2, 10), (0, 2)),
    "orders/application/query": ("modified", 1, (2, 15), (0, 6)),
    "documents/infrastructure/barcode": ("modified", 2, (4, 30), (2, 20)),
    "fleet/application/plan": ("modified", 1, (1, 8), (1, 8)),
    "app/infrastructure/config": ("modified", 1, (1, 4), (0, 1)),
}
entries, totals = [], {"lines-added": 0, "lines-removed": 0, "files": 0}
for nid, (status, nfiles, add_range, del_range) in changed.items():
    items = []
    for cls in (classes[nid] if status != "added" else [f"{x}CarrierAdapter" for x in ["Swift", "Polar", "Metro", "Cargo", "Atlas", "Nordic"]])[:nfiles]:
        a, d = rnd.randint(*add_range), rnd.randint(*del_range)
        st = "added" if status == "added" else "modified"
        items.append({"label": cls + ".java", "path": src_path(nid, cls), "status": st,
                      "values": {"lines-added": a, "lines-removed": 0 if st == "added" else d, "files": 1}})
    vals = {k: sum(i["values"][k] for i in items) for k in totals}
    entries.append({"id": nid, "status": status, "values": vals, "items": items})
un_items = [
    {"label": "build.gradle.kts", "path": "shipping/build.gradle.kts", "status": "modified", "values": {"lines-added": 3, "lines-removed": 0, "files": 1}},
    {"label": "0014-carrier-adapters.md", "path": "docs/adr/0014-carrier-adapters.md", "status": "added", "values": {"lines-added": 64, "lines-removed": 0, "files": 1}},
    {"label": "V31__carrier_settings.sql", "path": "persistence/src/main/resources/db/migration/V31__carrier_settings.sql", "status": "added",
     "values": {"lines-added": 12, "lines-removed": 0, "files": 1}},
]
overlay = {
    "$schema": "../../schema/overlay.schema.json",
    "format": "archmap-overlay/1",
    "id": "change",
    "kind": "change",
    "label": "Carrier adapters",
    "summary": "Changed files of the branch carrier-adapters against main",
    "provenance": {"revision": "7c41e2a", "branch": "carrier-adapters", "generator": "archmap sample generator"},
    "model": {"system": "harbor", "revision": "7c41e2a"},
    "base": {"revision": "e09b5d3", "label": "main"},
    "values": {"lines-added": {"label": "Lines added", "unit": "lines"},
               "lines-removed": {"label": "Lines removed", "unit": "lines"},
               "files": {"label": "Files changed"}},
    "nodes": entries,
    "unassigned": {"values": {k: sum(i["values"][k] for i in un_items) for k in totals}, "items": un_items},
}

os.makedirs(OUT, exist_ok=True)
for name, doc in [("model.json", model), ("change-overlay.json", overlay)]:
    with open(os.path.join(OUT, name), "w", encoding="utf-8") as fh:
        json.dump(doc, fh, indent=2, ensure_ascii=False)
        fh.write("\n")
print(f"{len(nodes)} nodes, {len(edges)} edges, {len(violations)} violations")
