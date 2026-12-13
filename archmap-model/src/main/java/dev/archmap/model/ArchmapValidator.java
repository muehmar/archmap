package dev.archmap.model;

import com.networknt.schema.Schema;
import com.networknt.schema.SchemaLocation;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import tools.jackson.databind.JsonNode;

/**
 * Checks documents against the JSON Schemas of the format and against the rules of {@code
 * doc/format.md} that a schema cannot express: references between nodes, kinds, groups, metrics,
 * edges, rules and violations.
 */
public final class ArchmapValidator {
  public static final String COMMON_ID = "urn:archmap:schema:common:1";
  public static final String MODEL_ID = "urn:archmap:schema:model:1";
  public static final String OVERLAY_ID = "urn:archmap:schema:overlay:1";

  private final Schema modelSchema;
  private final Schema overlaySchema;

  public ArchmapValidator() {
    Map<String, String> schemas = new HashMap<>();
    schemas.put(COMMON_ID, resource("common.schema.json"));
    schemas.put(MODEL_ID, resource("model.schema.json"));
    schemas.put(OVERLAY_ID, resource("overlay.schema.json"));
    SchemaRegistry registry =
        SchemaRegistry.withDefaultDialect(
            SpecificationVersion.DRAFT_2020_12, b -> b.schemas(schemas));
    modelSchema = registry.getSchema(SchemaLocation.of(MODEL_ID));
    overlaySchema = registry.getSchema(SchemaLocation.of(OVERLAY_ID));
  }

  /** Problems of a model document; empty if it is valid. */
  public List<Problem> validateModel(String json) {
    List<Problem> problems = schemaProblems(modelSchema, ArchmapJson.readTree(json));
    if (problems.isEmpty()) {
      problems.addAll(semanticProblems(ArchmapJson.readModel(json)));
    }
    return problems;
  }

  public List<Problem> validateModel(Model model) {
    return validateModel(ArchmapJson.toCompactJson(model));
  }

  /**
   * Problems of an overlay document; with its model (may be null) also whether the nodes it names
   * exist.
   */
  public List<Problem> validateOverlay(String json, Model model) {
    List<Problem> problems = schemaProblems(overlaySchema, ArchmapJson.readTree(json));
    if (problems.isEmpty()) {
      problems.addAll(semanticProblems(ArchmapJson.readOverlay(json), model));
    }
    return problems;
  }

  public List<Problem> validateOverlay(Overlay overlay, Model model) {
    return validateOverlay(ArchmapJson.toCompactJson(overlay), model);
  }

  private static List<Problem> schemaProblems(Schema schema, JsonNode document) {
    List<Problem> problems = new ArrayList<>();
    for (var error : schema.validate(document)) {
      String where = error.getInstanceLocation().toString();
      problems.add(new Problem(where.isEmpty() ? "$" : where, error.getMessage()));
    }
    return problems;
  }

  // ------------------------------------------------------------------------------------- model

