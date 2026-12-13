package io.github.muehmar.archmap.model;

import java.util.List;
import java.util.Map;
import lombok.Builder;

/**
 * An element of the structure: a module, a component, a library, a table, … The tree comes from
 * {@code parent} alone.
 */
@Builder(toBuilder = true)
public record Node(
    String id,
    String parent,
    String kind,
    String name,
    String summary,
    String description,
    NodeStatus status,
    Boolean external,
    String group,
    Integer tier,
    Double order,
    List<String> tags,
    Map<String, Number> metrics,
    List<Source> sources,
    List<Link> links,
    Map<String, Object> attributes) {
  public Node {
    tags = Lists.of(tags);
    metrics = Lists.of(metrics);
    sources = Lists.of(sources);
    links = Lists.of(links);
    attributes = Lists.of(attributes);
  }
}
