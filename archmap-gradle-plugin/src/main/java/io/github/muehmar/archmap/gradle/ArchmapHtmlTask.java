package io.github.muehmar.archmap.gradle;

import io.github.muehmar.archmap.core.HtmlPage;
import io.github.muehmar.archmap.model.ArchmapJson;
import java.util.List;
import org.gradle.api.DefaultTask;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.tasks.CacheableTask;
import org.gradle.api.tasks.InputFile;
import org.gradle.api.tasks.OutputFile;
import org.gradle.api.tasks.PathSensitive;
import org.gradle.api.tasks.PathSensitivity;
import org.gradle.api.tasks.TaskAction;

/** Writes the page with the model: {@code build/archmap/archmap.html}. */
@CacheableTask
public abstract class ArchmapHtmlTask extends DefaultTask {
  @InputFile
  @PathSensitive(PathSensitivity.NONE)
  public abstract RegularFileProperty getModelFile();

  @OutputFile
  public abstract RegularFileProperty getHtmlFile();

  @TaskAction
  public void write() {
    var model = ArchmapJson.readModel(getModelFile().get().getAsFile().toPath());
    HtmlPage.write(getHtmlFile().get().getAsFile().toPath(), model, List.of());
    getLogger().lifecycle("archmap: {}", getHtmlFile().get().getAsFile().toURI());
  }
}
