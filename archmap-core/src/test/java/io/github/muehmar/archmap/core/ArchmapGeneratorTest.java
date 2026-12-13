package io.github.muehmar.archmap.core;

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
    List<Path> testClasses = paths("archmap.sample.testClasses");
    List<Path> sources = List.of(Path.of(System.getProperty("archmap.sample.sources")));
    List<Path> testSources = List.of(Path.of(System.getProperty("archmap.sample.testSources")));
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
              .classes("main", classes)
              .classes("test", testClasses)
              .sources("main", sources)
              .sources("test", testSources)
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
        .containsEntry("classes", 1)
        .containsEntry("tests", 1);
    assertThat(node("orders/application/place").metrics().get("loc").intValue()).isGreaterThan(15);
    assertThat(node("orders").metrics()).isEmpty();
  }

  @Test
  void nodesKnowTheirSources() {
    assertThat(node("orders/application/place").sources())
        .extracting(s -> s.path() + " " + s.scope())
        .containsExactly(
            "src/sample/java/sample/shop/orders/application/place/ null",
            "src/sampleTest/java/sample/shop/orders/application/place/ test");
  }

  @Test
  void observedDependenciesComeFromTheBytecode() {
    Edge e =
        edge("orders/application/place", "catalog/application/browse", Origin.OBSERVED, null)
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
  void dependenciesOnLibrariesAndInTestScope() {
    assertThat(edge("catalog/application/browse", "java-time", Origin.OBSERVED, null)).isPresent();
    assertThat(edge("orders/application/place", "kernel/model/money", Origin.OBSERVED, "test"))
        .isPresent();
    assertThat(model.edges())
        .noneMatch(e -> e.to().startsWith("java.") || e.from().equals(e.to()))
        .noneMatch(e -> e.from().equals("orders") && e.to().startsWith("orders/"));
  }

  @Test
  void declaredDependenciesComeFromTheCaller() {
    Edge e = edge("shipping", "catalog", Origin.DECLARED, null).orElseThrow();

    assertThat(e.kind()).isEqualTo("depends");
    assertThat(model.edges().stream().filter(x -> x.origin() == Origin.DECLARED)).hasSize(5);
  }

  @Test
  void theOutputIsTheSameEveryTime() {
    assertThat(io.github.muehmar.archmap.model.ArchmapJson.toJson(generator().build().generate()))
        .isEqualTo(io.github.muehmar.archmap.model.ArchmapJson.toJson(model));
  }

  @Test
  void thePageEmbedsTheModel() {
    String page = HtmlPage.render(model, List.of());

    assertThat(page)
        .doesNotContain("<!--ARCHMAP-DATA-->")
        .contains(
            "<script type=\"application/json\" id=\"archmap-model\">{\"format\":\"archmap-model/1\"");
    String data =
        page.substring(
            page.indexOf("id=\"archmap-model\">"),
            page.indexOf("</script>", page.indexOf("id=\"archmap-model\">")));
    assertThat(data).doesNotContain("</");
  }

  static Node node(String id) {
    return model.nodes().stream()
        .filter(n -> n.id().equals(id))
        .findFirst()
        .orElseThrow(() -> new AssertionError("no node " + id));
  }

  static Optional<Edge> edge(String from, String to, Origin origin, String scope) {
    return model.edges().stream()
        .filter(
            e ->
                e.from().equals(from)
                    && e.to().equals(to)
                    && e.origin() == origin
                    && java.util.Objects.equals(e.scope(), scope))
        .findFirst();
  }

  private static List<Path> paths(String property) {
    return Arrays.stream(System.getProperty(property).split(File.pathSeparator))
        .map(Path::of)
        .toList();
  }
}
