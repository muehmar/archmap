package io.github.muehmar.archmap.model;

import lombok.Builder;

/**
 * Definition of a numeric value: a metric of a model or a value of an overlay.
 *
 * @param aggregate how the value rolls up the node tree; null means {@link Aggregate#SUM}
 */
@Builder(toBuilder = true)
public record ValueDefinition(String label, String description, String unit, Aggregate aggregate) {
  public static ValueDefinition of(String label) {
    return new ValueDefinition(label, null, null, null);
  }
}
