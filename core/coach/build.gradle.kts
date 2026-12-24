import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// The practice "brain": note events, scoring, skill model, recommendations. Pure Kotlin.
plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        allWarningsAsErrors.set(true)
    }
}

// Content lives in the top-level content/ folder so contributors can edit it without touching Kotlin.
// This module packages songs.json, exercises.json, path.json as classpath resources under content/.
val contentResources = tasks.register<Sync>("contentResources") {
    into(layout.buildDirectory.dir("generated/contentResources"))
    from(rootProject.file("content")) {
        include("songs.json", "exercises.json", "path.json")
        into("content")
    }
}
sourceSets.main { resources.srcDir(contentResources) }

dependencies {
    api(project(":core:dsp"))
    api(project(":core:theory"))
    implementation(libs.kotlinx.serialization.json)

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.junit.jupiter.params)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.test {
    useJUnitPlatform()
}
