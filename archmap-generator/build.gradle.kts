plugins { id("archmap.java-publish") }

description = "The archmap generator: the model of a system from its classes and sources (ArchUnit), the change overlay from git"

// a small made-up system the tests generate a model of
val sample: SourceSet = sourceSets.create("sample")
val sampleTest: SourceSet = sourceSets.create("sampleTest") { compileClasspath += sample.output }

dependencies {
    api(project(":archmap-model"))
    implementation(libs.archunit)
}

tasks.test {
    dependsOn(sample.classesTaskName, sampleTest.classesTaskName)
    systemProperty("archmap.sample.classes", sample.output.classesDirs.asPath)
    systemProperty("archmap.sample.testClasses", sampleTest.output.classesDirs.asPath)
    systemProperty("archmap.sample.sources", file("src/sample/java").absolutePath)
    systemProperty("archmap.sample.testSources", file("src/sampleTest/java").absolutePath)
}
