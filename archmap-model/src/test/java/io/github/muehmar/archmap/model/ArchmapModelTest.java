package io.github.muehmar.archmap.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.node.ObjectNode;

class ArchmapModelTest {
  private static final Path HARBOR =
      Path.of(System.getProperty("archmap.repository"), "examples/harbor");
  private final ArchmapValidator validator = new ArchmapValidator();

  @Test
  void readsAndWritesTheExampleUnchanged() throws Exception {
    for (String file : new String[] {"model.json", "change-overlay.json"}) {
      String json = Files.readString(HARBOR.resolve(file));
      Object document =
          file.startsWith("model") ? ArchmapJson.readModel(json) : ArchmapJson.readOverlay(json);

      assertThat(ArchmapJson.toTree(document)).isEqualTo(ArchmapJson.readTree(json));
    }
  }

  @Test
  void writesLikeTheExample() throws Exception {
    String json = Files.readString(HARBOR.resolve("change-overlay.json"));

    assertThat(ArchmapJson.toJson(ArchmapJson.readOverlay(json))).isEqualTo(json);
  }

  @Test
  void theExampleIsValid() throws Exception {
    String model = Files.readString(HARBOR.resolve("model.json"));
    String overlay = Files.readString(HARBOR.resolve("change-overlay.json"));

    assertThat(validator.validateModel(model)).isEmpty();
    assertThat(validator.validateOverlay(overlay, ArchmapJson.readModel(model))).isEmpty();
  }

  @Test
  void findsSchemaProblems() throws Exception {
    ObjectNode model =
        (ObjectNode) ArchmapJson.readTree(Files.readString(HARBOR.resolve("model.json")));
    ((ObjectNode) model.get("nodes").get(0)).put("colour", "red");
    ((ObjectNode) model.get("nodes").get(1)).put("id", "bad id");
    ((ObjectNode) model.get("edges").get(0)).put("origin", "guessed");

    assertThat(validator.validateModel(model.toString()))
        .extracting(Problem::where)
        .contains("/nodes/0", "/nodes/1/id", "/edges/0/origin");
  }

  @Test
  void findsSemanticProblems() throws Exception {
    Model model = ArchmapJson.readModel(Files.readString(HARBOR.resolve("model.json")));
    var nodes = new java.util.ArrayList<>(model.nodes());
    nodes.add(Node.builder().id("x").kind("nope").name("x").parent("missing").group("g").build());
    var edges = new java.util.ArrayList<>(model.edges());
    edges.add(model.edges().get(0));
    edges.add(
        Edge.builder()
            .from("orders")
            .to("orders/model")
            .kind("depends")
            .origin(Origin.OBSERVED)
            .build());

    assertThat(validator.validateModel(model.toBuilder().nodes(nodes).edges(edges).build()))
        .extracting(Problem::toString)
        .contains(
            "node x: unknown kind nope",
            "node x: unknown parent missing",
            "node x: unknown group g",
            "edge orders -> orders/model (depends): between a node and itself or its ancestor")
        .anyMatch(p -> p.endsWith("duplicate edge"));
  }
}
