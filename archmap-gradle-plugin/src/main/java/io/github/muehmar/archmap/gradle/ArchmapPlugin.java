package io.github.muehmar.archmap.gradle;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.gradle.api.GradleException;
import org.gradle.api.Plugin;
import org.gradle.api.Project;
import org.gradle.api.artifacts.Configuration;
import org.gradle.api.artifacts.ProjectDependency;
import org.gradle.api.plugins.JavaPluginExtension;
import org.gradle.api.tasks.SourceSet;
import org.gradle.api.tasks.TaskProvider;

/**
 * {@code io.github.muehmar.archmap}: applied to the root project, it maps the Java projects of the
 * build.
 */
public class ArchmapPlugin implements Plugin<Project> {
  public static final String GROUP = "archmap";

  @Override
  public void apply(Project project) {
    if (project != project.getRootProject()) {
      throw new GradleException("archmap: apply the plugin to the root project");
    }
    ArchmapExtension ext = project.getExtensions().create("archmap", ArchmapExtension.class);
    ext.getSystem().getId().convention(project.getName());
    ext.getSystem().getName().convention(ext.getSystem().getId());
    var out = project.getLayout().getBuildDirectory().dir("archmap");
    String root = project.getProjectDir().getAbsolutePath();

    TaskProvider<ArchmapModelTask> model =
        project
            .getTasks()
            .register(
                "archmapModel",
                ArchmapModelTask.class,
                t -> {
                  t.setGroup(GROUP);
                  t.setDescription("Generates the archmap model of the build.");
                  t.getRootDirectory().set(root);
                  t.getSystemId().set(ext.getSystem().getId());
                  t.getSystemName().set(ext.getSystem().getName());
                  t.getSystemSummary().set(ext.getSystem().getSummary());
                  t.getNodeKinds().set(ext.getNodeKinds());
                  t.getDepth().set(ext.getDepth());
                  t.getEvidenceLimit().set(ext.getEvidenceLimit());
                  t.getBasePackages().set(ext.getBasePackages());
                  t.getExcludePackages().set(ext.getExcludePackages());
                  t.getModelFile().set(out.map(d -> d.file("model.json")));
                });
    project
        .getTasks()
        .register(
            "archmapHtml",
            ArchmapHtmlTask.class,
            t -> {
              t.setGroup(GROUP);
              t.setDescription("Writes the archmap page of the build.");
              t.getModelFile().set(model.flatMap(ArchmapModelTask::getModelFile));
              t.getHtmlFile().set(out.map(d -> d.file("archmap.html")));
            });
    project
        .getTasks()
        .register(
            "archmapDiff",
            ArchmapDiffTask.class,
            t -> {
              t.setGroup(GROUP);
              t.setDescription(
                  "Writes the archmap page with the changes against a git revision (--base).");
              t.getBase().convention(ext.getDiff().getBase());
              t.getRootDirectory().set(root);
              t.getModelFile().set(model.flatMap(ArchmapModelTask::getModelFile));
              t.getOverlayFile().set(out.map(d -> d.file("change-overlay.json")));
              t.getHtmlFile().set(out.map(d -> d.file("archmap-diff.html")));
            });

    // the projects are read once all are configured
    project
        .getGradle()
        .projectsEvaluated(
            g -> {
              model.configure(t -> readProjects(project, ext, t));
              project
                  .getTasks()
                  .named("archmapDiff", ArchmapDiffTask.class)
                  .configure(t -> t.getIgnoredPaths().set(ignoredPaths(project, ext)));
            });
  }

  /**
   * The directories of the source sets that are not mapped, e.g. {@code orders/src/test/java/},
   * relative to the root project: their changes are left out of the diff.
   */
  private static List<String> ignoredPaths(Project root, ArchmapExtension ext) {
    Set<String> mapped = new LinkedHashSet<>(ext.getSourceSets().get());
    Set<File> production = new LinkedHashSet<>();
    Set<File> other = new LinkedHashSet<>();
    for (Project p : root.getAllprojects()) {
      JavaPluginExtension java = p.getExtensions().findByType(JavaPluginExtension.class);
      if (java == null) {
        continue;
      }
      for (SourceSet s : java.getSourceSets()) {
        (mapped.contains(s.getName()) ? production : other).addAll(s.getAllSource().getSrcDirs());
      }
    }
    Path rootDir = root.getProjectDir().toPath().toAbsolutePath();
    return other.stream()
        .filter(d -> !production.contains(d))
        .map(d -> d.toPath().toAbsolutePath())
        .filter(d -> d.startsWith(rootDir) && !d.equals(rootDir))
        .map(d -> rootDir.relativize(d).toString().replace('\\', '/') + "/")
        .sorted()
        .toList();
  }

