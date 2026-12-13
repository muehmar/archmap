package io.github.muehmar.archmap.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import java.util.Map;
import lombok.Builder;

/**
 * Annotations on the nodes and edges of a model: the changes of a diff, coverage, churn, …
 *
 * @param kind what the overlay shows, e.g. {@code change}
 * @param base for an overlay comparing two revisions: the older one; may be null
 */
@Builder(toBuilder = true)
public record Overlay(
    @JsonProperty("$schema") String schema,
    String format,
    String id,
    String kind,
    String label,
    String summary,
    String description,
    Provenance provenance,
    ModelRef model,
    Revision base,
    Map<String, ValueDefinition> values,
    List<NodeEntry> nodes,
    List<EdgeEntry> edges,
    EntryContent unassigned,
    List<Link> links,
    Map<String, Object> attributes) {
  public static final String FORMAT = "archmap-overlay/1";
  public static final String CHANGE = "change";

  public Overlay {
    format = format == null ? FORMAT : format;
    values = Lists.of(values);
    nodes = Lists.of(nodes);
    edges = Lists.of(edges);
    links = Lists.of(links);
    attributes = Lists.of(attributes);
  }
}
