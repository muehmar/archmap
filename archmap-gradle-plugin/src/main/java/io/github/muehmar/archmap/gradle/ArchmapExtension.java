package io.github.muehmar.archmap.gradle;

import java.util.Arrays;
import javax.inject.Inject;
import org.gradle.api.Action;
import org.gradle.api.NamedDomainObjectContainer;
import org.gradle.api.model.ObjectFactory;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.Property;

/** The {@code archmap { }} block of the root project. */
public abstract class ArchmapExtension {
  private final SystemSpec system;
  private final NamedDomainObjectContainer<GroupSpec> groups;
  private final NamedDomainObjectContainer<ModuleSettings> modules;
  private final DiffSpec diff;

  @Inject
  @SuppressWarnings("this-escape") // Gradle's managed types are built this way
  public ArchmapExtension(ObjectFactory objects) {
    system = objects.newInstance(SystemSpec.class);
    groups = objects.domainObjectContainer(GroupSpec.class);
    modules = objects.domainObjectContainer(ModuleSettings.class);
    diff = objects.newInstance(DiffSpec.class);
    getNodeKinds().convention("byDepth");
    getSourceSets().convention(java.util.List.of("main"));
    getDepth().convention(2);
    getEvidenceLimit().convention(50);
  }

  /**
   * The kinds of the package levels below a module's root: {@code byDepth} (component,
   * subcomponent) or {@code layered} (layer for model/application/infrastructure, then feature).
   */
  public abstract Property<String> getNodeKinds();

  /** How many package levels below a module's root become nodes. */
  public abstract Property<Integer> getDepth();

  /**
   * How many class pairs an observed dependency lists at most, with file and line; 0 for all.
   * Default 50. The others are only counted.
   */
  public abstract Property<Integer> getEvidenceLimit();

  /**
   * The source sets of the production code, in every module that has them: their classes are
   * analysed, their sources mapped, their project dependencies declared. Default {@code ['main']}.
   */
  public abstract ListProperty<String> getSourceSets();

  /**
   * Modules to leave out, by project path without the leading colon; {@code *} stands for any
   * characters: {@code examples:*}, {@code *-testfixtures}.
   */
  public abstract ListProperty<String> getExcludes();

  public void exclude(String... modules) {
    getExcludes().addAll(Arrays.asList(modules));
  }

  /**
   * Only classes in these packages are mapped; all if none are given. ArchUnit package patterns;
   * one without {@code ..} means the package and all below it: {@code com.acme}.
   */
  public abstract ListProperty<String> getBasePackages();

  public void basePackages(String... packages) {
    getBasePackages().addAll(Arrays.asList(packages));
  }

  /**
   * Classes in these packages are left out, in all modules: {@code ..generated..}, {@code
   * com.acme.legacy}. Patterns as in {@link #getBasePackages()}.
   */
  public abstract ListProperty<String> getExcludePackages();

  public void excludePackages(String... packages) {
    getExcludePackages().addAll(Arrays.asList(packages));
  }

  public SystemSpec getSystem() {
    return system;
  }

  public void system(Action<? super SystemSpec> action) {
    action.execute(system);
  }

  public NamedDomainObjectContainer<GroupSpec> getGroups() {
    return groups;
  }

  public void groups(Action<? super NamedDomainObjectContainer<GroupSpec>> action) {
    action.execute(groups);
  }

  public NamedDomainObjectContainer<ModuleSettings> getModules() {
    return modules;
  }

  public void modules(Action<? super NamedDomainObjectContainer<ModuleSettings>> action) {
    action.execute(modules);
  }

  public DiffSpec getDiff() {
    return diff;
  }

  public void diff(Action<? super DiffSpec> action) {
    action.execute(diff);
  }
}
