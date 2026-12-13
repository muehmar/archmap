package io.github.muehmar.archmap.model;

import java.util.List;
import java.util.Map;
import lombok.Builder;

/** What an overlay says about something: status, values, note and items. */
@Builder(toBuilder = true)
public record EntryContent(
    ChangeStatus status,
    Map<String, Number> values,
    String note,
    List<Item> items,
    Integer itemsOmitted) {
  public EntryContent {
    values = Lists.of(values);
    items = Lists.of(items);
  }
}
