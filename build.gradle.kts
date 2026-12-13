// The release, like the other io.github.muehmar projects: ./gradlew release sets the version in
// gradle.properties to the release, tags it as v{version} and sets the next snapshot version.
plugins { id("net.researchgate.release") version "3.2.0" }

release {
    preTagCommitMessage = "Release "
    tagCommitMessage = "Release "
    newVersionCommitMessage = "Setting new version: "
    tagTemplate = "v\${version}"
    git { requireBranch = "main" }
}
