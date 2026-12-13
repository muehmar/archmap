package io.github.muehmar.archmap.generator;

import java.util.List;

/**
 * An external library: the dependencies on classes in its packages become edges to its node.
 *
 * @param packages package prefixes, e.g. {@code org.jooq}
 */
public record Library(String id, String name, String summary, List<String> packages) {
  public Library {
    packages = List.copyOf(packages);
    name = name == null ? id : name;
  }

  public static Library of(String id, String... packages) {
    return new Library(id, id, null, List.of(packages));
  }
}
