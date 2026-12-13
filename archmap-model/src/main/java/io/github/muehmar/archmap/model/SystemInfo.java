package io.github.muehmar.archmap.model;

import java.util.List;
import java.util.Map;
import lombok.Builder;

/** The system a model describes ({@code system} in the JSON). */
@Builder(toBuilder = true)
public record SystemInfo(
    String id,
    String name,
    String summary,
    String description,
    Provenance provenance,
    List<Link> links,
    Map<String, Object> attributes) {
  public SystemInfo {
    links = Lists.of(links);
    attributes = Lists.of(attributes);
  }
}
