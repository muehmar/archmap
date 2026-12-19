package io.github.muehmar.archmap.gradle;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.muehmar.archmap.model.ArchmapJson;
import io.github.muehmar.archmap.model.ArchmapValidator;
import io.github.muehmar.archmap.model.Edge;
import io.github.muehmar.archmap.model.Model;
import io.github.muehmar.archmap.model.Node;
import io.github.muehmar.archmap.model.NodeStatus;
import io.github.muehmar.archmap.model.Origin;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.gradle.testkit.runner.BuildResult;
import org.gradle.testkit.runner.GradleRunner;
import org.gradle.testkit.runner.TaskOutcome;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Runs the plugin on a small multi-project build with Gradle TestKit. */
class ArchmapPluginTest {
  @TempDir Path build;

  @BeforeEach
  void writeBuild() throws Exception {
    write(
        "settings.gradle",
        """
        rootProject.name = 'shop'
        include 'kernel', 'orders', 'app:web', 'tool'
        """);
    write(
        "build.gradle",
        """
        plugins { id 'io.github.muehmar.archmap' }

        archmap {
            system { name = 'Shop'; summary = 'A small shop' }
            nodeKinds = 'layered'
            groups {
                app        { label = 'Application'; tier = 30; modules 'app:web' }
                domain     { label = 'Domain'; tier = 20; modules 'orders' }
                foundation { label = 'Foundation'; tier = 10; modules 'kernel' }
            }
            modules {
                'app:web' { status = 'legacy' }
                orders { tags 'db' }
            }
            exclude 'tool'
            diff { base = 'HEAD' }
        }
        """);
    for (String p : List.of("kernel", "orders", "app/web", "tool")) {
      write(p + "/build.gradle", "plugins { id 'java-library' }\n");
    }
    write(
        "orders/build.gradle",
        """
        plugins { id 'java-library' }
        dependencies { api project(':kernel') }
        """);
    write(
        "app/web/build.gradle",
        """
        plugins { id 'java' }
        dependencies {
            implementation project(':orders')
            implementation project(':kernel')
            testImplementation project(':tool')
        }
        """);
    write(
        "kernel/src/main/java/shop/kernel/model/Money.java",
        "package shop.kernel.model;\npublic record Money(long cents) {}\n");
    write(
        "orders/src/main/java/shop/orders/package-info.java",
        "/** Orders of the shop. They use the kernel. */\npackage shop.orders;\n");
    write(
        "orders/src/main/java/shop/orders/model/Order.java",
        "package shop.orders.model;\nimport shop.kernel.model.Money;\npublic record Order(Money total) {}\n");
    write(
        "app/web/src/main/java/shop/web/application/Checkout.java",
        "package shop.web.application;\nimport shop.orders.model.Order;\npublic class Checkout { Order order; }\n");
    write("tool/src/main/java/shop/tool/Tool.java", "package shop.tool;\npublic class Tool {}\n");
  }

