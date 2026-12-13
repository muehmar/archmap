package io.github.muehmar.archmap.model;

/** A kind of node or edge, defined by the generator. */
public record Kind(String label, String description) {
  public static Kind of(String label) {
    return new Kind(label, null);
  }
}
