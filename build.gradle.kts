// Top-level build file. Module configuration lives in app/build.gradle.kts.
plugins {
    alias(libs.plugins.android.application) apply false
    // AGP 9 compiles Kotlin itself ("built-in Kotlin"); declaring the Compose
    // compiler plugin here also pins the Kotlin version used for the build.
    alias(libs.plugins.kotlin.compose) apply false
}
