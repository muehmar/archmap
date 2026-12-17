package io.github.muehmar.archmap.generator;

import io.github.muehmar.archmap.model.ChangeStatus;
import io.github.muehmar.archmap.model.EntryContent;
import io.github.muehmar.archmap.model.Item;
import io.github.muehmar.archmap.model.Model;
import io.github.muehmar.archmap.model.ModelRef;
import io.github.muehmar.archmap.model.Node;
import io.github.muehmar.archmap.model.NodeEntry;
import io.github.muehmar.archmap.model.Overlay;
import io.github.muehmar.archmap.model.Provenance;
import io.github.muehmar.archmap.model.Revision;
import io.github.muehmar.archmap.model.Source;
import io.github.muehmar.archmap.model.ValueDefinition;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * The change overlay of a {@code git diff}: the changed files mapped to the nodes of a model by
 * their sources (the most specific path wins), with the lines added and removed. Files below an
 * ignored path, e.g. the test sources of a module the model maps only the production code of, are
 * left out.
 */
public final class GitChangeOverlay {
  public static final String LINES_ADDED = "lines-added";
  public static final String LINES_REMOVED = "lines-removed";
  public static final String FILES = "files";

  private GitChangeOverlay() {}

  /**
   * @param repository the git working tree; the model's source paths are relative to it
   * @param base the revision compared against
   * @param head the newer revision; null compares with the working tree
   * @param maxItems how many files an entry lists at most
   */
  public static Overlay between(
      Path repository, Model model, String base, String head, int maxItems) {
    return between(repository, model, base, head, maxItems, List.of());
  }

  /**
   * @param ignoredPaths paths relative to the repository whose files are left out; a path ending
   *     with {@code /} is a directory, e.g. {@code orders/src/test/}
   */
  public static Overlay between(
      Path repository,
      Model model,
      String base,
      String head,
      int maxItems,
      List<String> ignoredPaths) {
    List<String> range = head == null ? List.of(base) : List.of(base, head);
    Map<String, String[]> statuses = new HashMap<>();
    for (String line : git(repository, "diff", "--name-status", "-M", range)) {
      String[] parts = line.split("\t");
      statuses.put(parts[parts.length - 1], parts);
    }
    List<String[]> prefixes = new ArrayList<>();
    for (Node n : model.nodes()) {
      for (Source s : n.sources()) {
        if (s.path() != null) {
          prefixes.add(new String[] {s.path(), n.id()});
        }
      }
    }
    prefixes.sort(Comparator.comparingInt((String[] p) -> p[0].length()).reversed());

    Map<String, List<Item>> byNode = new TreeMap<>();
    List<Item> unassigned = new ArrayList<>();
    for (String line : git(repository, "diff", "--numstat", "-M", range)) {
      String[] parts = line.split("\t", 3);
      String path = renamedPath(parts[2]);
      if (matches(path, ignoredPaths)) {
        continue;
      }
      String[] status = statuses.getOrDefault(path, new String[] {"M"});
      Item.ItemBuilder item =
          Item.builder()
              .label(path.substring(path.lastIndexOf('/') + 1))
              .path(path)
              .status(status(status[0]))
              .values(values(number(parts[0]), number(parts[1]), 1));
      if (status[0].startsWith("R") && status.length > 2) {
        item.previousPath(status[1]);
      }
      String node = nodeOf(path, prefixes);
      (node == null ? unassigned : byNode.computeIfAbsent(node, k -> new ArrayList<>()))
          .add(item.build());
    }

    List<NodeEntry> entries = new ArrayList<>();
    byNode.forEach(
        (node, items) ->
            entries.add(
                NodeEntry.builder()
                    .id(node)
                    .status(ChangeStatus.MODIFIED)
                    .values(total(items))
                    .items(items.subList(0, Math.min(maxItems, items.size())))
                    .itemsOmitted(items.size() > maxItems ? items.size() - maxItems : null)
                    .build()));
    Map<String, ValueDefinition> defs = new LinkedHashMap<>();
    defs.put(LINES_ADDED, ValueDefinition.builder().label("Lines added").unit("lines").build());
    defs.put(LINES_REMOVED, ValueDefinition.builder().label("Lines removed").unit("lines").build());
    defs.put(FILES, ValueDefinition.of("Files changed"));
    String label = shortRev(base) + ".." + (head == null ? "working tree" : shortRev(head));
    return Overlay.builder()
        .id("change")
        .kind(Overlay.CHANGE)
        .label(label)
        .summary("Changed files between " + label)
        .provenance(Provenance.builder().revision(head).generator("archmap-generator").build())
        .model(
            new ModelRef(
                model.system().id(),
                model.system().provenance() == null
                    ? null
                    : model.system().provenance().revision()))
        .base(new Revision(base, null, null))
        .values(defs)
        .nodes(entries)
        .unassigned(
            unassigned.isEmpty()
                ? null
                : EntryContent.builder()
                    .values(total(unassigned))
                    .items(unassigned.subList(0, Math.min(maxItems, unassigned.size())))
                    .itemsOmitted(
                        unassigned.size() > maxItems ? unassigned.size() - maxItems : null)
                    .build())
        .build();
  }

