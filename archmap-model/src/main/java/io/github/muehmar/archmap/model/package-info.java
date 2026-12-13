/**
 * The archmap format as Java records: the {@link io.github.muehmar.archmap.model.Model} of one
 * revision of a system and the {@link io.github.muehmar.archmap.model.Overlay} annotating it, their
 * JSON ({@link io.github.muehmar.archmap.model.ArchmapJson}) and their validation ({@link
 * io.github.muehmar.archmap.model.ArchmapValidator}).
 *
 * <p>The records mirror the JSON Schemas in {@code schema/} property by property; absent lists and
 * maps are empty, absent values {@code null}. The semantics are in {@code doc/format.md}.
 */
package io.github.muehmar.archmap.model;
