plugins {
    id("archmap.java-library")
    `java-gradle-plugin`
    id("com.gradle.plugin-publish") version "2.2.1"
}

description = "Gradle plugin of archmap: the module map of a multi-project build as a standalone page"

dependencies {
    implementation(project(":archmap-generator"))
    implementation(project(":archmap-html"))
}

gradlePlugin {
    website = "https://github.com/muehmar/archmap"
    vcsUrl = "https://github.com/muehmar/archmap.git"
    plugins {
        create("archmap") {
            id = "io.github.muehmar.archmap"
            displayName = "archmap"
            description = "An interactive map of the modules of a build: their components, dependencies and changes."
            implementationClass = "io.github.muehmar.archmap.gradle.ArchmapPlugin"
            tags = listOf("architecture", "modules", "dependencies", "visualization", "archunit")
        }
    }
}
