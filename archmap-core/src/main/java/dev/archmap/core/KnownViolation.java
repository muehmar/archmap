package dev.archmap.core;

import dev.archmap.model.ViolationStatus;

/**
 * Marks the violations of a rule between nodes as known or accepted.
 *
 * @param from glob over the id of the edge's source, see {@link Globs}
 * @param to glob over the id of the edge's target
 */
public record KnownViolation(
    String rule, String from, String to, ViolationStatus status, String note) {
  boolean matches(String ruleId, String fromId, String toId) {
    return rule.equals(ruleId) && Globs.matches(from, fromId) && Globs.matches(to, toId);
  }
}
