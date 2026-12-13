package io.github.muehmar.archmap.generator;

import io.github.muehmar.archmap.model.Kind;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** The kinds of the nodes for the packages below a module's root package. */
public interface NodeKinds {
  /**
   * The kind of a package node.
   *
   * @param depth 1 for a package directly below the root package
   * @param name the package's own name, e.g. {@code model}
   */
  String kind(int depth, String name);

  /** The definitions of the kinds this returns. */
  Map<String, Kind> definitions();

  /** {@code component} for the first level, {@code subcomponent} below. */
  static NodeKinds byDepth() {
    Map<String, Kind> defs = new LinkedHashMap<>();
    defs.put("component", new Kind("Component", "A package directly below a module's root."));
    defs.put("subcomponent", new Kind("Subcomponent", "A package below a component."));
    return of((depth, name) -> depth == 1 ? "component" : "subcomponent", defs);
  }

  /**
   * Layered modules: the first level is a {@code layer} if named {@code model}, {@code application}
   * or {@code infrastructure}, otherwise a {@code package}; below it {@code feature}.
   */
  static NodeKinds layered() {
    Set<String> layers = Set.of("model", "application", "infrastructure");
    Map<String, Kind> defs = new LinkedHashMap<>();
    defs.put("layer", new Kind("Layer", "`model`, `application` or `infrastructure` of a module."));
    defs.put("package", new Kind("Package", "A package of a module not in layered form."));
    defs.put("feature", new Kind("Feature", "A package below a layer or package."));
    return of(
        (depth, name) -> depth > 1 ? "feature" : layers.contains(name) ? "layer" : "package", defs);
  }

  static NodeKinds of(KindFunction function, Map<String, Kind> definitions) {
    Map<String, Kind> defs = Map.copyOf(definitions);
    return new NodeKinds() {
      @Override
      public String kind(int depth, String name) {
        return function.kind(depth, name);
      }

      @Override
      public Map<String, Kind> definitions() {
        return new LinkedHashMap<>(definitions);
      }

      @Override
      public String toString() {
        return "NodeKinds" + defs.keySet();
      }
    };
  }

  @FunctionalInterface
  interface KindFunction {
    String kind(int depth, String name);
  }
}
