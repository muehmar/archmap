package io.github.muehmar.archmap.generator;

import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import io.github.muehmar.archmap.model.Edge;
import io.github.muehmar.archmap.model.Evidence;
import io.github.muehmar.archmap.model.Group;
import io.github.muehmar.archmap.model.Kind;
import io.github.muehmar.archmap.model.Kinds;
import io.github.muehmar.archmap.model.Link;
import io.github.muehmar.archmap.model.Location;
import io.github.muehmar.archmap.model.Model;
import io.github.muehmar.archmap.model.Node;
import io.github.muehmar.archmap.model.Origin;
import io.github.muehmar.archmap.model.Provenance;
import io.github.muehmar.archmap.model.Source;
import io.github.muehmar.archmap.model.SystemInfo;
import io.github.muehmar.archmap.model.ValueDefinition;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import lombok.Builder;
import lombok.Singular;

/**
 * Generates the model of a system from its modules: nodes from the packages, observed dependencies
 * from the bytecode, descriptions from {@code package-info.java}, metrics from the sources.
 *
 * <pre>{@code
 * Model model = ArchmapGenerator.builder()
 *     .systemId("shop").systemName("Shop")
 *     .repository(root)
 *     .nodeKinds(NodeKinds.layered())
 *     .module(ModuleSpec.builder().id("orders").rootPackage("com.example.orders")
 *         .classes("main", List.of(ordersClasses)).sources("main", List.of(ordersSources)).build())
 *     .build()
 *     .generate();
 * }</pre>
 */
@Builder(toBuilder = true)
public final class ArchmapGenerator {
  public static final String MODULE = "module";
  public static final String LIBRARY = "library";
  public static final String DEPENDS = "depends";

  private static final Pattern DESCRIPTION = Pattern.compile("^\\S+ <.*?> (.+?) <");

  private final String systemId;
  private final String systemName;
  private final String summary;
  private final String description;

  /** The root the paths in the model are relative to. */
  private final Path repository;

  private final Provenance provenance;
  @Singular private final List<Link> links;
  @Singular private final List<ModuleSpec> modules;
  @Singular private final List<Group> groups;
  @Singular private final List<Library> libraries;

  /** The group of the library nodes; may be null. */
  private final String librariesGroup;

  @Singular private final List<DeclaredDependency> declaredDependencies;

  /** Nodes no generator step finds, e.g. tables; their kinds go into {@code extraNodeKinds}. */
  @Singular private final List<Node> extraNodes;

  @Singular private final List<Edge> extraEdges;
  @Singular private final Map<String, Kind> extraNodeKinds;
  @Singular private final Map<String, Kind> extraEdgeKinds;

  @Builder.Default private final NodeKinds nodeKinds = NodeKinds.byDepth();

  /** How many package levels below a module's root become nodes. */
  @Builder.Default private final int depth = 2;

  /** How many causes an edge lists at most. */
  @Builder.Default private final int evidenceLimit = 5;

  public Model generate() {
    return new Run().model();
  }

  /** The state of one generation. */
  private final class Run {
    private final Map<String, Node> nodes = new LinkedHashMap<>();
    private final Map<String, String> moduleRoot = new HashMap<>();
    private final Map<String, Owner> owners = new HashMap<>();
    private final Map<String, Path> sourceFiles = new HashMap<>();
    private final Set<String> usedLibraries = new LinkedHashSet<>();

    Model model() {
      JavaClasses classes = importClasses();
      assignOwners(classes);
      for (ModuleSpec m : modules) {
        addModule(m);
      }
      List<Edge> edges = new ArrayList<>(declaredEdges());
      edges.addAll(observedEdges(classes));
      addLibraries();
      extraNodes.forEach(n -> nodes.put(n.id(), n));
      edges.addAll(extraEdges);
      return Model.builder()
          .schema(null)
          .system(
              SystemInfo.builder()
                  .id(systemId)
                  .name(systemName == null ? systemId : systemName)
                  .summary(summary)
                  .description(description)
                  .provenance(provenance)
                  .links(links)
                  .build())
          .kinds(kinds(edges))
          .metrics(metricDefinitions())
          .groups(groups)
          .nodes(List.copyOf(nodes.values()))
          .edges(edges)
          .build();
    }

