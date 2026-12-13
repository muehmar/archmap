package io.github.muehmar.archmap.model;

/** The model an overlay belongs to; {@code revision} may be null. */
public record ModelRef(String system, String revision) {}
