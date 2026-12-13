package io.github.muehmar.archmap.model;

/**
 * Reference to an edge of a model. Without kind, origin or scope it refers to every edge between
 * the two nodes.
 */
public record EdgeRef(String from, String to, String kind, Origin origin, String scope) {
  /** Whether the edge is one this reference refers to. */
  public boolean matches(Edge edge) {
    return from.equals(edge.from())
        && to.equals(edge.to())
        && (kind == null || kind.equals(edge.kind()))
        && (origin == null || origin == edge.origin())
        && (scope == null || scope.equals(edge.scopeOrMain()));
  }
}
