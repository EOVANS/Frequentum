plugins {
    alias(libs.plugins.android.application) apply false
    // Declares KGP 2.4.20 explicitly: AGP 9 aligns its built-in Kotlin runtime
    // to the version of any Kotlin Gradle plugin declared at the root.
    alias(libs.plugins.kotlin.compose) apply false
}