  static List<Problem> semanticProblems(Model model) {
    List<Problem> problems = new ArrayList<>();
    Map<String, Node> nodes = new LinkedHashMap<>();
    for (Node n : model.nodes()) {
      if (nodes.put(n.id(), n) != null) {
        problems.add(new Problem("node " + n.id(), "duplicate id"));
      }
    }
    Set<String> groups = new HashSet<>();
    for (Group g : model.groups()) {
      if (!groups.add(g.id())) {
        problems.add(new Problem("group " + g.id(), "duplicate id"));
      }
    }
    for (Node n : nodes.values()) {
      String where = "node " + n.id();
      if (!model.kinds().nodes().containsKey(n.kind())) {
        problems.add(new Problem(where, "unknown kind " + n.kind()));
      }
      if (n.parent() != null && !nodes.containsKey(n.parent())) {
        problems.add(new Problem(where, "unknown parent " + n.parent()));
      }
      if (n.group() != null && !groups.contains(n.group())) {
        problems.add(new Problem(where, "unknown group " + n.group()));
      }
      for (String metric : n.metrics().keySet()) {
        if (!model.metrics().containsKey(metric)) {
          problems.add(new Problem(where, "undefined metric " + metric));
        }
      }
      Set<String> seen = new HashSet<>(Set.of(n.id()));
      for (String p = n.parent(); p != null && nodes.containsKey(p); p = nodes.get(p).parent()) {
        if (!seen.add(p)) {
          problems.add(new Problem(where, "parent cycle"));
          break;
        }
      }
    }
    Set<EdgeRef> keys = new HashSet<>();
    for (Edge e : model.edges()) {
      EdgeRef key = e.ref();
      String where = "edge " + e.from() + " -> " + e.to() + " (" + e.kind() + ")";
      if (!keys.add(key)) {
        problems.add(new Problem(where, "duplicate edge"));
      }
      for (String end : List.of(e.from(), e.to())) {
        if (!nodes.containsKey(end)) {
          problems.add(new Problem(where, "unknown node " + end));
        }
      }
      if (!model.kinds().edges().containsKey(e.kind())) {
        problems.add(new Problem(where, "unknown kind " + e.kind()));
      }
      if (isAncestorOrSelf(nodes, e.from(), e.to()) || isAncestorOrSelf(nodes, e.to(), e.from())) {
        problems.add(new Problem(where, "between a node and itself or its ancestor"));
      }
    }
    Set<String> rules = new HashSet<>();
    for (Rule r : model.rules()) {
      if (!rules.add(r.id())) {
        problems.add(new Problem("rule " + r.id(), "duplicate id"));
      }
    }
    for (Violation v : model.violations()) {
      String where = "violation of " + v.rule();
      if (!rules.contains(v.rule())) {
        problems.add(new Problem(where, "unknown rule"));
      }
      if (model.edges().stream().noneMatch(v.edge()::matches)) {
        problems.add(new Problem(where, "no edge " + v.edge().from() + " -> " + v.edge().to()));
      }
    }
    return problems;
  }

  private static boolean isAncestorOrSelf(Map<String, Node> nodes, String ancestor, String id) {
    for (String x = id; x != null; x = nodes.containsKey(x) ? nodes.get(x).parent() : null) {
      if (x.equals(ancestor)) {
        return true;
      }
    }
    return false;
  }

  // ----------------------------------------------------------------------------------- overlay

  static List<Problem> semanticProblems(Overlay overlay, Model model) {
    List<Problem> problems = new ArrayList<>();
    Set<String> defined = overlay.values().keySet();
    List<Map<String, Number>> values = new ArrayList<>();
    List<Item> items = new ArrayList<>();
    for (NodeEntry e : overlay.nodes()) {
      values.add(e.values());
      items.addAll(e.items());
    }
    for (EdgeEntry e : overlay.edges()) {
      values.add(e.values());
      items.addAll(e.items());
    }
    if (overlay.unassigned() != null) {
      values.add(overlay.unassigned().values());
      items.addAll(overlay.unassigned().items());
    }
    items.forEach(i -> values.add(i.values()));
    values.stream()
        .flatMap(v -> v.keySet().stream())
        .filter(k -> !defined.contains(k))
        .distinct()
        .forEach(k -> problems.add(new Problem("overlay " + overlay.id(), "undefined value " + k)));
    if (model != null) {
      Set<String> ids = new HashSet<>();
      model.nodes().forEach(n -> ids.add(n.id()));
      for (NodeEntry e : overlay.nodes()) {
        if (!ids.contains(e.id()) && e.status() != ChangeStatus.REMOVED) {
          problems.add(
              new Problem("overlay " + overlay.id(), "node " + e.id() + " not in the model"));
        }
      }
      if (overlay.model() != null
          && !Objects.equals(overlay.model().system(), model.system().id())) {
        problems.add(
            new Problem(
                "overlay " + overlay.id(), "belongs to system " + overlay.model().system()));
      }
    }
    return problems;
  }

  private static String resource(String name) {
    try (InputStream in =
        ArchmapValidator.class.getResourceAsStream("/dev/archmap/model/schema/" + name)) {
      if (in == null) {
        throw new IllegalStateException("schema missing: " + name);
      }
      return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
