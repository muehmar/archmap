package io.github.muehmar.archmap.generator;

import io.github.muehmar.archmap.model.Link;
import io.github.muehmar.archmap.model.NodeStatus;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import lombok.Builder;
import lombok.Singular;

/**
 * A module of the system and where its code is.
 *
 * <p>A class belongs to the module if it lies in one of its class directories and, if {@code
 * rootPackage} is given, in that package; so several modules may share a directory. Without a root
 * package the module's root is the deepest package that holds all its main classes (all its classes
 * if it has no main classes), cut after the segment that equals the module's name if there is one
 * ({@code customer-care} matches {@code customercare}, {@code app:core} matches {@code core}).
 *
 * @param id the node id, e.g. the name of the build project
 * @param directory the module's directory, for the node's sources; may be null
 * @param classes class directories (or jars) by scope, e.g. {@code main}, {@code test}
 * @param sources source directories by scope
 */
@Builder(toBuilder = true)
public record ModuleSpec(
    String id,
    String name,
    String group,
    NodeStatus status,
    String summary,
    String description,
    Double order,
    @Singular List<String> tags,
    Path directory,
    String rootPackage,
    @Singular("classes") Map<String, List<Path>> classes,
    @Singular("sources") Map<String, List<Path>> sources,
    @Singular List<Link> links,
    @Singular Map<String, Object> attributes) {
  public ModuleSpec {
    if (id == null || id.isBlank()) {
      throw new IllegalArgumentException("a module needs an id");
    }
    name = name == null ? id : name;
  }

  List<Path> classes(String scope) {
    return classes.getOrDefault(scope, List.of());
  }

  List<Path> sources(String scope) {
    return sources.getOrDefault(scope, List.of());
  }
}
