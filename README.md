# archmap

Interactive maps of the module structure of a system: modules, their components and
subcomponents, the dependencies between them on every level, descriptions, rules and their
violations, metrics, and overlays such as the changes of a diff.

Generators read a code base and write an intermediate format; a standalone HTML viewer shows it.
A different module scheme needs a different generator, not a different viewer.

## Viewer

`viewer/archmap.html` is the viewer: one HTML file without dependencies. Embedded data makes it a
standalone page that works offline and in an iframe of any documentation:

```bash
python3 tools/embed.py viewer/archmap.html examples/harbor/harbor.html examples/harbor/model.json examples/harbor/change-overlay.json
```

Without embedded data it loads them from URLs: `archmap.html?model=model.json&overlay=change.json`.

- Groups as bands, ordered by their tier; nodes placed by their dependencies.
- Click a node: what it depends on (blue) and what uses it (amber), the rest faded; `Transitive`
  follows the dependencies further. Click an edge: the class dependencies behind it.
- Expand a node (chevron, double-click or `e`) to see its components and the edges between the
  components of different modules.
- The details panel: description, metrics, dependencies, violations, links; declared but unused
  and used but undeclared dependencies.
- Overlays colour the nodes, e.g. by the lines changed in a diff.
- The URL keeps the selection and the expanded nodes, so a link shows the same view.

## Contents

- [`doc/format.md`](doc/format.md): the format and its semantics
- [`schema/`](schema/): JSON Schemas (draft 2020-12) of the model and the overlay, with their
  common definitions
- [`viewer/`](viewer/): the viewer
- [`examples/harbor/`](examples/harbor/): a made-up system, Harbor (a warehouse and fulfilment
  platform): its model, the changes of a branch, and the page with both
- [`tools/validate.py`](tools/validate.py): checks documents against the schemas and the semantic
  rules
- [`tools/embed.py`](tools/embed.py): embeds a model and overlays into the viewer
- [`tools/prototype/`](tools/prototype/): stand-ins until the Java generators exist: the generator
  of the Harbor example and a change overlay from `git diff`

```bash
python3 tools/validate.py schema examples/harbor/model.json examples/harbor/change-overlay.json
```

The Python tools are temporary; the Java library replaces them.

## Planned

- `archmap-model`: Java records of the format, JSON reading, writing and validation
- `archmap-core`: the generator pipeline (structure, dependencies with ArchUnit, classifier,
  enrichers, change overlay from git) and the HTML renderer
- `archmap-gradle-plugin`: declared dependencies from Gradle, tasks for model, HTML and diff
- viewer: comparing two models (structural diff)