  private static boolean matches(String path, List<String> paths) {
    return paths.stream().anyMatch(p -> p.endsWith("/") ? path.startsWith(p) : path.equals(p));
  }

  private static String nodeOf(String path, List<String[]> prefixes) {
    for (String[] p : prefixes) {
      if (p[0].endsWith("/") ? path.startsWith(p[0]) : path.equals(p[0])) {
        return p[1];
      }
    }
    return null;
  }

  /** {@code dir/{old => new}/File} or {@code old => new}, as {@code --numstat} writes renames. */
  static String renamedPath(String path) {
    if (!path.contains(" => ")) {
      return path;
    }
    int open = path.indexOf('{');
    int close = path.indexOf('}');
    if (open >= 0 && close > open) {
      String newPart = path.substring(open + 1, close).split(" => ", -1)[1];
      return (path.substring(0, open) + newPart + path.substring(close + 1)).replace("//", "/");
    }
    return path.split(" => ")[1];
  }

  private static ChangeStatus status(String code) {
    return switch (code.charAt(0)) {
      case 'A' -> ChangeStatus.ADDED;
      case 'D' -> ChangeStatus.REMOVED;
      case 'R' -> ChangeStatus.RENAMED;
      default -> ChangeStatus.MODIFIED;
    };
  }

  private static Map<String, Number> values(int added, int removed, int files) {
    Map<String, Number> v = new LinkedHashMap<>();
    v.put(LINES_ADDED, added);
    v.put(LINES_REMOVED, removed);
    v.put(FILES, files);
    return v;
  }

  private static Map<String, Number> total(List<Item> items) {
    int a = 0;
    int r = 0;
    for (Item i : items) {
      a += i.values().get(LINES_ADDED).intValue();
      r += i.values().get(LINES_REMOVED).intValue();
    }
    return values(a, r, items.size());
  }

  private static int number(String s) {
    return s.equals("-") ? 0 : Integer.parseInt(s);
  }

  private static String shortRev(String rev) {
    return rev.length() > 8 && rev.matches("[0-9a-f]+") ? rev.substring(0, 8) : rev;
  }

  private static List<String> git(
      Path repository, String command, String option1, String option2, List<String> range) {
    // --relative: paths relative to the repository directory given, as the model's sources are,
    // also when it is a subdirectory of the git working tree
    List<String> cmd =
        new ArrayList<>(
            List.of("git", "-C", repository.toString(), command, "--relative", option1, option2));
    cmd.addAll(range);
    try {
      Process p = new ProcessBuilder(cmd).redirectErrorStream(false).start();
      String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
      String err = new String(p.getErrorStream().readAllBytes(), StandardCharsets.UTF_8);
      if (p.waitFor() != 0) {
        throw new IllegalStateException(String.join(" ", cmd) + ": " + err.strip());
      }
      return out.lines().filter(l -> !l.isBlank()).toList();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException(e);
    }
  }
}
