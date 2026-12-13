// Convention of every archmap library: Java 21, formatting, JUnit and AssertJ, Lombok for the builders.
// The version is in gradle.properties.
plugins {
    `java-library`
    id("com.diffplug.spotless")
}

group = "io.github.muehmar"

val libs = the<VersionCatalogsExtension>().named("libs")

java { toolchain { languageVersion = JavaLanguageVersion.of(21) } }

repositories { mavenCentral() }

dependencies {
    compileOnly(libs.findLibrary("lombok").get())
    annotationProcessor(libs.findLibrary("lombok").get())
    testImplementation(platform(libs.findLibrary("junit-bom").get()))
    testImplementation(libs.findLibrary("junit-jupiter").get())
    testImplementation(libs.findLibrary("assertj").get())
    testRuntimeOnly(libs.findLibrary("junit-launcher").get())
}

tasks.withType<JavaCompile>().configureEach { options.compilerArgs.addAll(listOf("-Xlint:all,-processing,-cast", "-parameters")) }

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    systemProperty("archmap.repository", rootDir.absolutePath)
}

spotless {
    java {
        target("src/*/java/**/*.java")
        googleJavaFormat("1.36.1")
    }
}

tasks.named("compileJava") { dependsOn("spotlessApply") }

// record components are documented in the record's comment where needed, not each one
tasks.withType<Javadoc>().configureEach {
    (options as StandardJavadocDocletOptions).addStringOption("Xdoclint:all,-missing", "-quiet")
}
