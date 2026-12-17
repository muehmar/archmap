package io.github.muehmar.archmap.gradle;

import io.github.muehmar.archmap.generator.GitChangeOverlay;
import io.github.muehmar.archmap.html.HtmlPage;
import io.github.muehmar.archmap.model.ArchmapJson;
import io.github.muehmar.archmap.model.Model;
import io.github.muehmar.archmap.model.Overlay;
import java.nio.file.Path;
import java.util.List;
import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.InputFile;
import org.gradle.api.tasks.Optional;
import org.gradle.api.tasks.OutputFile;
import org.gradle.api.tasks.PathSensitive;
import org.gradle.api.tasks.PathSensitivity;
import org.gradle.api.tasks.TaskAction;
import org.gradle.api.tasks.options.Option;
import org.gradle.work.DisableCachingByDefault;

/**
 * The changes of the working tree against a git revision, mapped to the modules: {@code
 * build/archmap/change-overlay.json} and the page with it, {@code build/archmap/archmap-diff.html}.
 * Depends on the state of git, so it always runs.
 */
@DisableCachingByDefault(because = "depends on the state of the git working tree")
public abstract class ArchmapDiffTask extends DefaultTask {
  @SuppressWarnings("this-escape") // Gradle's managed types are built this way
  public ArchmapDiffTask() {
    doNotTrackState("depends on the state of the git working tree");
  }

  @Input
  @Optional
  @Option(option = "base", description = "The git revision to compare with, e.g. main.")
  public abstract Property<String> getBase();

  @Input
  public abstract Property<String> getRootDirectory();

  /**
   * Paths relative to the root directory whose changes are left out: the sources of the source sets
   * that are not mapped, e.g. {@code orders/src/test/}.
   */
  @Input
  public abstract ListProperty<String> getIgnoredPaths();

  @InputFile
  @PathSensitive(PathSensitivity.NONE)
  public abstract RegularFileProperty getModelFile();

  @OutputFile
  public abstract RegularFileProperty getOverlayFile();

  @OutputFile
  public abstract RegularFileProperty getHtmlFile();

  @TaskAction
  public void write() {
    if (!getBase().isPresent()) {
      throw new GradleException(
          "archmap: no base to compare with; set archmap { diff { base = 'main' } } or pass --base");
    }
    Model model = ArchmapJson.readModel(getModelFile().get().getAsFile().toPath());
    Overlay overlay =
        GitChangeOverlay.between(
            Path.of(getRootDirectory().get()),
            model,
            getBase().get(),
            null,
            20,
            getIgnoredPaths().get());
    ArchmapJson.write(overlay, getOverlayFile().get().getAsFile().toPath());
    HtmlPage.write(getHtmlFile().get().getAsFile().toPath(), model, List.of(overlay));
    getLogger().lifecycle("archmap: {}", getHtmlFile().get().getAsFile().toURI());
  }
}
