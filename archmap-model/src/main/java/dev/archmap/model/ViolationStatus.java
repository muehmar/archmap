package dev.archmap.model;

import com.fasterxml.jackson.annotation.JsonProperty;

/** Whether a violation was known before; absent means {@link #NEW}. */
public enum ViolationStatus {
  @JsonProperty("new")
  NEW,
  /** Documented, to be fixed. */
  @JsonProperty("known")
  KNOWN,
  /** A documented, intended exception. */
  @JsonProperty("accepted")
  ACCEPTED
}
