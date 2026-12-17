package io.github.muehmar.archmap.generator;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class PackageFilterTest {
  @Test
  void withoutPatternsEverythingIsIncluded() {
    assertThat(new PackageFilter(List.of(), List.of()).includes("any.thing")).isTrue();
  }

  @Test
  void aPlainPackageIncludesItsSubpackages() {
    PackageFilter f = new PackageFilter(List.of("com.acme"), List.of());

    assertThat(f.includes("com.acme")).isTrue();
    assertThat(f.includes("com.acme.orders.model")).isTrue();
    assertThat(f.includes("com.acmex")).isFalse();
    assertThat(f.includes("org.other")).isFalse();
  }

  @Test
  void excludesWinOverBasePackages() {
    PackageFilter f =
        new PackageFilter(
            List.of("com.acme", "org.acme"), List.of("..generated..", "com.acme.legacy"));

    assertThat(f.includes("org.acme.orders")).isTrue();
    assertThat(f.includes("com.acme.orders.generated")).isFalse();
    assertThat(f.includes("com.acme.generated.dto")).isFalse();
    assertThat(f.includes("com.acme.legacy.internal")).isFalse();
    assertThat(f.includes("com.acme.legacyx")).isTrue();
  }
}
