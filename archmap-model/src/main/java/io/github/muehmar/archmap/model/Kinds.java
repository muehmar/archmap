package io.github.muehmar.archmap.model;

import java.util.Map;

/** The kinds of nodes and edges a model uses, by key. */
public record Kinds(Map<String, Kind> nodes, Map<String, Kind> edges) {
  public Kinds {
    nodes = Lists.of(nodes);
    edges = Lists.of(edges);
  }
}
