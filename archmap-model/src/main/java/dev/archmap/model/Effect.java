package dev.archmap.model;

import com.fasterxml.jackson.annotation.JsonProperty;

/** What a rule does with the edges it matches; absent means {@link #DENY}. */
public enum Effect {
  @JsonProperty("deny")
  DENY,
  @JsonProperty("allow")
  ALLOW
}
