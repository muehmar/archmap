package io.github.muehmar.archmap.model;

import com.fasterxml.jackson.annotation.JsonProperty;

/** How an edge is known. */
public enum Origin {
  /** The build declares it: for the code it is allowed. */
  @JsonProperty("declared")
  DECLARED,
  /** Found in the code. */
  @JsonProperty("observed")
  OBSERVED,
  /** Written down by hand, for what no generator can see. */
  @JsonProperty("documented")
  DOCUMENTED
}
