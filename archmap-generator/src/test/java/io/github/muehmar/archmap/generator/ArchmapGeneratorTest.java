package io.github.muehmar.archmap.generator;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.muehmar.archmap.model.ArchmapValidator;
import io.github.muehmar.archmap.model.Edge;
import io.github.muehmar.archmap.model.Group;
import io.github.muehmar.archmap.model.Model;
import io.github.muehmar.archmap.model.Node;
import io.github.muehmar.archmap.model.Origin;
import java.io.File;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Generates the model of the small system in {@code src/sample}. */
class ArchmapGeneratorTest {
  static final Path PROJECT =
      Path.of(System.getProperty("archmap.sample.sources")).getParent().getParent().getParent();
  static Model model;

  @BeforeAll
  static void generate() {
    model = generator().build().generate();
  }

  static ArchmapGenerator.ArchmapGeneratorBuilder generator() {
    List<Path> classes = paths("archmap.sample.classes");
    List<Path> sources = List.of(Path.of(System.getProperty("archmap.sample.sources")));
    var builder =
        ArchmapGenerator.builder()
            .systemId("shop")
            .systemName("Shop")
            .repository(PROJECT)
            .nodeKinds(NodeKinds.layered())
            .group(Group.builder().id("domain").label("Domain").tier(20).build())
            .group(Group.builder().id("foundation").label("Foundation").tier(10).build())
            .group(Group.builder().id("libraries").label("Libraries").tier(0).build())
            .librariesGroup("libraries")
            .library(Library.of("java-time", "java.time"))
            .declaredDependency(DeclaredDependency.of("catalog", "kernel"))
            .declaredDependency(DeclaredDependency.of("orders", "kernel"))
            .declaredDependency(DeclaredDependency.of("orders", "catalog"))
            .declaredDependency(DeclaredDependency.of("shipping", "orders"))
            .declaredDependency(DeclaredDependency.of("shipping", "catalog"));
    for (String m : List.of("kernel", "catalog", "orders", "shipping")) {
      builder.module(
          ModuleSpec.builder()
              .id(m)
              .group(m.equals("kernel") ? "foundation" : "domain")
              .rootPackage("sample.shop." + m)
              .classes(classes)
              .sources(sources)
              .build());
    }
    return builder;
  }

  @Test
  void theModelIsValid() {
    assertThat(new ArchmapValidator().validateModel(model)).isEmpty();
  }

  @Test
  void nodesFollowThePackages() {
    assertThat(node("orders").kind()).isEqualTo("module");
    assertThat(node("orders/application").kind()).isEqualTo("layer");
    assertThat(node("orders/application").parent()).isEqualTo("orders");
    assertThat(node("orders/application/place").kind()).isEqualTo("feature");
    assertThat(node("kernel/model/ids").parent()).isEqualTo("kernel/model");
    assertThat(node("java-time").external()).isTrue();
    assertThat(node("java-time").group()).isEqualTo("libraries");
    assertThat(model.kinds().nodes()).containsOnlyKeys("module", "layer", "feature", "library");
  }

  @Test
  void descriptionsComeFromPackageInfo() {
    Node catalog = node("catalog");

    assertThat(catalog.summary())
        .isEqualTo("The catalogue of the shop: the products and their prices.");
    assertThat(catalog.description())
        .isEqualTo(
            """
            The catalogue of the shop: the products and their prices. Everything else refers to it.

            ### Rules

            - Knows nothing of `orders`.""");
    assertThat(catalog.links())
        .anyMatch(l -> l.href().equals("src/sample/java/sample/shop/catalog/package-info.java"));
  }

  @Test
  void metricsCountTheOwnClassesAndLines() {
    assertThat(node("kernel/model/ids").metrics()).containsEntry("classes", 2);
    assertThat(node("orders/application/place").metrics())
        .containsOnlyKeys("classes", "loc")
        .containsEntry("classes", 1);
    assertThat(node("orders/application/place").metrics().get("loc").intValue()).isGreaterThan(15);
    assertThat(node("orders").metrics()).isEmpty();
  }

  @Test
  void nodesKnowTheirSources() {
    assertThat(node("orders/application/place").sources())
        .extracting(s -> s.path() + " " + s.scope())
        .containsExactly("src/sample/java/sample/shop/orders/application/place/ null");
  }

  @Test
  void observedDependenciesComeFromTheBytecode() {
    Edge e =
        edge("orders/application/place", "catalog/application/browse", Origin.OBSERVED)
            .orElseThrow();

    assertThat(e.weight()).isEqualTo(1);
    assertThat(e.evidence()).hasSize(1);
    var ev = e.evidence().get(0);
    assertThat(ev.from()).isEqualTo("sample.shop.orders.application.place.PlaceOrder");
    assertThat(ev.to()).isEqualTo("sample.shop.catalog.application.browse.Catalog");
    assertThat(ev.location().path())
        .isEqualTo("src/sample/java/sample/shop/orders/application/place/PlaceOrder.java");
    assertThat(ev.location().line()).isPositive();
  }

  @Test
  void dependenciesOnLibraries() {
    assertThat(edge("catalog/application/browse", "java-time", Origin.OBSERVED)).isPresent();
    assertThat(model.edges())
        .allMatch(e -> e.scope() == null)
        .noneMatch(e -> e.to().startsWith("java.") || e.from().equals(e.to()))
        .noneMatch(e -> e.from().equals("orders") && e.to().startsWith("orders/"));
  }

