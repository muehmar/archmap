/**
 * The archmap generator: from compiled classes and their sources to a {@link
 * io.github.muehmar.archmap.model.Model}, and from a {@code git diff} to a change overlay.
 *
 * <p>{@link io.github.muehmar.archmap.generator.ArchmapGenerator} takes the modules of a system
 * ({@link io.github.muehmar.archmap.generator.ModuleSpec}): the classes and sources of their
 * production code and their root package. It derives the nodes from the packages below the root,
 * the observed dependencies from the bytecode (ArchUnit), the descriptions from {@code
 * package-info.java} and the metrics from the sources; declared dependencies come from the caller,
 * e.g. a build tool. {@link io.github.muehmar.archmap.generator.GitChangeOverlay} maps a {@code git
 * diff} to the nodes of a model.
 *
 * <p>What is specific to a code base is configuration, not code: the root packages, the kinds of
 * the package levels ({@link io.github.muehmar.archmap.generator.NodeKinds}), the groups and the
 * libraries. The page is rendered by archmap-html, which knows nothing of the generator.
 */
package io.github.muehmar.archmap.generator;
