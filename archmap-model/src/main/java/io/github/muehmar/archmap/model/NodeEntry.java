package io.github.muehmar.archmap.model;

import java.util.List;
import java.util.Map;
import lombok.Builder;

/**
 * Annotation of a node by an overlay. The id may name a node that is only in the base model, e.g. a
 * removed one.
 */
@Builder(toBuilder = true)
public record NodeEntry(
    String id,
    ChangeStatus status,
    Map<String, Number> values,
    String note,
    List<Item> items,
    Integer itemsOmitted) {
  public NodeEntry {
    values = Lists.of(values);
    items = Lists.of(items);
  }
}
