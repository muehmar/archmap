package dev.archmap.model;

import java.util.List;
import lombok.Builder;

/**
 * Selects nodes: all given properties must match, within a list any entry. In {@code ids}, globs
 * over node ids: {@code *} matches one segment, {@code **} any number of segments.
 */
@Builder(toBuilder = true)
public record Selector(List<String> ids, List<String> kinds, List<String> tags) {
  public static final Selector ALL = new Selector(null, null, null);

  public Selector {
    ids = ids == null ? null : List.copyOf(ids);
    kinds = kinds == null ? null : List.copyOf(kinds);
    tags = tags == null ? null : List.copyOf(tags);
  }

  public static Selector ids(String... globs) {
    return new Selector(List.of(globs), null, null);
  }

  public static Selector kinds(String... kinds) {
    return new Selector(null, List.of(kinds), null);
  }

  public static Selector tags(String... tags) {
    return new Selector(null, null, List.of(tags));
  }
}
