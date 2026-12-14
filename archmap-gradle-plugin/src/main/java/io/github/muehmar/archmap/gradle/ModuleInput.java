package io.github.muehmar.archmap.gradle;

import java.io.Serializable;
import java.util.List;

/**
 * What the plugin read of one Java project, as task input: the directories of its production code
 * and its project dependencies.
 */
record ModuleInput(
    String id,
    String directory,
    List<String> classes,
    List<String> sources,
    List<Declared> declared)
    implements Serializable {

  /** A project dependency, declared in {@code configuration}. */
  record Declared(String to, String configuration) implements Serializable {}
}
