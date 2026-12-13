package io.github.muehmar.archmap.model;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Where code of a node is: a path relative to the repository root (a directory if it ends with
 * {@code /}) or a package (with its subpackages).
 *
 * @param scope what the code is for, e.g. {@code main} or {@code test}; null means {@code main}
 */
public record Source(String path, @JsonProperty("package") String packageName, String scope) {
  public static Source path(String path) {
    return new Source(path, null, null);
  }

  public static Source path(String path, String scope) {
    return new Source(path, null, "main".equals(scope) ? null : scope);
  }
}
