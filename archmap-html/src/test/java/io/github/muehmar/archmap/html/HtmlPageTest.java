package io.github.muehmar.archmap.html;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.muehmar.archmap.model.Kind;
import io.github.muehmar.archmap.model.Kinds;
import io.github.muehmar.archmap.model.Model;
import io.github.muehmar.archmap.model.Node;
import io.github.muehmar.archmap.model.Overlay;
import io.github.muehmar.archmap.model.SystemInfo;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class HtmlPageTest {
  private final Model model =
      Model.builder()
          .system(
              SystemInfo.builder()
                  .id("shop")
                  .name("Shop")
                  .summary("Uses </script> in text")
                  .build())
          .kinds(new Kinds(Map.of("module", Kind.of("Module")), Map.of()))
          .nodes(List.of(Node.builder().id("orders").kind("module").name("orders").build()))
          .build();

  @Test
  void embedsTheModel() {
    String page = HtmlPage.render(model, List.of());

    assertThat(page)
        .doesNotContain("<!--ARCHMAP-DATA-->")
        .contains(
            "<script type=\"application/json\" id=\"archmap-model\">{\"format\":\"archmap-model/1\"")
        .doesNotContain("class=\"archmap-overlay\"");
  }

  @Test
  void onlyItsOwnEndTagClosesTheData() {
    String page = HtmlPage.render(model, List.of());
    int start = page.indexOf("id=\"archmap-model\">");
    String data = page.substring(start, page.indexOf("</script>", start));

    assertThat(data).doesNotContain("</").contains("<\\/script>");
  }

  @Test
  void writesThePageFromTheCommandLine(@org.junit.jupiter.api.io.TempDir java.nio.file.Path dir)
      throws Exception {
    var modelFile = dir.resolve("model.json");
    io.github.muehmar.archmap.model.ArchmapJson.write(model, modelFile);

    HtmlPage.main(new String[] {dir.resolve("page.html").toString(), modelFile.toString()});

    assertThat(java.nio.file.Files.readString(dir.resolve("page.html")))
        .contains("id=\"archmap-model\"");
  }

  @Test
  void embedsTheOverlays() {
    Overlay overlay = Overlay.builder().id("change").kind("change").label("main..HEAD").build();

    assertThat(HtmlPage.render(model, List.of(overlay)))
        .contains("<script type=\"application/json\" class=\"archmap-overlay\">");
  }
}