    // ------------------------------------------------------------------------- classes, owners

    private JavaClasses importClasses() {
      List<Path> dirs =
          modules.stream()
              .flatMap(m -> m.classes().values().stream())
              .flatMap(List::stream)
              .filter(Files::exists)
              .distinct()
              .toList();
      return new ClassFileImporter().importPaths(dirs);
    }

    /** Which module and scope each imported class belongs to. */
    private void assignOwners(JavaClasses classes) {
      for (JavaClass c : classes) {
        Optional<Path> file = classFile(c);
        if (file.isEmpty()) {
          continue;
        }
        Owner best = null;
        for (ModuleSpec m : modules) {
          if (m.rootPackage() != null && !inPackage(c.getPackageName(), m.rootPackage())) {
            continue;
          }
          for (var scope : m.classes().entrySet()) {
            if (scope.getValue().stream()
                .noneMatch(d -> file.get().startsWith(d.toAbsolutePath()))) {
              continue;
            }
            int specificity = m.rootPackage() == null ? -1 : m.rootPackage().length();
            if (best == null || specificity > best.specificity()) {
              best = new Owner(m, scope.getKey(), specificity);
            }
          }
        }
        if (best != null) {
          owners.put(c.getName(), best);
        }
      }
      for (ModuleSpec m : modules) {
        moduleRoot.put(m.id(), m.rootPackage() != null ? m.rootPackage() : commonPackage(m));
      }
      for (JavaClass c : classes) {
        if (owners.containsKey(c.getName())) {
          sourceFile(c);
        }
      }
    }

    private List<String[]> packagesOf(ModuleSpec m, String scope) {
      return owners.entrySet().stream()
          .filter(e -> e.getValue().module() == m)
          .filter(e -> scope == null || e.getValue().scope().equals(scope))
          .map(e -> packageOf(e.getKey()).split("\\."))
          .toList();
    }

    private String commonPackage(ModuleSpec m) {
      // the main classes decide; test code (e.g. fixtures in other packages) only without them
      List<String[]> packages = packagesOf(m, "main");
      if (packages.isEmpty()) {
        packages = packagesOf(m, null);
      }
      if (packages.isEmpty()) {
        return "";
      }
      int n = 0;
      outer:
      for (; n < packages.get(0).length; n++) {
        for (String[] p : packages) {
          if (p.length <= n || !p[n].equals(packages.get(0)[n])) {
            break outer;
          }
        }
      }
      String[] common = java.util.Arrays.copyOf(packages.get(0), n);
      // a module with classes in one subpackage only would get that subpackage as root; if the
      // module's name is a segment of the common package, the root ends there
      String name = m.id().substring(m.id().lastIndexOf(':') + 1).replaceAll("[^A-Za-z0-9]", "");
      for (int i = common.length - 1; i >= 0; i--) {
        if (common[i].equalsIgnoreCase(name)) {
          return String.join(".", java.util.Arrays.copyOf(common, i + 1));
        }
      }
      return String.join(".", common);
    }

    // ---------------------------------------------------------------------------------- nodes