  private static void readProjects(Project root, ArchmapExtension ext, ArchmapModelTask task) {
    Map<String, Pattern> excludes = new LinkedHashMap<>();
    ext.getExcludes().get().forEach(e -> excludes.put(e, glob(e)));
    Set<String> excluded = new LinkedHashSet<>();
    Set<String> found = new LinkedHashSet<>();
    Set<String> sourceSets = new LinkedHashSet<>(ext.getSourceSets().get());
    for (Project p : root.getAllprojects()) {
      JavaPluginExtension java = p.getExtensions().findByType(JavaPluginExtension.class);
      String id = id(p);
      if (java == null || id.isEmpty() && p == root && !hasSources(java, sourceSets)) {
        continue;
      }
      found.add(id);
      List<String> matching =
          excludes.entrySet().stream()
              .filter(e -> e.getValue().matcher(id).matches())
              .map(Map.Entry::getKey)
              .toList();
      if (!matching.isEmpty()) {
        excluded.addAll(matching);
        continue;
      }
      if (!hasSources(java, sourceSets)) {
        // e.g. a project of integration tests or test fixtures: nothing of it would be mapped
        root.getLogger()
            .info("archmap: '{}' has no sources in the source sets {}; left out", id, sourceSets);
        continue;
      }
      List<String> classes = new ArrayList<>();
      List<String> sources = new ArrayList<>();
      List<ModuleInput.Declared> declared = new ArrayList<>();
      for (String name : ext.getSourceSets().get()) {
        SourceSet s = java.getSourceSets().findByName(name);
        if (s == null) {
          continue;
        }
        classes.addAll(paths(s.getOutput().getClassesDirs().getFiles()));
        sources.addAll(paths(s.getJava().getSrcDirs()));
        task.getClassFiles().from(s.getOutput().getClassesDirs());
        task.getSourceFiles().from(s.getJava().getSourceDirectories());
        for (ModuleInput.Declared d : declared(p, s, id)) {
          if (declared.stream().noneMatch(x -> x.to().equals(d.to()))) {
            declared.add(d);
          }
        }
      }
      task.getModules()
          .add(
              new ModuleInput(
                  id.isEmpty() ? p.getName() : id,
                  p.getProjectDir().getAbsolutePath(),
                  classes,
                  sources,
                  declared));
    }
    for (GroupSpec g : ext.getGroups()) {
      task.getGroups()
          .add(
              new GroupInput(
                  g.getName(),
                  g.getLabel().getOrElse(g.getName()),
                  g.getTier().getOrNull(),
                  g.getSummary().getOrNull(),
                  g.getModules().get()));
      warnUnknown(root, found, g.getModules().get(), "group " + g.getName());
    }
    for (ModuleSettings m : ext.getModules()) {
      task.getSettings()
          .add(
              new SettingsInput(
                  m.getName(),
                  m.getStatus().getOrNull(),
                  m.getRootPackage().getOrNull(),
                  List.copyOf(m.getTags().get())));
    }
    warnUnknown(root, found, ext.getModules().getNames(), "modules");
    for (String e : excludes.keySet()) {
      if (!excluded.contains(e)) {
        root.getLogger().warn("archmap: exclude '{}' matches no Java project", e);
      }
    }
  }

  /** A module pattern: {@code *} for any characters, everything else literally. */
  static Pattern glob(String pattern) {
    StringBuilder regex = new StringBuilder();
    for (String part : pattern.split("\\*", -1)) {
      if (!regex.isEmpty()) {
        regex.append(".*");
      }
      regex.append(Pattern.quote(part));
    }
    return Pattern.compile(regex.toString());
  }

  /** The project dependencies of a source set, by the configurations one declares them in. */
  private static List<ModuleInput.Declared> declared(Project p, SourceSet s, String id) {
    List<ModuleInput.Declared> out = new ArrayList<>();
    Set<String> seen = new LinkedHashSet<>();
    for (String name :
        List.of(
            s.getApiConfigurationName(),
            s.getImplementationConfigurationName(),
            s.getCompileOnlyApiConfigurationName(),
            s.getCompileOnlyConfigurationName(),
            s.getRuntimeOnlyConfigurationName())) {
      Configuration c = p.getConfigurations().findByName(name);
      if (c == null) {
        continue;
      }
      for (ProjectDependency d : c.getDependencies().withType(ProjectDependency.class)) {
        String to = d.getPath().replaceFirst("^:", "");
        if (!to.equals(id) && seen.add(to)) {
          out.add(new ModuleInput.Declared(to, name));
        }
      }
    }
    return out;
  }

  private static void warnUnknown(
      Project root, Set<String> found, Iterable<String> names, String where) {
    for (String n : names) {
      if (!found.contains(n)) {
        root.getLogger().warn("archmap: {} names '{}', which is no Java project", where, n);
      }
    }
  }

  private static boolean hasSources(JavaPluginExtension java, Set<String> sourceSets) {
    return java.getSourceSets().stream()
        .filter(s -> sourceSets.contains(s.getName()))
        .anyMatch(s -> s.getJava().getSrcDirs().stream().anyMatch(File::isDirectory));
  }

  /** The project path without the leading colon; empty for the root project. */
  private static String id(Project p) {
    return p.getPath().replaceFirst("^:", "");
  }

  private static List<String> paths(Set<File> files) {
    return files.stream().map(File::getAbsolutePath).sorted().toList();
  }
}
