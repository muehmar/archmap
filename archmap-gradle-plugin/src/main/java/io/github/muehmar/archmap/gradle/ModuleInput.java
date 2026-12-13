package io.github.muehmar.archmap.gradle;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * What the plugin read of one Java project, as task input: its directories per source set and its
 * project dependencies.
 */
record ModuleInput(
    String id,
    String directory,
    Map<String, List<String>> classes,
    Map<String, List<String>> sources,
    List<Declared> declared)
    implements Serializable {

  /** A project dependency, in the source set {@code scope}, declared in {@code configuration}. */
  record Declared(String to, String scope, String configuration) implements Serializable {}
}
