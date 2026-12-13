package dev.archmap.model;

import java.util.List;
import lombok.Builder;

/**
 * A rule over edges. A deny rule forbids the edges it matches unless an allow rule matches them
 * too. Absent conditions match everything.
 */
@Builder(toBuilder = true)
public record Rule(
    String id,
    String summary,
    String description,
    Effect effect,
    Severity severity,
    Selector from,
    Selector to,
    List<String> edgeKinds,
    List<Origin> origins,
    List<String> scopes,
    Relation relation,
    List<Link> links) {
  public Rule {
    edgeKinds = edgeKinds == null ? null : List.copyOf(edgeKinds);
    origins = origins == null ? null : List.copyOf(origins);
    scopes = scopes == null ? null : List.copyOf(scopes);
    links = Lists.of(links);
  }

  public Effect effectOrDeny() {
    return effect == null ? Effect.DENY : effect;
  }
}
