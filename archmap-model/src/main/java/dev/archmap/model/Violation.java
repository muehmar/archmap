package dev.archmap.model;

import java.util.List;
import lombok.Builder;

/** An edge that breaks a rule. */
@Builder(toBuilder = true)
public record Violation(
    String rule, EdgeRef edge, ViolationStatus status, String note, List<Link> links) {
  public Violation {
    links = Lists.of(links);
  }
}
