package io.github.muehmar.archmap.model;

import java.util.List;
import lombok.Builder;

/**
 * A group of sibling nodes, drawn as one band.
 *
 * @param tier groups of a higher tier are drawn above those of a lower one; may be null
 */
@Builder(toBuilder = true)
public record Group(
    String id, String label, String summary, String description, Integer tier, List<Link> links) {
  public Group {
    links = Lists.of(links);
  }
}
