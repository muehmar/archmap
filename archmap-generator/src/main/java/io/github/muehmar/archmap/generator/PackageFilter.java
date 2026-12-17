package io.github.muehmar.archmap.generator;

import com.tngtech.archunit.core.domain.PackageMatcher;
import java.util.List;

/**
 * Which packages are mapped: those in one of the base packages (all if there are none) and in none
 * of the excluded ones.
 *
 * <p>The patterns are ArchUnit's package patterns, e.g. {@code ..generated..} or {@code
 * com.acme.(*).internal..}. A pattern without {@code ..} means the package and all below it: {@code
 * com.acme} is {@code com.acme..}.
 */
final class PackageFilter {
  private final List<PackageMatcher> base;
  private final List<PackageMatcher> excluded;

  PackageFilter(List<String> basePackages, List<String> excludedPackages) {
    base = basePackages.stream().map(PackageFilter::matcher).toList();
    excluded = excludedPackages.stream().map(PackageFilter::matcher).toList();
  }

  boolean includes(String packageName) {
    return (base.isEmpty() || base.stream().anyMatch(m -> m.matches(packageName)))
        && excluded.stream().noneMatch(m -> m.matches(packageName));
  }

  private static PackageMatcher matcher(String pattern) {
    String p = pattern.strip();
    try {
      return PackageMatcher.of(p.contains("..") ? p : p + "..");
    } catch (IllegalArgumentException e) {
      throw new IllegalArgumentException("not a package pattern: '" + pattern + "'", e);
    }
  }
}
