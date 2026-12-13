package io.github.muehmar.archmap.model;

/**
 * One cause of an edge, e.g. a class using another.
 *
 * @param detail how it is used, e.g. {@code calls method}; may be null
 * @param location where; may be null
 */
public record Evidence(String from, String to, String detail, Location location) {}
