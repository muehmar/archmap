package io.github.muehmar.archmap.generator;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The comment of a {@code package-info.java} as Markdown. */
final class Javadocs {
  private static final Pattern COMMENT = Pattern.compile("/\\*\\*(.*?)\\*/", Pattern.DOTALL);
  private static final Pattern INLINE_TAG =
      Pattern.compile("\\{@(?:code|link|linkplain|literal)\\s+([^{}]*(?:\\{[^{}]*}[^{}]*)*)}");
  private static final Pattern SENTENCE = Pattern.compile("(.+?\\.)(\\s|$)", Pattern.DOTALL);

  private Javadocs() {}

  /** The first comment of the source as Markdown, or null. */
  static String markdown(String source) {
    Matcher m = COMMENT.matcher(source);
    if (!m.find()) {
      return null;
    }
    String body =
        String.join("\n", m.group(1).lines().map(l -> l.replaceFirst("^\\s*\\* ?", "")).toList());
    body =
        INLINE_TAG.matcher(body).replaceAll(r -> Matcher.quoteReplacement("`" + r.group(1) + "`"));
    body = body.replaceAll("(?s)<h\\d>(.*?)</h\\d>", "\n### $1\n");
    body = body.replaceAll("<li>", "\n- ");
    body = body.replaceAll("</?(ul|ol|li)>", "\n");
    body = body.replaceAll("<p>", "\n\n");
    body = body.replaceAll("</?(b|strong)>", "**");
    body = body.replaceAll("</?(i|em)>", "*");
    body = body.replaceAll("<[^>]+>", "");
    body =
        body.replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&");
    return blocks(body);
  }

  /** Joins the wrapped lines of paragraphs and list items; blocks separated by a blank line. */
  private static String blocks(String body) {
    List<String> blocks = new ArrayList<>();
    List<String> current = new ArrayList<>();
    for (String line : body.split("\n")) {
      String s = line.strip();
      boolean heading = s.startsWith("### ");
      boolean item = s.startsWith("- ");
      if (s.isEmpty() || heading || item) {
        if (!current.isEmpty()) {
          blocks.add(String.join(" ", current));
          current.clear();
        }
        if (heading) {
          blocks.add(s);
        } else if (item) {
          current.add(s);
        }
        continue;
      }
      current.add(s);
    }
    if (!current.isEmpty()) {
      blocks.add(String.join(" ", current));
    }
    StringBuilder out = new StringBuilder();
    String previous = null;
    for (String b : blocks) {
      if (previous != null) {
        out.append(b.startsWith("- ") && previous.startsWith("- ") ? "\n" : "\n\n");
      }
      out.append(b);
      previous = b;
    }
    String result = out.toString().strip();
    return result.isEmpty() ? null : result;
  }

  /** The first sentence of the first paragraph, without code marks. */
  static String firstSentence(String markdown) {
    String first = markdown.split("\n\n")[0];
    Matcher m = SENTENCE.matcher(first);
    return (m.lookingAt() ? m.group(1) : first).replace("`", "");
  }
}
