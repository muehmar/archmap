package io.github.muehmar.archmap.generator;

import java.util.Map;

/**
 * A dependency the build declares for the production code, from a module to a module or library.
 *
 * @param attributes e.g. the configuration it is declared in
 */
public record DeclaredDependency(String from, String to, Map<String, Object> attributes) {
  public DeclaredDependency {
    attributes = attributes == null ? Map.of() : Map.copyOf(attributes);
  }

  public static DeclaredDependency of(String from, String to) {
    return new DeclaredDependency(from, to, Map.of());
  }
}
