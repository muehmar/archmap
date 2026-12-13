plugins { id("archmap.java-publish") }

description = "The archmap generator: structure, dependencies with ArchUnit, change overlay, HTML page"

// a small made-up system the tests generate a model of
val sample: SourceSet by sourceSets.creating
val sampleTest: SourceSet by sourceSets.creating { compileClasspath += sample.output }

dependencies {
    api(project(":archmap-model"))
    implementation(libs.archunit)
}

tasks.processResources {
    from(rootProject.file("viewer/archmap.html")) { into("io/github/muehmar/archmap/core/viewer") }
}

tasks.test {
    dependsOn(sample.classesTaskName, sampleTest.classesTaskName)
    systemProperty("archmap.sample.classes", sample.output.classesDirs.asPath)
    systemProperty("archmap.sample.testClasses", sampleTest.output.classesDirs.asPath)
    systemProperty("archmap.sample.sources", file("src/sample/java").absolutePath)
    systemProperty("archmap.sample.testSources", file("src/sampleTest/java").absolutePath)
}