    private void addModule(ModuleSpec m) {
      String root = moduleRoot.get(m.id());
      String doc = packageDoc(m, root);
      Node.NodeBuilder module =
          Node.builder()
              .id(m.id())
              .kind(MODULE)
              .name(m.name())
              .group(m.group())
              .status(m.status())
              .order(m.order())
              .tags(m.tags())
              .description(m.description() != null ? m.description() : doc)
              .summary(
                  m.summary() != null
                      ? m.summary()
                      : doc != null ? Javadocs.firstSentence(doc) : null)
              .attributes(m.attributes());
      List<Source> sources = new ArrayList<>();
      if (m.directory() != null) {
        sources.add(Source.path(relative(m.directory()) + "/"));
      } else {
        sources.addAll(packageSources(m, root));
      }
      module.sources(sources);
      List<Link> moduleLinks = new ArrayList<>();
      packageInfo(m, root)
          .ifPresent(p -> moduleLinks.add(new Link("package-info", relative(p), "doc")));
      moduleLinks.addAll(m.links());
      module.links(moduleLinks);
      module.metrics(metrics(m, root, true));
      nodes.put(m.id(), module.build());

      // the packages below the root, as deep as configured
      Set<String> packages = new java.util.TreeSet<>();
      owners.forEach(
          (cls, owner) -> {
            if (owner.module() == m) {
              String rel = relativePackage(packageOf(cls), root);
              String[] segs = rel.isEmpty() ? new String[0] : rel.split("\\.");
              for (int d = 1; d <= Math.min(depth, segs.length); d++) {
                packages.add(String.join(".", java.util.Arrays.copyOf(segs, d)));
              }
            }
          });
      for (String rel : packages) {
        String[] segs = rel.split("\\.");
        String id = m.id() + "/" + String.join("/", segs);
        String parent = segs.length == 1 ? m.id() : id.substring(0, id.lastIndexOf('/'));
        String pkg = root.isEmpty() ? rel : root + "." + rel;
        String pkgDoc = packageDoc(m, pkg);
        nodes.put(
            id,
            Node.builder()
                .id(id)
                .parent(parent)
                .kind(nodeKinds.kind(segs.length, segs[segs.length - 1]))
                .name(segs[segs.length - 1])
                .summary(pkgDoc != null ? Javadocs.firstSentence(pkgDoc) : null)
                .description(pkgDoc)
                .sources(packageSources(m, pkg))
                .metrics(metrics(m, pkg, segs.length < depth))
                .build());
      }
    }

    /** The node of a class of the system: the deepest package node holding it. */
    private String nodeOf(String className) {
      Owner owner = owners.get(className);
      if (owner == null) {
        return null;
      }
      ModuleSpec m = owner.module();
      String rel = relativePackage(packageOf(className), moduleRoot.get(m.id()));
      if (rel.isEmpty()) {
        return m.id();
      }
      String[] segs = rel.split("\\.");
      return m.id()
          + "/"
          + String.join("/", java.util.Arrays.copyOf(segs, Math.min(depth, segs.length)));
    }

    private List<Source> packageSources(ModuleSpec m, String pkg) {
      List<Source> out = new ArrayList<>();
      m.sources()
          .forEach(
              (scope, dirs) -> {
                for (Path dir : dirs) {
                  Path p = dir.resolve(pkg.replace('.', '/'));
                  if (Files.isDirectory(p)) {
                    out.add(Source.path(relative(p) + "/", scope));
                  }
                }
              });
      return out;
    }

    private Optional<Path> packageInfo(ModuleSpec m, String pkg) {
      return m.sources("main").stream()
          .map(d -> d.resolve(pkg.replace('.', '/')).resolve("package-info.java"))
          .filter(Files::isRegularFile)
          .findFirst();
    }

    private String packageDoc(ModuleSpec m, String pkg) {
      return packageInfo(m, pkg).map(p -> Javadocs.markdown(read(p))).orElse(null);
    }

    /**
     * The node's own metrics: the classes of its package and, for the deepest level, of the
     * packages below it, which have no nodes of their own.
     */
    private Map<String, Number> metrics(ModuleSpec m, String pkg, boolean ownPackageOnly) {
      int classes = 0;
      int tests = 0;
      long lines = 0;
      Set<Path> counted = new LinkedHashSet<>();
      for (var e : owners.entrySet()) {
        Owner owner = e.getValue();
        String cls = e.getKey();
        if (owner.module() != m || cls.contains("$")) {
          continue;
        }
        String p = packageOf(cls);
        if (!(ownPackageOnly ? p.equals(pkg) : inPackage(p, pkg))) {
          continue;
        }
        if (owner.scope().equals("main")) {
          classes++;
          Path file = sourceFiles.get(cls);
          if (file != null && counted.add(file)) {
            lines += lines(file);
          }
        } else if (owner.scope().equals("test")) {
          tests++;
        }
      }
      Map<String, Number> out = new LinkedHashMap<>();
      if (classes > 0) {
        out.put("classes", classes);
      }
      if (lines > 0) {
        out.put("loc", lines);
      }
      if (tests > 0) {
        out.put("tests", tests);
      }
      return out;
    }

