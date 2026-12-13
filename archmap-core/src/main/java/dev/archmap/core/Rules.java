package dev.archmap.core;

import dev.archmap.model.Edge;
import dev.archmap.model.EdgeRef;
import dev.archmap.model.Effect;
import dev.archmap.model.Node;
import dev.archmap.model.Origin;
import dev.archmap.model.Rule;
import dev.archmap.model.Selector;
import dev.archmap.model.Violation;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Evaluates rules over the edges of a model, as {@code doc/format.md} defines them. */
final class Rules {
  private final Map<String, Node> nodes;

  Rules(Map<String, Node> nodes) {
    this.nodes = nodes;
  }

  /** The violations of the rules by the edges that are not declared. */
  List<Violation> violations(List<Edge> edges, List<Rule> rules, List<KnownViolation> known) {
    List<Violation> out = new ArrayList<>();
    List<Rule> allows = rules.stream().filter(r -> r.effectOrDeny() == Effect.ALLOW).toList();
    for (Edge e : edges) {
      if (e.origin() == Origin.DECLARED) {
        continue;
      }
      for (Rule r : rules) {
        if (r.effectOrDeny() != Effect.DENY || !matches(r, e)) {
          continue;
        }
        if (allows.stream().anyMatch(a -> matches(a, e))) {
          continue;
        }
        var v =
            Violation.builder()
                .rule(r.id())
                .edge(new EdgeRef(e.from(), e.to(), e.kind(), e.origin(), e.scope()));
        known.stream()
            .filter(k -> k.matches(r.id(), e.from(), e.to()))
            .findFirst()
            .ifPresent(k -> v.status(k.status()).note(k.note()));
        out.add(v.build());
      }
    }
    return out;
  }

  boolean matches(Rule r, Edge e) {
    if (r.edgeKinds() != null && !r.edgeKinds().contains(e.kind())) {
      return false;
    }
    if (r.origins() != null && !r.origins().contains(e.origin())) {
      return false;
    }
    if (r.scopes() != null && !r.scopes().contains(e.scopeOrMain())) {
      return false;
    }
    if (!selects(r.from(), e.from()) || !selects(r.to(), e.to())) {
      return false;
    }
    if (r.relation() != null) {
      String a = nearest(e.from(), r.relation().kind());
      String b = nearest(e.to(), r.relation().kind());
      return (a != null && a.equals(b)) == r.relation().same();
    }
    return true;
  }

  private boolean selects(Selector s, String id) {
    if (s == null) {
      return true;
    }
    Node n = nodes.get(id);
    return (s.ids() == null || s.ids().stream().anyMatch(g -> Globs.matches(g, id)))
        && (s.kinds() == null || s.kinds().contains(n.kind()))
        && (s.tags() == null || s.tags().stream().anyMatch(n.tags()::contains));
  }

  private String nearest(String id, String kind) {
    for (String x = id; x != null && nodes.containsKey(x); x = nodes.get(x).parent()) {
      if (nodes.get(x).kind().equals(kind)) {
        return x;
      }
    }
    return null;
  }
}
