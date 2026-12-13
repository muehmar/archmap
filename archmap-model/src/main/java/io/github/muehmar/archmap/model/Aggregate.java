package io.github.muehmar.archmap.model;

import com.fasterxml.jackson.annotation.JsonProperty;

/** How a value rolls up to the ancestors of a node; absent means {@link #SUM}. */
public enum Aggregate {
  @JsonProperty("sum")
  SUM,
  @JsonProperty("max")
  MAX,
  @JsonProperty("min")
  MIN,
  @JsonProperty("none")
  NONE
}