    private void addLibraries() {
      Set<String> wanted = new LinkedHashSet<>(usedLibraries);
      declaredDependencies.stream()
          .map(DeclaredDependency::to)
          .filter(id -> !nodes.containsKey(id))
          .forEach(wanted::add);
      Map<String, Library> byId = new HashMap<>();
      libraries.forEach(l -> byId.put(l.id(), l));
      for (String id : wanted) {
        Library l = byId.get(id);
        nodes.put(
            id,
            Node.builder()
                .id(id)
                .kind(LIBRARY)
                .name(l != null ? l.name() : id)
                .summary(l != null ? l.summary() : null)
                .external(true)
                .group(librariesGroup)
                .build());
      }
    }

    // ---------------------------------------------------------------------------------- edges

    private List<Edge> declaredEdges() {
      return declaredDependencies.stream()
          .map(
              d ->
                  Edge.builder()
                      .from(d.from())
                      .to(d.to())
                      .kind(DEPENDS)
                      .origin(Origin.DECLARED)
                      .scope("main".equals(d.scope()) ? null : d.scope())
                      .attributes(d.attributes())
                      .build())
          .toList();
    }

    private List<Edge> observedEdges(JavaClasses classes) {
      Map<List<String>, Observed> found = new TreeMap<>(Comparator.comparing(Object::toString));
      List<JavaClass> sorted =
          classes.stream()
              .filter(c -> owners.containsKey(c.getName()))
              .sorted(Comparator.comparing(JavaClass::getName))
              .toList();
      for (JavaClass c : sorted) {
        String from = nodeOf(c.getName());
        String scope = owners.get(c.getName()).scope();
        List<Dependency> deps =
            c.getDirectDependenciesFromSelf().stream()
                .sorted(Comparator.comparing(Dependency::getDescription))
                .toList();
        for (Dependency d : deps) {
          JavaClass target = d.getTargetClass();
          if (target.isArray()) {
            target = target.getBaseComponentType();
          }
          if (target.isPrimitive()) {
            continue;
          }
          String targetName = topLevel(target.getName());
          String to = nodeOf(target.getName());
          if (to == null) {
            to = library(target.getName());
            if (to == null) {
              continue;
            }
            usedLibraries.add(to);
          }
          if (from.equals(to) || isAncestor(from, to) || isAncestor(to, from)) {
            continue;
          }
          Observed o = found.computeIfAbsent(List.of(from, to, scope), k -> new Observed());
          String origin = topLevel(c.getName());
          Evidence candidate = new Evidence(origin, targetName, detail(d), location(c, d));
          // per class pair the first cause that has a line, else the first cause
          o.pairs.merge(
              origin + " " + targetName,
              candidate,
              (old, neu) -> hasLine(old) || !hasLine(neu) ? old : neu);
        }
      }
      List<Edge> edges = new ArrayList<>();
      found.forEach(
          (key, o) ->
              edges.add(
                  Edge.builder()
                      .from(key.get(0))
                      .to(key.get(1))
                      .kind(DEPENDS)
                      .origin(Origin.OBSERVED)
                      .scope("main".equals(key.get(2)) ? null : key.get(2))
                      .weight(o.pairs.size())
                      .evidence(o.pairs.values().stream().limit(evidenceLimit).toList())
                      .evidenceOmitted(
                          o.pairs.size() > evidenceLimit ? o.pairs.size() - evidenceLimit : null)
                      .build()));
      return edges;
    }

    private String library(String className) {
      String best = null;
      int length = -1;
      for (Library l : libraries) {
        for (String p : l.packages()) {
          if (inPackage(className, p) && p.length() > length) {
            best = l.id();
            length = p.length();
          }
        }
      }
      return best;
    }

    private boolean isAncestor(String ancestor, String id) {
      for (String x = nodes.containsKey(id) ? nodes.get(id).parent() : null;
          x != null;
          x = nodes.get(x).parent()) {
        if (x.equals(ancestor)) {
          return true;
        }
      }
      return false;
    }

    /** E.g. {@code calls method}, from ArchUnit's description of the dependency. */
    private static String detail(Dependency d) {
      Matcher m = DESCRIPTION.matcher(d.getDescription());
      return m.find() ? m.group(1) : "uses";
    }

    private Location location(JavaClass c, Dependency d) {
      Path file = sourceFile(c);
      if (file == null) {
        return null;
      }
      int line = d.getSourceCodeLocation().getLineNumber();
      return new Location(relative(file), line > 0 ? line : null);
    }

