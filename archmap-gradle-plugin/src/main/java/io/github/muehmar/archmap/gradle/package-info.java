/**
 * The Gradle plugin of archmap. Applied to the root project, it reads the Java projects of the
 * build as modules (their source sets as scopes, their project dependencies as declared
 * dependencies) and generates the model and the page with archmap-generator.
 *
 * <p>Configured in {@code archmap { }} ({@link io.github.muehmar.archmap.gradle.ArchmapExtension}):
 * the system, the groups with their modules, per module a status and tags, the modules to leave
 * out, the base of the diff. Tasks: {@code archmapModel}, {@code archmapHtml}, {@code archmapDiff}.
 */
package io.github.muehmar.archmap.gradle;
