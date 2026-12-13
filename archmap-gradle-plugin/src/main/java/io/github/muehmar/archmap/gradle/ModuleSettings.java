package io.github.muehmar.archmap.gradle;

import java.util.Arrays;
import javax.inject.Inject;
import org.gradle.api.Named;
import org.gradle.api.provider.Property;
import org.gradle.api.provider.SetProperty;

/**
 * Settings of one module, named by its project path without the leading colon: {@code 'app:core' {
 * status = 'legacy'; tags 'db' }}.
 */
public abstract class ModuleSettings implements Named {
  private final String name;

  @Inject
  public ModuleSettings(String name) {
    this.name = name;
  }

  @Override
  public String getName() {
    return name;
  }

  /** {@code active} (default), {@code legacy}, {@code deprecated} or {@code planned}. */
  public abstract Property<String> getStatus();

  /** Free labels, shown as badges. */
  public abstract SetProperty<String> getTags();

  public void tags(String... tags) {
    getTags().addAll(Arrays.asList(tags));
  }
}
