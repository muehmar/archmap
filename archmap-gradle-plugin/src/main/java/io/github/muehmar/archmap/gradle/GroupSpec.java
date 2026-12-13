package io.github.muehmar.archmap.gradle;

import java.util.Arrays;
import javax.inject.Inject;
import org.gradle.api.Named;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.Property;

/**
 * A group of modules, drawn as one band: {@code domain { label = 'Domain'; tier = 40; modules
 * 'orders', 'catalog' }}.
 */
public abstract class GroupSpec implements Named {
  private final String name;

  @Inject
  public GroupSpec(String name) {
    this.name = name;
  }

  @Override
  public String getName() {
    return name;
  }

  /** Defaults to the name. */
  public abstract Property<String> getLabel();

  /** Groups of a higher tier are drawn above those of a lower one. */
  public abstract Property<Integer> getTier();

  public abstract Property<String> getSummary();

  /** The modules of the group, by project path without the leading colon. */
  public abstract ListProperty<String> getModules();

  public void modules(String... modules) {
    getModules().addAll(Arrays.asList(modules));
  }
}
