// AGP 9 compiles Kotlin itself ("built-in Kotlin"). The Kotlin Gradle plugin is pinned here so the
// Kotlin compiler and the Compose compiler plugin always have the same version.
buildscript {
    repositories {
        google()
        mavenCentral()
    }
    dependencies {
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.5.0")
    }
}

plugins {
    id("com.android.application") version "9.5.0" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.5.0" apply false
}
