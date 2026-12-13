package io.github.muehmar.archmap.gradle;

import org.gradle.api.provider.Property;

/** The diff of {@code archmapDiff}: {@code diff { base = 'main' }}. */
public abstract class DiffSpec {
  /** The git revision to compare the working tree with; {@code --base} overrides it. */
  public abstract Property<String> getBase();
}
