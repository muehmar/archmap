/**
 * The archmap generator: from compiled classes and their sources to a {@link
 * io.github.muehmar.archmap.model.Model}, and from there to a standalone page ({@link
 * io.github.muehmar.archmap.core.HtmlPage}).
 *
 * <p>{@link io.github.muehmar.archmap.core.ArchmapGenerator} takes the modules of a system ({@link
 * io.github.muehmar.archmap.core.ModuleSpec}): their classes and sources per scope and their root
 * package. It derives the nodes from the packages below the root, the observed dependencies from
 * the bytecode (ArchUnit), the descriptions from {@code package-info.java} and the metrics from the
 * sources; declared dependencies come from the caller, e.g. a build tool. {@link
 * io.github.muehmar.archmap.core.GitChangeOverlay} maps a {@code git diff} to the nodes of a model.
 *
 * <p>What is specific to a code base is configuration, not code: the root packages, the kinds of
 * the package levels ({@link io.github.muehmar.archmap.core.NodeKinds}), the groups and the
 * libraries.
 */
package io.github.muehmar.archmap.core;
