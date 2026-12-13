plugins { id("archmap.java-publish") }

description = "The archmap format: model and overlay as Java records, JSON and validation"

dependencies {
    api(libs.jackson.databind)
    implementation(libs.json.schema.validator)
}

// the schemas of the repository are the only source; the jar carries a copy
tasks.processResources {
    from(rootProject.file("schema")) { into("io/github/muehmar/archmap/model/schema") }
}
