package io.github.muehmar.archmap.model;

import com.fasterxml.jackson.annotation.JsonProperty;

/** Change of an element between two revisions. */
public enum ChangeStatus {
  @JsonProperty("added")
  ADDED,
  @JsonProperty("removed")
  REMOVED,
  @JsonProperty("modified")
  MODIFIED,
  @JsonProperty("renamed")
  RENAMED,
  @JsonProperty("unchanged")
  UNCHANGED
}