  @Test
  void generatesTheModel() throws Exception {
    BuildResult result = run("archmapModel", "--configuration-cache");

    assertThat(result.task(":archmapModel").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
    Model model = ArchmapJson.readModel(build.resolve("build/archmap/model.json"));
    assertThat(new ArchmapValidator().validateModel(model)).isEmpty();
    assertThat(model.system().id()).isEqualTo("shop");
    assertThat(model.system().name()).isEqualTo("Shop");
    assertThat(model.groups())
        .extracting(g -> g.id() + " " + g.label() + " " + g.tier())
        .containsExactly("app Application 30", "domain Domain 20", "foundation Foundation 10");

    assertThat(node(model, "app:web").status()).isEqualTo(NodeStatus.LEGACY);
    assertThat(node(model, "app:web").group()).isEqualTo("app");
    assertThat(node(model, "orders").tags()).containsExactly("db");
    assertThat(node(model, "orders").summary()).isEqualTo("Orders of the shop.");
    assertThat(node(model, "orders/model").kind()).isEqualTo("layer");
    assertThat(model.nodes()).noneMatch(n -> n.id().startsWith("tool"));

    assertThat(edges(model, Origin.DECLARED))
        .containsExactlyInAnyOrder(
            "orders -> kernel api",
            "app:web -> orders implementation",
            "app:web -> kernel implementation");
    assertThat(edges(model, Origin.OBSERVED))
        .containsExactlyInAnyOrder(
            "orders/model -> kernel/model null", "app:web/application -> orders/model null");
  }

  @Test
  void analysesOnlyTheProductionCode() throws Exception {
    write(
        "kernel/build.gradle",
        """
        plugins { id 'java-library' }
        dependencies { testImplementation project(':orders') }
        """);
    write(
        "kernel/src/test/java/shop/kernel/model/MoneyTest.java",
        "package shop.kernel.model;\nimport shop.orders.model.Order;\nclass MoneyTest { Order order; }\n");

    run("archmapModel");

    Model model = ArchmapJson.readModel(build.resolve("build/archmap/model.json"));
    assertThat(model.edges())
        .noneMatch(e -> e.from().startsWith("kernel") && e.to().startsWith("orders"));
    assertThat(node(model, "kernel/model").sources())
        .extracting(s -> s.path())
        .containsExactly("kernel/src/main/java/shop/kernel/model/");
    assertThat(model.metrics()).containsOnlyKeys("classes", "loc");
  }

  @Test
  void takesFurtherSourceSetsOfProductionCode() throws Exception {
    write(
        "kernel/build.gradle",
        """
        plugins { id 'java-library' }
        sourceSets { extra }
        """);
    write(
        "kernel/src/extra/java/shop/kernel/extra/Extra.java",
        "package shop.kernel.extra;\npublic class Extra {}\n");
    Files.writeString(
        build.resolve("build.gradle"),
        Files.readString(build.resolve("build.gradle"))
            .replace("exclude 'tool'", "exclude 'tool'\n    sourceSets = ['main', 'extra']"));

    run("archmapModel");

    Model model = ArchmapJson.readModel(build.resolve("build/archmap/model.json"));
    assertThat(model.nodes()).anyMatch(n -> n.id().equals("kernel/extra"));
  }

  @Test
  void isUpToDateAndUsesTheConfigurationCache() throws Exception {
    run("archmapModel", "--configuration-cache");
    BuildResult again = run("archmapModel", "--configuration-cache");

    assertThat(again.task(":archmapModel").getOutcome()).isEqualTo(TaskOutcome.UP_TO_DATE);
    assertThat(again.getOutput()).contains("Reusing configuration cache");

    write(
        "kernel/src/main/java/shop/kernel/model/Currency.java",
        "package shop.kernel.model;\npublic enum Currency { CHF }\n");
    BuildResult changed = run("archmapModel", "--configuration-cache");

    assertThat(changed.task(":archmapModel").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
  }

  @Test
  void writesThePage() throws Exception {
    BuildResult result = run("archmapHtml");

    assertThat(result.task(":archmapModel").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
    String page = Files.readString(build.resolve("build/archmap/archmap.html"));
    assertThat(page).contains("id=\"archmap-model\"").contains("\"orders\"");
  }

  @Test
  void writesTheChangesAgainstTheBase() throws Exception {
    git("init", "-q", "-b", "main");
    git("add", ".");
    git("-c", "user.name=t", "-c", "user.email=t@example.org", "commit", "-q", "-m", "base");
    write(
        "orders/src/main/java/shop/orders/model/Order.java",
        "package shop.orders.model;\nimport shop.kernel.model.Money;\npublic record Order(Money total, int count) {}\n");

    BuildResult result = run("archmapDiff");

    assertThat(result.task(":archmapDiff").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
    var overlay = ArchmapJson.readOverlay(build.resolve("build/archmap/change-overlay.json"));
    assertThat(overlay.nodes()).extracting(e -> e.id()).containsExactly("orders/model");
    assertThat(Files.readString(build.resolve("build/archmap/archmap-diff.html")))
        .contains("archmap-overlay");
  }

  @Test
  void leavesOutTheChangesOfTheTests() throws Exception {
    write(
        "orders/src/test/java/shop/orders/model/OrderTest.java",
        "package shop.orders.model;\nclass OrderTest {}\n");
    git("init", "-q", "-b", "main");
    git("add", ".");
    git("-c", "user.name=t", "-c", "user.email=t@example.org", "commit", "-q", "-m", "base");
    write(
        "orders/src/test/java/shop/orders/model/OrderTest.java",
        "package shop.orders.model;\nclass OrderTest { int x; }\n");
    write("kernel/build.gradle", "plugins { id 'java-library' }\n// changed\n");

    run("archmapDiff");

    var overlay = ArchmapJson.readOverlay(build.resolve("build/archmap/change-overlay.json"));
    assertThat(overlay.nodes()).extracting(e -> e.id()).containsExactly("kernel");
    assertThat(overlay.unassigned()).isNull();
  }

  @Test
  void leavesOutProjectsWithoutProductionCode() throws Exception {
    Files.writeString(
        build.resolve("settings.gradle"),
        Files.readString(build.resolve("settings.gradle")) + "include 'it'\n");
    write(
        "it/build.gradle",
        "plugins { id 'java' }\ndependencies { testImplementation project(':orders') }\n");
    write("it/src/test/java/shop/it/OrdersIT.java", "package shop.it;\nclass OrdersIT {}\n");

    BuildResult result = run("archmapModel");

    Model model = ArchmapJson.readModel(build.resolve("build/archmap/model.json"));
    assertThat(model.nodes()).noneMatch(n -> n.id().equals("it"));
    assertThat(result.getOutput()).doesNotContain("'it'");
  }

  @Test
  void listsTheTasksInTheirOwnGroup() {
    assertThat(run("tasks", "--group", "archmap").getOutput())
        .contains("Archmap tasks")
        .contains("archmapModel - ")
        .contains("archmapHtml - ")
        .contains("archmapDiff - ");
  }

  @Test
  void warnsAboutUnknownModules() throws Exception {
    Files.writeString(
        build.resolve("build.gradle"),
        Files.readString(build.resolve("build.gradle"))
            .replace("modules 'kernel'", "modules 'kernel', 'nope'"));

    assertThat(run("archmapModel").getOutput())
        .contains("archmap: group foundation names 'nope', which is no Java project");
  }

  @Test
  void filtersPackagesAndExcludesModulesByPattern() throws Exception {
    replaceInBuild(
        "exclude 'tool'",
        "exclude 'to*'\n    basePackages 'shop'\n    excludePackages '..generated..'");
    write(
        "orders/src/main/java/shop/orders/generated/OrderDto.java",
        "package shop.orders.generated;\nimport shop.kernel.model.Money;\npublic record OrderDto(Money total) {}\n");
    write(
        "kernel/src/main/java/other/Helper.java",
        "package other;\nimport shop.kernel.model.Money;\npublic class Helper { Money money; }\n");

    BuildResult result = run("archmapModel");

    Model model = ArchmapJson.readModel(build.resolve("build/archmap/model.json"));
    assertThat(model.nodes())
        .extracting(Node::id)
        .containsExactlyInAnyOrder(
            "kernel", "kernel/model", "orders", "orders/model", "app:web", "app:web/application");
    assertThat(edges(model, Origin.OBSERVED))
        .containsExactlyInAnyOrder(
            "orders/model -> kernel/model null",
            "app:web/application -> orders/model null",
            // the excluded OrderDto still counts for its module
            "orders -> kernel/model null");
    assertThat(result.getOutput()).doesNotContain("archmap: exclude");
  }

  @Test
  void theEvidenceLimitCanBeSet() throws Exception {
    replaceInBuild("exclude 'tool'", "exclude 'tool'\n    evidenceLimit = 1");
    write(
        "orders/src/main/java/shop/orders/model/Refund.java",
        "package shop.orders.model;\nimport shop.kernel.model.Money;\npublic record Refund(Money amount) {}\n");

    run("archmapModel");

    Model model = ArchmapJson.readModel(build.resolve("build/archmap/model.json"));
    Edge e =
        model.edges().stream()
            .filter(x -> x.from().equals("orders/model") && x.to().equals("kernel/model"))
            .findFirst()
            .orElseThrow();
    assertThat(e.weight()).isEqualTo(2);
    assertThat(e.evidence()).hasSize(1);
    assertThat(e.evidenceOmitted()).isEqualTo(1);
  }

  @Test
  void aModulesRootPackageCanBeSet() throws Exception {
    replaceInBuild(
        "orders { tags 'db' }", "orders { tags 'db'; rootPackage = 'shop.orders.model' }");

    run("archmapModel");

    Model model = ArchmapJson.readModel(build.resolve("build/archmap/model.json"));
    assertThat(model.nodes()).noneMatch(n -> n.id().startsWith("orders/"));
    assertThat(edges(model, Origin.OBSERVED))
        .containsExactlyInAnyOrder(
            "orders -> kernel/model null", "app:web/application -> orders null");
  }

  @Test
  void warnsAboutExcludesThatMatchNothing() throws Exception {
    replaceInBuild("exclude 'tool'", "exclude 'tool', 'examples:*'");

    assertThat(run("archmapModel").getOutput())
        .contains("archmap: exclude 'examples:*' matches no Java project");
  }

  @Test
  void reportsABadPackagePattern() throws Exception {
    replaceInBuild("exclude 'tool'", "exclude 'tool'\n    excludePackages 'a...b'");

    BuildResult result = runner("archmapModel").buildAndFail();

    assertThat(result.getOutput()).contains("archmap: not a package pattern: 'a...b'");
  }

  @Test
  void moduleGlobs() {
    assertThat(ArchmapPlugin.glob("examples:*").matcher("examples:demo").matches()).isTrue();
    assertThat(ArchmapPlugin.glob("*-testfixtures").matcher("app:core-testfixtures").matches())
        .isTrue();
    assertThat(ArchmapPlugin.glob("app.core").matcher("appxcore").matches()).isFalse();
    assertThat(ArchmapPlugin.glob("tool").matcher("tools").matches()).isFalse();
  }

  private void replaceInBuild(String from, String to) throws Exception {
    String before = Files.readString(build.resolve("build.gradle"));
    assertThat(before).contains(from);
    Files.writeString(build.resolve("build.gradle"), before.replace(from, to));
  }

  private BuildResult run(String... args) {
    return runner(args).build();
  }

  private GradleRunner runner(String... args) {
    List<String> arguments = new ArrayList<>(List.of(args));
    arguments.add("--stacktrace");
    return GradleRunner.create()
        .withProjectDir(build.toFile())
        .withArguments(arguments)
        .withPluginClasspath();
  }

  private static Node node(Model model, String id) {
    return model.nodes().stream()
        .filter(n -> n.id().equals(id))
        .findFirst()
        .orElseThrow(() -> new AssertionError("no node " + id));
  }

  private static List<String> edges(Model model, Origin origin) {
    return model.edges().stream()
        .filter(e -> e.origin() == origin)
        .map(
            e ->
                e.from()
                    + " -> "
                    + e.to()
                    + " "
                    + (e.origin() == Origin.DECLARED ? configuration(e) : e.scope()))
        .toList();
  }

  private static Object configuration(Edge e) {
    return e.attributes().get("configuration");
  }

  private void write(String path, String content) throws Exception {
    Path p = build.resolve(path);
    Files.createDirectories(p.getParent());
    Files.writeString(p, content);
  }

  private void git(String... args) throws Exception {
    var cmd = new ArrayList<>(List.of("git", "-C", build.toString()));
    cmd.addAll(List.of(args));
    assertThat(new ProcessBuilder(cmd).inheritIO().start().waitFor()).isZero();
  }
}
