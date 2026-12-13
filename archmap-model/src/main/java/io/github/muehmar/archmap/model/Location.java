package io.github.muehmar.archmap.model;

/** A place in a source file; {@code line} may be null. */
public record Location(String path, Integer line) {}
