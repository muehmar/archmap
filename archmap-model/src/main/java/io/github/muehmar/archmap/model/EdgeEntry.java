package io.github.muehmar.archmap.model;

import java.util.List;
import java.util.Map;
import lombok.Builder;

/** Annotation of an edge, or of every edge between two nodes, by an overlay. */
@Builder(toBuilder = true)
public record EdgeEntry(
    EdgeRef edge,
    ChangeStatus status,
    Map<String, Number> values,
    String note,
    List<Item> items,
    Integer itemsOmitted) {
  public EdgeEntry {
    values = Lists.of(values);
    items = Lists.of(items);
  }
}
