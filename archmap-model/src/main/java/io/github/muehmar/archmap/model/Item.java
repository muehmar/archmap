package io.github.muehmar.archmap.model;

import java.util.Map;
import lombok.Builder;

/** A detail of an overlay entry, e.g. a changed file. */
@Builder(toBuilder = true)
public record Item(
    String label,
    String path,
    String previousPath,
    String href,
    ChangeStatus status,
    Map<String, Number> values) {
  public Item {
    values = Lists.of(values);
  }
}
