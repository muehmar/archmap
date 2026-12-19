# archmap

[![build](https://github.com/muehmar/archmap/actions/workflows/gradle.yml/badge.svg)](https://github.com/muehmar/archmap/actions/workflows/gradle.yml)

**Live demo:** [Harbor](https://muehmar.github.io/archmap/harbor.html), a made-up warehouse platform.

<a href="https://muehmar.github.io/archmap/harbor.html#node=orders">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="doc/images/harbor-dark.png">
    <img alt="The Harbor example in the viewer: the modules in groups, the module orders selected with what it depends on (blue) and what uses it (amber), and its details" src="doc/images/harbor-light.png">
  </picture>
</a>

Interactive maps of the module structure of a system: modules, their components and
subcomponents, the dependencies between them on every level, descriptions, metrics, and
overlays such as the changes of a diff.

Generators read a code base and write an intermediate format; a standalone HTML viewer shows it.
A different module scheme needs a different generator, not a different viewer.

## Viewer

`viewer/archmap.html` is the viewer: one HTML file without dependencies. Embedded data makes it a
standalone page that works offline and in an iframe of any documentation. From Java:
`HtmlPage.write(file, model, overlays)`; from the command line (archmap-html and its dependencies
on the class path):

```bash
java io.github.muehmar.archmap.html.HtmlPage page.html model.json change-overlay.json
```

The page of the Harbor example: `./gradlew :archmap-html:harborPage` (`build/site/harbor.html`).

Without embedded data it loads them from URLs: `archmap.html?model=model.json&overlay=change.json`.

- Groups as bands, ordered by their tier; nodes placed by their dependencies.
- Click a node: what it depends on (blue) and what uses it (amber), the rest faded; `Transitive`
  follows the dependencies further. Click an edge: the class dependencies behind it.
- Expand a node (chevron, double-click or `e`) to see its components and the edges between the
  components of different modules.
- The details panel: description, metrics, dependencies, links; declared but unused
  and used but undeclared dependencies.
- A dependency's panel groups its edges by the subcomponent they start in and lists the class
  pairs with their lines (the full names and path on hover, the path copied on click); `Wide`
  (key `w`) widens the panel to most of the page, with the kind of use as a column.
- Overlays colour the nodes, e.g. by the lines changed in a diff. For a change, `Impact` shows
  what it can affect: the nodes that depend on the changed ones, directly or in steps, computed
  on the finest level, so a module that uses only unchanged parts of a changed module stays out.
  A change of a module itself, e.g. its build file, affects the modules that declare it.
- The URL keeps the selection and the expanded nodes, so a link shows the same view.

## Gradle plugin

Applied to the root project of a multi-project build, it maps the Java projects: their packages,
their project dependencies (declared) and the dependencies of their classes (observed).

```groovy
plugins { id 'io.github.muehmar.archmap' version '0.1.0' }

archmap {
    system { name = 'Shop'; summary = 'A small shop' }   // id defaults to the root project's name
    nodeKinds = 'layered'                                 // or 'byDepth' (default)
    evidenceLimit = 50                                    // class pairs listed per dependency (0: all)
    groups {
        app        { label = 'Application'; tier = 30; modules 'web' }
        domain     { label = 'Domain';      tier = 20; modules 'orders', 'catalog' }
        foundation { label = 'Foundation';  tier = 10; modules 'kernel' }
    }
    modules {
        web    { status = 'legacy' }                      // active, legacy, deprecated, planned
        orders { tags 'db'; rootPackage = 'com.acme.orders' } // root defaults to the common package
    }
    exclude 'codegen', 'examples:*'                       // leave modules out; * for any characters
    basePackages 'com.acme'                               // map only classes below it (default: all)
    excludePackages '..generated..', 'com.acme.legacy'    // leave packages out, in all modules
    sourceSets = ['main']                                 // the production code (default)
    diff { base = 'main' }
}
```

Modules are named by their project path without the leading colon (`app:core`). Only the
production code is mapped: the source sets in `sourceSets`, by default `main`; tests are left out,
also from `archmapDiff`, and projects without such sources are no modules.
External libraries are not shown yet.

Every other project with the Java plugin is a module, with the classes of those source sets. Its nodes
start at its root package: the deepest package all its classes share, cut after a segment
that equals the module's name (`app:core` at `…core`), or `rootPackage` if given. The packages
below it become nodes, `depth` levels deep (default 2). `basePackages` and `excludePackages` take
ArchUnit package patterns; one without `..` means the package and all below it. Classes they
leave out get no nodes and do not count for the root package; their dependencies count for their
module, so a dependency used only by them is not shown as unused.

Requirements: Gradle 8.12 or newer, running on Java 21 or newer.

| Task | Output in `build/archmap/` |
|---|---|
| `archmapModel` | `model.json` |
| `archmapHtml` | `archmap.html`, the page to open |
| `archmapDiff` (`--base=main`) | `change-overlay.json` and `archmap-diff.html`: the changes of the working tree against the base |

## Java

Three libraries, Java 21, built with `./gradlew build`, published to Maven Central. Use what you
need: the generator without the page, or the page with a model from your own generator.

| Artifact | Contains | Depends on |
|---|---|---|
| `io.github.muehmar:archmap-model` | the format as Java records (`Model`, `Overlay`, …), JSON (`ArchmapJson`, Jackson 3), validation against the schemas and the semantics of the format (`ArchmapValidator`) | Jackson, json-schema-validator |
| `io.github.muehmar:archmap-html` | `HtmlPage`: embeds a model and overlays into the viewer, whichever generator made them | `archmap-model` |
| `io.github.muehmar:archmap-generator` | `ArchmapGenerator`: the model from the classes and sources of modules; `GitChangeOverlay`: a `git diff` mapped to the nodes | `archmap-model`, ArchUnit |

`ArchmapGenerator` takes the modules of a system (`ModuleSpec`: the class and source directories
of the production code, root package), optionally filtered by `basePackages` and `excludedPackages`, and derives the nodes from the packages below the root (their kinds from
`NodeKinds`, e.g. `layered()`), the observed dependencies from the bytecode with ArchUnit (with
evidence: class, kind of use, file and line), descriptions from `package-info.java` and metrics
from the sources. Declared dependencies, groups and libraries are configuration.

```java
Model model = ArchmapGenerator.builder()
    .systemId("shop").systemName("Shop")
    .repository(root)
    .nodeKinds(NodeKinds.layered())
    .module(ModuleSpec.builder().id("orders").group("domain").rootPackage("com.example.orders")
        .classDirectory(root.resolve("orders/build/classes/java/main"))
        .sourceDirectory(root.resolve("orders/src/main/java"))
        .build())
    .declaredDependency(DeclaredDependency.of("orders", "catalog"))
    .build()
    .generate();
HtmlPage.write(root.resolve("build/archmap.html"), model,
    List.of(GitChangeOverlay.between(root, model, "main", null, 20)));
```

## Contents

- [`doc/format.md`](doc/format.md): the format and its semantics
- [`schema/`](schema/): JSON Schemas (draft 2020-12) of the model and the overlay, with their
  common definitions; `archmap-model` carries a copy
- [`viewer/`](viewer/): the viewer; `archmap-html` carries a copy
- [`archmap-model/`](archmap-model/), [`archmap-html/`](archmap-html/),
  [`archmap-generator/`](archmap-generator/): the Java libraries; the tests of the generator
  generate the model of a small system in `archmap-generator/src/sample`
- [`archmap-gradle-plugin/`](archmap-gradle-plugin/): the Gradle plugin; its tests run it on a
  small build with Gradle TestKit
- [`examples/harbor/`](examples/harbor/): a made-up system, Harbor (a warehouse and fulfilment
  platform): its model and the changes of a branch; the page is on the website
- [`site/`](site/): the index of the website; GitHub Actions deploys it to GitHub Pages with the
  page of the Harbor example
- [`tools/`](tools/): Python stand-ins from before the Java libraries: the validator, the
  generator of the Harbor example and a change overlay from `git diff`

## Releasing

```bash
./gradlew release                      # version, tag v{version}, next snapshot; pushes main and the tag
git checkout v0.1.0
./gradlew publishToMavenCentral        # archmap-model, archmap-html, archmap-generator
./gradlew publishPlugins               # the Gradle plugin, once the libraries are on Maven Central
git checkout main
```

Needs `mavenCentralUsername`, `mavenCentralPassword`, the `signing.*` properties and
`gradle.publish.key`/`gradle.publish.secret` in `~/.gradle/gradle.properties`.

## Planned

- viewer: comparing two models (structural diff)
