package io.github.muehmar.archmap.model;

import java.util.List;
import java.util.Map;
import lombok.Builder;

/**
 * A directed relation from one node to another, on any level.
 *
 * @param scope what code the relation is for; null means {@code main}
 * @param weight how strong it is, e.g. the number of class dependencies; may be null
 */
@Builder(toBuilder = true)
public record Edge(
    String from,
    String to,
    String kind,
    Origin origin,
    String scope,
    Integer weight,
    String summary,
    String description,
    List<Evidence> evidence,
    Integer evidenceOmitted,
    List<String> tags,
    List<Link> links,
    Map<String, Object> attributes) {
  public static final String MAIN = "main";

  public Edge {
    evidence = Lists.of(evidence);
    tags = Lists.of(tags);
    links = Lists.of(links);
    attributes = Lists.of(attributes);
  }

  /** The scope, {@code main} if absent. */
  public String scopeOrMain() {
    return scope == null ? MAIN : scope;
  }

  /** The key no two edges of a model share. */
  public EdgeRef ref() {
    return new EdgeRef(from, to, kind, origin, scopeOrMain());
  }
}
