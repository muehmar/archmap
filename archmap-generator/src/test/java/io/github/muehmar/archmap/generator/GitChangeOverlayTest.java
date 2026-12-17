package io.github.muehmar.archmap.generator;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.muehmar.archmap.model.ArchmapValidator;
import io.github.muehmar.archmap.model.ChangeStatus;
import io.github.muehmar.archmap.model.Kind;
import io.github.muehmar.archmap.model.Kinds;
import io.github.muehmar.archmap.model.Model;
import io.github.muehmar.archmap.model.Node;
import io.github.muehmar.archmap.model.NodeEntry;
import io.github.muehmar.archmap.model.Overlay;
import io.github.muehmar.archmap.model.Source;
import io.github.muehmar.archmap.model.SystemInfo;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GitChangeOverlayTest {
  @TempDir Path repo;

  @Test
  void mapsTheChangedFilesToTheMostSpecificNode() throws Exception {
    write("orders/src/Order.java", "a\nb\n");
    write("orders/src/place/PlaceOrder.java", "a\n");
    write("README.md", "x\n");
    git("init", "-q", "-b", "main");
    git("add", ".");
    git("-c", "user.name=t", "-c", "user.email=t@example.org", "commit", "-q", "-m", "base");
    write("orders/src/Order.java", "a\nb\nc\n");
    write("orders/src/place/PlaceOrder.java", "b\n");
    write("orders/src/place/Cancel.java", "new\n");
    write("README.md", "y\n");
    git("add", ".");
    git("-c", "user.name=t", "-c", "user.email=t@example.org", "commit", "-q", "-m", "change");

    Model model =
        Model.builder()
            .system(SystemInfo.builder().id("shop").name("Shop").build())
            .kinds(
                new Kinds(
                    Map.of("module", Kind.of("Module"), "feature", Kind.of("Feature")), Map.of()))
            .nodes(
                List.of(
                    Node.builder()
                        .id("orders")
                        .kind("module")
                        .name("orders")
                        .sources(List.of(Source.path("orders/")))
                        .build(),
                    Node.builder()
                        .id("orders/place")
                        .parent("orders")
                        .kind("feature")
                        .name("place")
                        .sources(List.of(Source.path("orders/src/place/")))
                        .build()))
            .build();

    Overlay overlay = GitChangeOverlay.between(repo, model, "HEAD~1", "HEAD", 10);

    assertThat(new ArchmapValidator().validateOverlay(overlay, model)).isEmpty();
    NodeEntry place = entry(overlay, "orders/place");
    assertThat(place.values())
        .containsEntry("lines-added", 2)
        .containsEntry("lines-removed", 1)
        .containsEntry("files", 2);
    assertThat(place.items())
        .extracting(i -> i.label() + " " + i.status())
        .containsExactlyInAnyOrder("Cancel.java ADDED", "PlaceOrder.java MODIFIED");
    assertThat(entry(overlay, "orders").values())
        .containsEntry("lines-added", 1)
        .containsEntry("files", 1);
    assertThat(overlay.unassigned().items()).extracting(i -> i.path()).containsExactly("README.md");
    assertThat(overlay.kind()).isEqualTo(Overlay.CHANGE);
    assertThat(place.status()).isEqualTo(ChangeStatus.MODIFIED);
  }

  @Test
  void leavesOutTheIgnoredPaths() throws Exception {
    write("orders/src/main/Order.java", "a\n");
    write("orders/src/test/OrderTest.java", "a\n");
    write("orders/build.gradle", "a\n");
    git("init", "-q", "-b", "main");
    git("add", ".");
    git("-c", "user.name=t", "-c", "user.email=t@example.org", "commit", "-q", "-m", "base");
    write("orders/src/test/OrderTest.java", "a\nb\n");
    write("orders/build.gradle", "b\n");
    Model model =
        Model.builder()
            .system(SystemInfo.builder().id("shop").name("Shop").build())
            .kinds(new Kinds(Map.of("module", Kind.of("Module")), Map.of()))
            .nodes(
                List.of(
                    Node.builder()
                        .id("orders")
                        .kind("module")
                        .name("orders")
                        .sources(List.of(Source.path("orders/")))
                        .build()))
            .build();

    Overlay overlay =
        GitChangeOverlay.between(repo, model, "HEAD", null, 10, List.of("orders/src/test/"));

    assertThat(entry(overlay, "orders").items())
        .extracting(i -> i.path())
        .containsExactly("orders/build.gradle");
    assertThat(overlay.unassigned()).isNull();
  }

  @Test
  void renamedPaths() {
    assertThat(GitChangeOverlay.renamedPath("a/{b => c}/D.java")).isEqualTo("a/c/D.java");
    assertThat(GitChangeOverlay.renamedPath("a/{ => c}/D.java")).isEqualTo("a/c/D.java");
    assertThat(GitChangeOverlay.renamedPath("old.txt => new.txt")).isEqualTo("new.txt");
  }

  private NodeEntry entry(Overlay o, String id) {
    return o.nodes().stream().filter(e -> e.id().equals(id)).findFirst().orElseThrow();
  }

  private void write(String path, String content) throws Exception {
    Path p = repo.resolve(path);
    Files.createDirectories(p.getParent());
    Files.writeString(p, content);
  }

  private void git(String... args) throws Exception {
    var cmd = new java.util.ArrayList<>(List.of("git", "-C", repo.toString()));
    cmd.addAll(List.of(args));
    Process p = new ProcessBuilder(cmd).inheritIO().start();
    assertThat(p.waitFor()).isZero();
  }
}
