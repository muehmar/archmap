/**
 * The archmap generator: from compiled classes and their sources to a {@link
 * dev.archmap.model.Model}, and from there to a standalone page ({@link
 * dev.archmap.core.HtmlPage}).
 *
 * <p>{@link dev.archmap.core.ArchmapGenerator} takes the modules of a system ({@link
 * dev.archmap.core.ModuleSpec}): their classes and sources per scope and their root package. It
 * derives the nodes from the packages below the root, the observed dependencies from the bytecode
 * (ArchUnit), the descriptions from {@code package-info.java} and the metrics from the sources;
 * declared dependencies come from the caller, e.g. a build tool. It then evaluates the rules and
 * writes the violations. {@link dev.archmap.core.GitChangeOverlay} maps a {@code git diff} to the
 * nodes of a model.
 *
 * <p>What is specific to a code base is configuration, not code: the root packages, the kinds of
 * the package levels ({@link dev.archmap.core.NodeKinds}), the groups, the libraries and the rules.
 */
package dev.archmap.core;
