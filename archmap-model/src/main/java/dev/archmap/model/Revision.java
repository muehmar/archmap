package dev.archmap.model;

/** A revision of the analysed code; every part may be null. */
public record Revision(String revision, String branch, String label) {}
