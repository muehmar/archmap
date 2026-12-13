package dev.archmap.model;

/** A place in a source file; {@code line} may be null. */
public record Location(String path, Integer line) {}
