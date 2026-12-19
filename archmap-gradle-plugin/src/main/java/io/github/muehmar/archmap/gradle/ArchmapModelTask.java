package io.github.muehmar.archmap.gradle;

import io.github.muehmar.archmap.generator.ArchmapGenerator;
import io.github.muehmar.archmap.generator.DeclaredDependency;
import io.github.muehmar.archmap.generator.ModuleSpec;
import io.github.muehmar.archmap.generator.NodeKinds;
import io.github.muehmar.archmap.model.ArchmapJson;
import io.github.muehmar.archmap.model.Group;
import io.github.muehmar.archmap.model.Model;
import io.github.muehmar.archmap.model.NodeStatus;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.file.ConfigurableFileCollection;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.CacheableTask;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.InputFiles;
import org.gradle.api.tasks.Optional;
import org.gradle.api.tasks.OutputFile;
import org.gradle.api.tasks.PathSensitive;
import org.gradle.api.tasks.PathSensitivity;
import org.gradle.api.tasks.TaskAction;

/** Generates the model of the build: {@code build/archmap/model.json}. */
@CacheableTask
public abstract class ArchmapModelTask extends DefaultTask {
  /** The directory the paths in the model are relative to: the root project's. */
  @Input
  public abstract Property<String> getRootDirectory();

  @Input
  public abstract Property<String> getSystemId();

  @Input
  public abstract Property<String> getSystemName();

  @Input
  @Optional
  public abstract Property<String> getSystemSummary();

  @Input
  public abstract Property<String> getNodeKinds();

  @Input
  public abstract Property<Integer> getDepth();

  @Input
  public abstract Property<Integer> getEvidenceLimit();

  @Input
  public abstract ListProperty<String> getBasePackages();

  @Input
  public abstract ListProperty<String> getExcludePackages();

  @Input
  public abstract ListProperty<ModuleInput> getModules();

  @Input
  public abstract ListProperty<GroupInput> getGroups();

  @Input
  public abstract ListProperty<SettingsInput> getSettings();

  /** The class directories of all modules; they make the compile tasks run first. */
  @InputFiles
  @PathSensitive(PathSensitivity.RELATIVE)
  public abstract ConfigurableFileCollection getClassFiles();

  /** The source directories, for {@code package-info.java} and the lines. */
  @InputFiles
  @PathSensitive(PathSensitivity.RELATIVE)
  public abstract ConfigurableFileCollection getSourceFiles();

  @OutputFile
  public abstract RegularFileProperty getModelFile();

  @TaskAction
  public void generate() {
    Map<String, String> groupOf = new HashMap<>();
    for (GroupInput g : getGroups().get()) {
      g.modules().forEach(m -> groupOf.putIfAbsent(m, g.id()));
    }
    Map<String, SettingsInput> settings =
        getSettings().get().stream().collect(Collectors.toMap(SettingsInput::id, s -> s));
    Set<String> ids = getModules().get().stream().map(ModuleInput::id).collect(Collectors.toSet());

    var generator =
        ArchmapGenerator.builder()
            .systemId(getSystemId().get())
            .systemName(getSystemName().get())
            .summary(getSystemSummary().getOrNull())
            .repository(Path.of(getRootDirectory().get()))
            .nodeKinds(nodeKinds(getNodeKinds().get()))
            .depth(getDepth().get())
            .evidenceLimit(getEvidenceLimit().get())
            .basePackages(getBasePackages().get())
            .excludedPackages(getExcludePackages().get());
    for (GroupInput g : getGroups().get()) {
      generator.group(
          Group.builder().id(g.id()).label(g.label()).tier(g.tier()).summary(g.summary()).build());
    }
    for (ModuleInput m : getModules().get()) {
      SettingsInput s = settings.get(m.id());
      var spec =
          ModuleSpec.builder()
              .id(m.id())
              .group(groupOf.get(m.id()))
              .directory(Path.of(m.directory()))
              .status(s == null ? null : status(s.status()))
              .rootPackage(s == null ? null : s.rootPackage())
              .tags(s == null ? List.of() : s.tags());
      m.classes().forEach(d -> spec.classDirectory(Path.of(d)));
      m.sources().forEach(d -> spec.sourceDirectory(Path.of(d)));
      generator.module(spec.build());
      for (ModuleInput.Declared d : m.declared()) {
        if (ids.contains(d.to())) {
          generator.declaredDependency(
              new DeclaredDependency(m.id(), d.to(), Map.of("configuration", d.configuration())));
        }
      }
    }
    Model model;
    try {
      model = generator.build().generate();
    } catch (IllegalArgumentException e) {
      throw new GradleException("archmap: " + e.getMessage(), e);
    }
    ArchmapJson.write(model, getModelFile().get().getAsFile().toPath());
  }

  private static NodeKinds nodeKinds(String name) {
    return switch (name) {
      case "byDepth" -> NodeKinds.byDepth();
      case "layered" -> NodeKinds.layered();
      default ->
          throw new GradleException(
              "archmap: nodeKinds must be 'byDepth' or 'layered', not '" + name + "'");
    };
  }

  private static NodeStatus status(String status) {
    if (status == null) {
      return null;
    }
    try {
      return NodeStatus.valueOf(status.toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException e) {
      throw new GradleException(
          "archmap: status must be active, legacy, deprecated or planned, not '" + status + "'");
    }
  }
}
