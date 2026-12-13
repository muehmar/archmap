package io.github.muehmar.archmap.model;

/**
 * Something wrong with a document.
 *
 * @param where the place in the document, e.g. {@code /nodes/3/kind} or {@code node core/model}
 */
public record Problem(String where, String message) {
  @Override
  public String toString() {
    return where + ": " + message;
  }
}
