plugins {
    // Applied in subprojects
    alias(libs.plugins.androidApplication) apply false
    alias(libs.plugins.androidLibrary) apply false
    alias(libs.plugins.kotlinMultiplatform) apply false
    alias(libs.plugins.kotlinSerialization) apply false
    alias(libs.plugins.composeMultiplatform) apply false
    alias(libs.plugins.composeCompiler) apply false
    alias(libs.plugins.sqldelight) apply false
    alias(libs.plugins.googleServices) apply false
}

val customBuildDir = findProperty("hiswordBuildDir") as String?
if (!customBuildDir.isNullOrBlank()) {
    allprojects {
        layout.buildDirectory.set(file("$customBuildDir/${project.name}"))
    }
}
