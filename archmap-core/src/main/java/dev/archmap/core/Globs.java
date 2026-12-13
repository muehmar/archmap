package dev.archmap.core;

import java.util.List;
import java.util.regex.Pattern;

/** Globs over node ids: {@code *} matches one segment, {@code **} any number of segments. */
public final class Globs {
  private Globs() {}

  public static boolean matches(String pattern, String id) {
    return matches(List.of(pattern.split("/")), List.of(id.split("/")));
  }

  private static boolean matches(List<String> pattern, List<String> id) {
    if (pattern.isEmpty()) {
      return id.isEmpty();
    }
    if (pattern.get(0).equals("**")) {
      for (int k = 0; k <= id.size(); k++) {
        if (matches(pattern.subList(1, pattern.size()), id.subList(k, id.size()))) {
          return true;
        }
      }
      return false;
    }
    return !id.isEmpty()
        && segment(pattern.get(0), id.get(0))
        && matches(pattern.subList(1, pattern.size()), id.subList(1, id.size()));
  }

  /** Within a segment {@code *} matches any characters. */
  private static boolean segment(String pattern, String segment) {
    if (pattern.indexOf('*') < 0) {
      return pattern.equals(segment);
    }
    StringBuilder regex = new StringBuilder();
    for (String part : pattern.split("\\*", -1)) {
      if (!regex.isEmpty()) {
        regex.append(".*");
      }
      regex.append(Pattern.quote(part));
    }
    return segment.matches(regex.toString());
  }
}
