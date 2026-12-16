plugins {
    application
}

group = "io.kaleido"
version = providers.gradleProperty("sampleVersion").getOrElse("0.1.0-SNAPSHOT")

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
}

val sdkVersion = providers.gradleProperty("sdkVersion").getOrElse("1.0.0-rc.3")

dependencies {
    implementation("io.kaleido:workflow-engine-sdk:$sdkVersion")
    implementation("io.kaleido:subledger-sdk:$sdkVersion")
    runtimeOnly("ch.qos.logback:logback-classic:1.5.38")

    testImplementation(platform("org.junit:junit-bom:5.11.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

application {
    mainClass.set("io.kaleido.subledger.sample.lifecycle.PaymentLifecycleApp")
}

tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
    // The SDK deserializes JSON into Java record parameters by name.
    options.compilerArgs.addAll(listOf("-parameters"))
}

tasks.withType<Test> {
    useJUnitPlatform()
}
