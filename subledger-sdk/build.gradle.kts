plugins {
    `java-library`
}

// The model types are generated from the service's OpenAPI document, so they are not in src.
val codegen: SourceSet by sourceSets.creating

val generatedModels = layout.buildDirectory.dir("generated/sources/models/java")

val generateModels by tasks.registering(JavaExec::class) {
    description = "Generates the model types from swagger/subledger.yaml."
    group = "build"
    val swagger = layout.projectDirectory.file("swagger/subledger.yaml")
    inputs.file(swagger).withPathSensitivity(PathSensitivity.NONE)
    outputs.dir(generatedModels)
    classpath = codegen.runtimeClasspath
    mainClass.set("io.kaleido.sdk.subledger.codegen.ModelGenerator")
    javaLauncher.set(javaToolchains.launcherFor(java.toolchain))
    args(swagger.asFile.path, generatedModels.get().asFile.path, "io.kaleido.sdk.subledger.model")
}

sourceSets.main {
    java.srcDir(generateModels)
}

dependencies {
    api(project(":core-sdk"))

    "codegenImplementation"(platform(libs.jackson.bom))
    "codegenImplementation"(libs.jackson.databind)
    "codegenImplementation"(libs.jackson.dataformat.yaml)

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.jackson.dataformat.yaml)
    testRuntimeOnly(libs.slf4j.simple)
}
