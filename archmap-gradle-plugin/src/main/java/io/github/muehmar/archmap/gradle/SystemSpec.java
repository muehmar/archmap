package io.github.muehmar.archmap.gradle;

import org.gradle.api.provider.Property;

/** The system the map shows: {@code system { id = 'shop'; name = 'Shop' }}. */
public abstract class SystemSpec {
  /** Defaults to the name of the root project. */
  public abstract Property<String> getId();

  /** Defaults to the id. */
  public abstract Property<String> getName();

  public abstract Property<String> getSummary();
}
