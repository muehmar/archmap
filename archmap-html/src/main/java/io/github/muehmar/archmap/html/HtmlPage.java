package io.github.muehmar.archmap.html;

import io.github.muehmar.archmap.model.ArchmapJson;
import io.github.muehmar.archmap.model.Model;
import io.github.muehmar.archmap.model.Overlay;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The standalone page: the viewer with a model and overlays embedded, one file without dependencies
 * that works offline and in an iframe.
 */
public final class HtmlPage {
  private static final String MARKER = "<!--ARCHMAP-DATA-->";

  private HtmlPage() {}

  public static String render(Model model, List<Overlay> overlays) {
    String template = template();
    if (template.indexOf(MARKER) < 0 || template.indexOf(MARKER) != template.lastIndexOf(MARKER)) {
      throw new IllegalStateException("the viewer needs exactly one data marker");
    }
    List<String> blocks = new ArrayList<>();
    blocks.add(block("id=\"archmap-model\"", model));
    for (Overlay o : overlays) {
      blocks.add(block("class=\"archmap-overlay\"", o));
    }
    return template.replace(MARKER, String.join("\n", blocks));
  }

  /**
   * Writes a page from the command line, e.g. for a model of a generator in another language:
   * {@code java -cp archmap-html.jar:… io.github.muehmar.archmap.html.HtmlPage OUT_HTML MODEL_JSON
   * [OVERLAY_JSON…]}.
   */
  public static void main(String[] args) {
    if (args.length < 2) {
      System.err.println("usage: HtmlPage OUT_HTML MODEL_JSON [OVERLAY_JSON...]");
      System.exit(2);
    }
    Model model = ArchmapJson.readModel(Path.of(args[1]));
    List<Overlay> overlays =
        Arrays.stream(args, 2, args.length).map(a -> ArchmapJson.readOverlay(Path.of(a))).toList();
    write(Path.of(args[0]), model, overlays);
  }

  public static void write(Path file, Model model, List<Overlay> overlays) {
    try {
      if (file.getParent() != null) {
        Files.createDirectories(file.getParent());
      }
      Files.writeString(file, render(model, overlays), StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  /** A JSON script element; {@code </} is escaped so only its own end tag closes it. */
  private static String block(String attribute, Object document) {
    String json = ArchmapJson.toCompactJson(document).replace("</", "<\\/");
    return "<script type=\"application/json\" " + attribute + ">" + json + "</script>";
  }

  private static String template() {
    try (InputStream in = HtmlPage.class.getResourceAsStream("viewer/archmap.html")) {
      if (in == null) {
        throw new IllegalStateException("viewer missing from the jar");
      }
      return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
