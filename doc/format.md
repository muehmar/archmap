# The archmap format

archmap describes the structure of a system so that it can be viewed independently of how the
structure was found. Generators write it, the viewer reads it; the viewer knows nothing of
Gradle, Java or any module scheme.

There are two documents:

- **model** (`archmap-model/1`, [schema](../schema/model.schema.json)): the structure of one
  revision: nodes, edges, rules, violations, metrics.
- **overlay** (`archmap-overlay/1`, [schema](../schema/overlay.schema.json)): annotations on the
  nodes and edges of a model: the changes of a diff, coverage, churn, ….

The viewer shows a model, optionally a second model of a base revision (structural diff), and any
number of overlays.

The schemas check the form; the rules below that they cannot express are checked by the
validators of the libraries.

## Ids

A node id is unique in its model. The viewer treats it as opaque, but generators build it as a
path of segments (`orders/infrastructure/sql`): the parent's id, `/`, the node's own segment.
This keeps ids stable between revisions, which the structural diff relies on, and lets rules
select nodes by globs.

## Nodes and kinds

The tree comes from `parent` alone; nodes without parent are top-level. A parent must exist,
and there are no cycles. Any depth is allowed.

Every `kind` of a node must be defined in `kinds.nodes`, every kind of an edge in `kinds.edges`.
The generator defines the kinds (e.g. `module`, `layer`, `feature`, `table`, `library`); the
viewer has none built in and takes their labels from the model.

`status` and `external` are hints for presentation: legacy nodes may be drawn faded, planned ones
dashed, external ones hidden by default.

## Groups and order

`groups` names groups of sibling nodes, e.g. `domain` or `foundation`; a node joins one by
`group`. The viewer draws the members of a group together and the groups as bands, the group of
the highest `tier` on top; equal tiers keep the order of the list. Siblings without a group go
into a band of their own below the groups.

Among siblings without groups, `tier` does the same per node: a higher tier is drawn higher. With
neither, the viewer places the nodes by the edges between them, a node above the ones it depends
on (members of a cycle side by side); documented edges and other scopes than `main` do not count.

Within a band, `order` places the nodes from left to right; without it the viewer puts a node
right of the ones it depends on, then sorts by name.

## Edges

An edge is a directed relation from one node to another, on any level, but not between a node
and one of its ancestors. Its key is (`from`, `to`, `kind`, `origin`, `scope`); no two edges of a
model have the same key. A missing `scope` means `main`.

**Derived edges.** Generators write each relation on the finest level they know it; the viewer
derives the rest. An edge from `a` to `b` stands for an edge between every ancestor-or-self of `a`
and every ancestor-or-self of `b` below their lowest common ancestor; the weights add up. So when
`orders/infrastructure/sql` depends on `catalog/infrastructure/sql`, `orders` depends on
`catalog`, and the edge is internal to neither.

**Origins.**

- `declared`: the build declares it; for the code it means *allowed*. Usually between modules.
- `observed`: found in the code (bytecode, imports, SQL).
- `documented`: written down by hand, for what no generator can see (e.g. a foreign key with
  `ON DELETE CASCADE` deleting rows of another module's table).

Comparing declared with observed, per edge kind; kinds without any declared edge are not
compared. A declared edge is *unused* if no observed edge of its kind and scope lies below its two
ends. An observed edge is *undeclared* if its source lies below a node with declared edges, its
target does not lie below that same node, and no declared edge of its kind from that node to an
ancestor-or-self of the target covers its scope (`main` covers every scope, any other scope only
itself).

**Evidence** lists what causes an edge (e.g. class uses class, with the source location); a
generator may cut it off and give the number left out in `evidenceOmitted`.

## Metrics and values

Metrics (in the model) and values (in an overlay) are numbers defined once, with label, unit and
`aggregate`. A node's value counts the node itself only, without its descendants (e.g. the classes
directly in its package); the viewer computes totals with `aggregate`: `sum` (default), `max`,
`min` or `none`.

## Sources

`sources` maps files and classes to nodes, e.g. the files of a diff or the classes of a coverage
report. A `path` ending in `/` is a directory and covers everything below it, otherwise one file;
a `package` covers its subpackages. The most specific match wins: the longest path, the longest
package. Paths are relative to the repository root, with `/`.

## Rules and violations

A rule selects edges: `from` and `to` select their end nodes, `edgeKinds`, `origins` and `scopes`
restrict the edges, `relation` restricts them to edges whose ends have the same (or a different)
nearest ancestor-or-self of a kind; a missing condition matches everything.

A selector matches a node if all its given properties match (AND), and within a property any entry
(OR). In `ids` globs, `*` matches one segment and `**` any number of segments, none included, so
`*/model/**` matches `orders/model` and `orders/model/x`.

A `deny` rule (default) forbids the edges it matches, unless an `allow` rule matches them as well.

The generator evaluates the rules and lists the violations; the viewer only shows them. Each
violation names its rule and an existing edge (by `edgeRef`); `status` tells whether it is
`new`, `known` (documented, to be fixed) or `accepted` (an intended exception).

## Overlays

An overlay has a `kind`: what it shows. The viewer may offer a special presentation for kinds it
knows and shows any other kind by its values. Each entry annotates a node (by id) or edges (by
`edgeRef`) with a `status`, values, a note and items (e.g. the files behind it); what maps to no
node goes to `unassigned`.

An overlay belongs to a model (`model`): its node ids are those of that model, except entries with
status `removed`, which may name nodes that exist only in the base model.

### Kind `change`

The changes between `base` and the model's revision. Conventions:

- values `lines-added`, `lines-removed`, `files`;
- the status of a node entry is `modified`, or `added`/`removed` if the node exists in only one
  of the models;
- items are the changed files with their own status (`renamed` with `previousPath`).

The architectural side of a change (nodes and edges added or removed, new violations, changed
metrics) is not in the overlay: the viewer compares the two models, nodes by id and edges by key.

## Versions

The `format` names the format and its major version. Within a major version the format only
grows: new optional properties, new enum values. A producer validates against the schema of the
version it writes; the viewer ignores properties it does not know.

## Open points

- Presets of views (a named selection of nodes, collapsed levels, overlays) in the model, or in a
  separate view document.
- Renamed or moved nodes: their id changes, so the structural diff sees one removed and one added
  node; a `previousIds` on nodes could connect them.
- Layout and styles: deliberately not in the model; possibly a separate view document.