  @Test
  void declaredDependenciesComeFromTheCaller() {
    Edge e = edge("shipping", "catalog", Origin.DECLARED).orElseThrow();

    assertThat(e.kind()).isEqualTo("depends");
    assertThat(model.edges().stream().filter(x -> x.origin() == Origin.DECLARED)).hasSize(5);
  }

  @Test
  void theOutputIsTheSameEveryTime() {
    assertThat(io.github.muehmar.archmap.model.ArchmapJson.toJson(generator().build().generate()))
        .isEqualTo(io.github.muehmar.archmap.model.ArchmapJson.toJson(model));
  }

  @Test
  void theEvidenceIsLimited() {
    // PlaceOrder uses OrderId and ProductId: two class pairs
    String from = "orders/application/place";
    assertThat(edge(from, "kernel/model/ids", Origin.OBSERVED).orElseThrow().evidence()).hasSize(2);

    Model one = generator().evidenceLimit(1).build().generate();
    Edge limited = edge(one, from, "kernel/model/ids", Origin.OBSERVED).orElseThrow();
    assertThat(limited.weight()).isEqualTo(2);
    assertThat(limited.evidence()).hasSize(1);
    assertThat(limited.evidenceOmitted()).isEqualTo(1);

    Model all = generator().evidenceLimit(0).build().generate();
    Edge unlimited = edge(all, from, "kernel/model/ids", Origin.OBSERVED).orElseThrow();
    assertThat(unlimited.evidence()).hasSize(2);
    assertThat(unlimited.evidenceOmitted()).isNull();
  }

  @Test
  void excludedPackagesHaveNoNodesAndNoEdges() {
    Model filtered = generator().excludedPackage("..internal..").build().generate();

    assertThat(node(filtered, "orders/application/place")).isNotNull();
    assertThat(filtered.nodes()).noneMatch(n -> n.id().endsWith("/internal"));
    assertThat(filtered.edges())
        .noneMatch(e -> e.from().endsWith("/internal") || e.to().endsWith("/internal"));
    assertThat(new ArchmapValidator().validateModel(filtered)).isEmpty();
  }

  @Test
  void theDependenciesOfExcludedClassesCountForTheirModule() {
    // Pricing (orders/application/internal) uses Money; Packer (shipping) uses Pricing
    Model filtered = generator().excludedPackage("..internal..").build().generate();

    Edge fromExcluded =
        edge(filtered, "orders", "kernel/model/money", Origin.OBSERVED).orElseThrow();
    assertThat(fromExcluded.evidence())
        .extracting(e -> e.from() + " -> " + e.to())
        .containsExactly(
            "sample.shop.orders.application.internal.Pricing -> sample.shop.kernel.model.money.Money");
    assertThat(fromExcluded.evidence().get(0).location().path())
        .isEqualTo("src/sample/java/sample/shop/orders/application/internal/Pricing.java");
    assertThat(edge(filtered, "shipping/application/pack", "orders", Origin.OBSERVED)).isPresent();
  }

  @Test
  void onlyClassesInTheBasePackagesAreMapped() {
    Model filtered = generator().basePackage("sample.shop.kernel").build().generate();

    assertThat(node(filtered, "kernel/model/ids")).isNotNull();
    assertThat(filtered.nodes()).noneMatch(n -> n.id().startsWith("orders/"));
    // the classes outside the base package count only for their modules
    assertThat(filtered.edges())
        .filteredOn(e -> e.origin() == Origin.OBSERVED)
        .allMatch(e -> !e.from().contains("/"))
        .anyMatch(e -> e.from().equals("orders") && e.to().equals("kernel/model/money"));
  }

  @Test
  void filteredClassesDoNotWidenTheComputedRoot() {
    // no root package: the root is the common package of the classes left (no segment is 'store')
    Model filtered =
        ArchmapGenerator.builder()
            .systemId("shop")
            .repository(PROJECT)
            .basePackage("sample.shop.orders")
            .excludedPackage("sample.shop.orders.infrastructure")
            .module(
                ModuleSpec.builder()
                    .id("store")
                    .classes(paths("archmap.sample.classes"))
                    .sources(List.of(Path.of(System.getProperty("archmap.sample.sources"))))
                    .build())
            .build()
            .generate();

    assertThat(filtered.nodes())
        .extracting(Node::id)
        .containsExactly(
            "store",
            "store/application",
            "store/application/internal",
            "store/application/place",
            "store/model",
            "store/model/order");
  }

  @Test
  void aBadPackagePatternIsReported() {
    var generator = generator().excludedPackage("a...b").build();

    org.assertj.core.api.Assertions.assertThatThrownBy(generator::generate)
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("a...b");
  }

  static Node node(String id) {
    return node(model, id);
  }

  static Node node(Model model, String id) {
    return model.nodes().stream()
        .filter(n -> n.id().equals(id))
        .findFirst()
        .orElseThrow(() -> new AssertionError("no node " + id));
  }

  static Optional<Edge> edge(String from, String to, Origin origin) {
    return edge(model, from, to, origin);
  }

  static Optional<Edge> edge(Model model, String from, String to, Origin origin) {
    return model.edges().stream()
        .filter(e -> e.from().equals(from) && e.to().equals(to) && e.origin() == origin)
        .findFirst();
  }

  private static List<Path> paths(String property) {
    return Arrays.stream(System.getProperty(property).split(File.pathSeparator))
        .map(Path::of)
        .toList();
  }
}
