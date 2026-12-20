// Root build file: declares plugin versions once; modules apply them without versions.
plugins {
    alias(libs.plugins.kotlin.jvm) apply false
}
