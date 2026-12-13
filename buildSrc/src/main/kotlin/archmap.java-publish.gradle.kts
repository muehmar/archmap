// Publishing to Maven Central (Central Portal), signed, like the other io.github.muehmar libraries.
plugins {
    id("archmap.java-library")
    id("com.vanniktech.maven.publish")
}

mavenPublishing {
    coordinates("io.github.muehmar", project.name, project.version.toString())

    pom {
        name = project.name
        description = project.description
        url = "https://github.com/muehmar/archmap"
        licenses {
            license {
                name = "MIT License"
                url = "https://github.com/muehmar/archmap/blob/main/LICENSE"
            }
        }
        developers {
            developer {
                id = "muehmar"
                name = "Martin Mühlemann"
                email = "poelsi@gmail.com"
            }
        }
        scm {
            connection = "scm:git:git://github.com/muehmar/archmap.git"
            developerConnection = "scm:git:ssh://github.com/muehmar/archmap.git"
            url = "https://github.com/muehmar/archmap.git"
        }
    }

    publishToMavenCentral(automaticRelease = true)
    signAllPublications()
}

tasks.named("publishToMavenCentral") {
    doFirst {
        if (version.toString().endsWith("-SNAPSHOT")) {
            throw GradleException("SNAPSHOT publishing is not supported. Central Portal only accepts release versions.")
        }
    }
}
