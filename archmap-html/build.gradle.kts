plugins { id("archmap.java-publish") }

description = "The archmap page: the viewer with a model and overlays embedded, one standalone HTML file"

dependencies { api(project(":archmap-model")) }

// the viewer of the repository is the only source; the jar carries a copy
tasks.processResources {
    from(rootProject.file("viewer/archmap.html")) { into("io/github/muehmar/archmap/html/viewer") }
}
