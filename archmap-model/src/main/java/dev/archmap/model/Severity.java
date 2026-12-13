package dev.archmap.model;

import com.fasterxml.jackson.annotation.JsonProperty;

/** How bad breaking a rule is; absent means {@link #ERROR}. */
public enum Severity {
  @JsonProperty("error")
  ERROR,
  @JsonProperty("warning")
  WARNING,
  @JsonProperty("info")
  INFO
}
