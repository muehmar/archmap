package io.github.muehmar.archmap.model;

import com.fasterxml.jackson.annotation.JsonProperty;

/** Life cycle of a node; absent means {@link #ACTIVE}. */
public enum NodeStatus {
  @JsonProperty("active")
  ACTIVE,
  @JsonProperty("legacy")
  LEGACY,
  @JsonProperty("deprecated")
  DEPRECATED,
  @JsonProperty("planned")
  PLANNED
}
