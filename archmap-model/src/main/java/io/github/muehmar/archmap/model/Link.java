package io.github.muehmar.archmap.model;

/**
 * A link: an absolute URL, or a path relative to the repository root.
 *
 * @param kind what it points to, e.g. {@code source}, {@code doc}, {@code adr}; may be null
 */
public record Link(String label, String href, String kind) {
  public static Link of(String label, String href) {
    return new Link(label, href, null);
  }
}
