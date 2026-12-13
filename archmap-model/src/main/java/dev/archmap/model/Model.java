package dev.archmap.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import java.util.Map;
import lombok.Builder;

/**
 * The structure of one revision of a system: a tree of typed nodes, typed edges between nodes of
 * any level, groups, rules and their violations.
 *
 * @param schema the {@code $schema} reference of the document; may be null
 */
@Builder(toBuilder = true)
public record Model(
    @JsonProperty("$schema") String schema,
    String format,
    SystemInfo system,
    Kinds kinds,
    Map<String, ValueDefinition> metrics,
    List<Group> groups,
    @JsonInclude(JsonInclude.Include.ALWAYS) List<Node> nodes,
    List<Edge> edges,
    List<Rule> rules,
    List<Violation> violations) {
  public static final String FORMAT = "archmap-model/1";

  public Model {
    format = format == null ? FORMAT : format;
    metrics = Lists.of(metrics);
    groups = Lists.of(groups);
    nodes = Lists.of(nodes);
    edges = Lists.of(edges);
    rules = Lists.of(rules);
    violations = Lists.of(violations);
  }
}