    /** The source file of a class, found in the source directories of its scope. */
    private Path sourceFile(JavaClass c) {
      String top = topLevel(c.getName());
      return sourceFiles.computeIfAbsent(
          top,
          k -> {
            Owner owner = owners.get(c.getName());
            String fileName = c.getSourceCodeLocation().getSourceFileName();
            if (owner == null || fileName == null) {
              return null;
            }
            String dir = packageOf(top).replace('.', '/');
            return owner.module().sources(owner.scope()).stream()
                .map(s -> s.resolve(dir).resolve(fileName))
                .filter(Files::isRegularFile)
                .findFirst()
                .orElse(null);
          });
    }

    // ---------------------------------------------------------------------------------- kinds

    private Kinds kinds(List<Edge> edges) {
      Map<String, Kind> nodeKindDefs = new LinkedHashMap<>();
      nodeKindDefs.put(MODULE, Kind.of("Module"));
      nodeKindDefs.putAll(nodeKinds.definitions());
      nodeKindDefs.putAll(extraNodeKinds);
      if (nodes.values().stream().anyMatch(n -> LIBRARY.equals(n.kind()))) {
        nodeKindDefs.put(LIBRARY, Kind.of("Library"));
      }
      Set<String> used = new java.util.HashSet<>();
      nodes.values().forEach(n -> used.add(n.kind()));
      nodeKindDefs.keySet().retainAll(used);
      Map<String, Kind> edgeKindDefs = new LinkedHashMap<>();
      edgeKindDefs.put(DEPENDS, new Kind("depends on", "Code dependency."));
      edgeKindDefs.putAll(extraEdgeKinds);
      edges.forEach(e -> edgeKindDefs.putIfAbsent(e.kind(), Kind.of(e.kind())));
      return new Kinds(nodeKindDefs, edgeKindDefs);
    }

    private Map<String, ValueDefinition> metricDefinitions() {
      Map<String, ValueDefinition> defs = new LinkedHashMap<>();
      defs.put(
          "classes",
          ValueDefinition.builder()
              .label("Classes")
              .description("Top-level classes of the main code.")
              .build());
      defs.put(
          "loc",
          ValueDefinition.builder()
              .label("Lines")
              .unit("lines")
              .description("Lines of the main code.")
              .build());
      defs.put(
          "tests",
          ValueDefinition.builder()
              .label("Test classes")
              .description("Top-level classes of the tests.")
              .build());
      return defs;
    }

    // -------------------------------------------------------------------------------- helpers

    private String relative(Path p) {
      Path base = repository == null ? Path.of("").toAbsolutePath() : repository.toAbsolutePath();
      return base.normalize()
          .relativize(p.toAbsolutePath().normalize())
          .toString()
          .replace('\\', '/');
    }
  }

  private record Owner(ModuleSpec module, String scope, int specificity) {}

  /** The class pairs behind an edge, each with one cause. */
  private static final class Observed {
    final Map<String, Evidence> pairs = new LinkedHashMap<>();
  }

  private static boolean hasLine(Evidence e) {
    return e.location() != null && e.location().line() != null;
  }

  private static Optional<Path> classFile(JavaClass c) {
    return c.getSource()
        .map(s -> s.getUri())
        .filter(u -> "file".equals(u.getScheme()))
        .map(URI::getPath)
        .map(Path::of);
  }

  static boolean inPackage(String name, String pkg) {
    return pkg.isEmpty() || name.equals(pkg) || name.startsWith(pkg + ".");
  }

  static String packageOf(String className) {
    int i = className.lastIndexOf('.');
    return i < 0 ? "" : className.substring(0, i);
  }

  static String topLevel(String className) {
    int i = className.indexOf('$');
    return i < 0 ? className : className.substring(0, i);
  }

  private static String relativePackage(String pkg, String root) {
    if (root.isEmpty()) {
      return pkg;
    }
    return pkg.equals(root)
        ? ""
        : pkg.startsWith(root + ".") ? pkg.substring(root.length() + 1) : "";
  }

  private static String read(Path p) {
    try {
      return Files.readString(p, StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  private static long lines(Path p) {
    try (Stream<String> s = Files.lines(p, StandardCharsets.UTF_8)) {
      return s.count();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
