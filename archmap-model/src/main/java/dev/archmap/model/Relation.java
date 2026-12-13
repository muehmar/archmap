package dev.archmap.model;

/**
 * Restricts a rule to edges whose ends have the same, or different, nearest ancestor-or-self of a
 * kind.
 */
public record Relation(String kind, boolean same) {}
