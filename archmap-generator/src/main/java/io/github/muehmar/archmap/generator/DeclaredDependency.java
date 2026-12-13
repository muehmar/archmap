package io.github.muehmar.archmap.generator;

import java.util.Map;

/**
 * A dependency the build declares, from a module to a module or library.
 *
 * @param scope what code it is for, e.g. {@code main} or {@code test}
 * @param attributes e.g. the configuration it is declared in
 */
public record DeclaredDependency(
    String from, String to, String scope, Map<String, Object> attributes) {
  public DeclaredDependency {
    scope = scope == null ? "main" : scope;
    attributes = attributes == null ? Map.of() : Map.copyOf(attributes);
  }

  public static DeclaredDependency of(String from, String to) {
    return new DeclaredDependency(from, to, "main", Map.of());
  }
}
