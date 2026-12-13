plugins { id("archmap.java-publish") }

description = "The archmap page: the viewer with a model and overlays embedded, one standalone HTML file"

dependencies { api(project(":archmap-model")) }

// the viewer of the repository is the only source; the jar carries a copy
tasks.processResources {
    from(rootProject.file("viewer/archmap.html")) { into("io/github/muehmar/archmap/html/viewer") }
}

// the page of the Harbor example, for the website (see .github/workflows/gradle.yml)
val harborPage by tasks.registering(JavaExec::class) {
    group = "site"
    description = "Writes the page of the Harbor example to build/site/harbor.html."
    val harbor = rootProject.layout.projectDirectory.dir("examples/harbor")
    val page = rootProject.layout.buildDirectory.file("site/harbor.html")
    inputs.files(harbor.file("model.json"), harbor.file("change-overlay.json"))
    outputs.file(page)
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass = "io.github.muehmar.archmap.html.HtmlPage"
    args(
        page.get().asFile.absolutePath,
        harbor.file("model.json").asFile.absolutePath,
        harbor.file("change-overlay.json").asFile.absolutePath,
    )
}
