plugins {
    `java-library`
    id("org.openapi.generator") version "7.12.0"
}

// The model types are generated from the service's OpenAPI document, so they are not in src.
val generatedModels = layout.buildDirectory.dir("generated/openapi")

openApiGenerate {
    generatorName.set("java")
    library.set("native")
    inputSpec.set(layout.projectDirectory.file("swagger/subledger.yaml").asFile.path)
    outputDir.set(generatedModels.map { it.asFile.path })
    modelPackage.set("io.kaleido.sdk.subledger.model")
    // Models only: the client is hand-written on core-sdk's ServiceClient.
    globalProperties.set(mapOf("models" to "", "modelDocs" to "false", "modelTests" to "false"))
    // A property named for a Java keyword needs a name of its own.
    nameMappings.set(mapOf("class" to "accountClass"))
    // Times stay strings, as they are on the wire.
    typeMappings.set(mapOf("OffsetDateTime" to "String"))
    configOptions.set(mapOf(
        "serializationLibrary" to "jackson",
        "openApiNullable" to "false",
        "useJakartaEe" to "true",
        "annotationLibrary" to "none",
        "documentationProvider" to "none",
        "supportUrlQuery" to "false",
        "containerDefaultToNull" to "true",
        "enumUnknownDefaultCase" to "true",
        "hideGenerationTimestamp" to "true",
        // Unset fields are left out of the request instead of being sent as null.
        "additionalModelTypeAnnotations" to
            "@com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)",
    ))
}

sourceSets.main {
    java.srcDir(tasks.openApiGenerate.map { generatedModels.get().dir("src/main/java") })
}

dependencies {
    api(project(":core-sdk"))
    // The generated model types are annotated with it.
    api(libs.jakarta.annotation.api)

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.jackson.dataformat.yaml)
    testRuntimeOnly(libs.slf4j.simple)
}
