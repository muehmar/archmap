package io.github.muehmar.archmap.model;

import lombok.Builder;

/** Where a document comes from; every part may be null. */
@Builder(toBuilder = true)
public record Provenance(
    String repository, String revision, String branch, String generatedAt, String generator) {}
