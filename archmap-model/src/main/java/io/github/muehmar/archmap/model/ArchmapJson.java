package io.github.muehmar.archmap.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import tools.jackson.core.util.DefaultIndenter;
import tools.jackson.core.util.DefaultPrettyPrinter;
import tools.jackson.core.util.Separators;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.MapperFeature;
import tools.jackson.databind.ObjectWriter;
import tools.jackson.databind.json.JsonMapper;

/**
 * Reads and writes models and overlays. Absent and empty properties are left out; unknown
 * properties are ignored when reading, as the format allows newer documents to add some.
 */
public final class ArchmapJson {
  private static final JsonMapper MAPPER =
      JsonMapper.builder()
          .changeDefaultPropertyInclusion(
              incl ->
                  incl.withValueInclusion(JsonInclude.Include.NON_EMPTY)
                      .withContentInclusion(JsonInclude.Include.NON_NULL))
          .disable(MapperFeature.SORT_PROPERTIES_ALPHABETICALLY)
          .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
          .build();

  /** Two spaces, a line per array element, {@code "key": value}. */
  private static final ObjectWriter PRETTY =
      MAPPER
          .writer()
          .with(
              new DefaultPrettyPrinter()
                  .withSeparators(
                      Separators.createDefaultInstance()
                          .withObjectNameValueSpacing(Separators.Spacing.AFTER)
                          .withObjectEmptySeparator("")
                          .withArrayEmptySeparator(""))
                  .withArrayIndenter(DefaultIndenter.SYSTEM_LINEFEED_INSTANCE));

  private ArchmapJson() {}

  public static Model readModel(String json) {
    return MAPPER.readValue(json, Model.class);
  }

  public static Model readModel(Path file) {
    return readModel(read(file));
  }

  public static Overlay readOverlay(String json) {
    return MAPPER.readValue(json, Overlay.class);
  }

  public static Overlay readOverlay(Path file) {
    return readOverlay(read(file));
  }

  public static JsonNode readTree(String json) {
    return MAPPER.readTree(json);
  }

  /** The document as indented JSON, ending with a line break. */
  public static String toJson(Object document) {
    return PRETTY.writeValueAsString(document) + "\n";
  }

  /** The document as JSON without white space, e.g. to embed it in a page. */
  public static String toCompactJson(Object document) {
    return MAPPER.writeValueAsString(document);
  }

  public static JsonNode toTree(Object document) {
    return MAPPER.valueToTree(document);
  }

  public static void write(Object document, Path file) {
    try {
      if (file.getParent() != null) {
        Files.createDirectories(file.getParent());
      }
      Files.writeString(file, toJson(document), StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  private static String read(Path file) {
    try {
      return Files.readString(file, StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
