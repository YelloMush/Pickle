plugins {
    // AGP 9 compiles Kotlin itself ("built-in Kotlin"): no separate kotlin-android plugin.
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "io.github.yellomush.pickle"
    // Which API surface we compile against. Current AndroidX needs 37.1+; this does not
    // change which phones can install the app (minSdk) or runtime behaviour (targetSdk).
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "io.github.yellomush.pickle"
        minSdk = 26
        targetSdk = 37
        versionCode = 9
        versionName = "0.6.1"
    }

    // Release signing comes only from the environment (GitHub Actions secrets, see
    // .github/workflows/release.yml). The keystore and passwords are never in the repo.
    // Without them, release builds are simply unsigned.
    val keystore = System.getenv("PICKLE_KEYSTORE")?.let(::file)?.takeIf { it.isFile }
    signingConfigs {
        if (keystore != null) {
            create("release") {
                storeFile = keystore
                storePassword = System.getenv("PICKLE_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("PICKLE_KEY_ALIAS")
                keyPassword = System.getenv("PICKLE_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            signingConfigs.findByName("release")?.let { signingConfig = it }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true // Robolectric needs real resources
            all {
                it.useJUnitPlatform() // JUnit 5; JUnit 4 (Robolectric) tests run via the vintage engine
                // Robolectric fetches its Android runtime jar at test time; use Maven Central.
                it.systemProperty("robolectric.dependency.repo.url", providers.gradleProperty("robolectricRepo").getOrElse("https://repo1.maven.org/maven2"))
                // ./gradlew :app:testDebugUnitTest -PscreenshotDir=/abs/path --tests '*ScreenshotTest*' renders preview PNGs.
                it.systemProperty("screenshotDir", providers.gradleProperty("screenshotDir").getOrElse(""))
            }
        }
    }
}

dependencies {
    implementation(project(":core:dsp"))
    implementation(project(":core:theory"))
    implementation(project(":core:coach"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.datastore)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.kotlinx.coroutines.test)
    testRuntimeOnly(libs.junit.platform.launcher)

    // Robolectric smoke tests: run the real Activity on the JVM (JUnit 4 API).
    testImplementation(libs.junit4)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    testRuntimeOnly(libs.junit.vintage.engine)
}
