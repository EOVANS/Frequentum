import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

val rustProjectDir = rootProject.layout.projectDirectory.dir("core-rust")
val rustJniLibsDir = layout.buildDirectory.dir("rustJniLibs")
val uniffiKotlinDir = layout.buildDirectory.dir("generated/uniffi/kotlin")
val hostLibraryName = when {
    System.getProperty("os.name").startsWith("Mac") -> "libtrilink_core.dylib"
    System.getProperty("os.name").startsWith("Windows") -> "trilink_core.dll"
    else -> "libtrilink_core.so"
}
val hostLibrary = rustProjectDir.file("target/debug/$hostLibraryName")

val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) keystorePropertiesFile.inputStream().use { load(it) }
}
val hasReleaseKeystore = keystorePropertiesFile.exists()

fun ndkHome(): String =
    System.getenv("ANDROID_NDK_HOME")
        ?: localProperties.getProperty("sdk.dir")?.let { "$it/ndk/28.2.13676358" }
        ?: System.getenv("ANDROID_HOME")?.let { "$it/ndk/28.2.13676358" }
        ?: error("Set ANDROID_NDK_HOME (or sdk.dir in local.properties) to build the Rust core")

val cargoHostBuild = tasks.register<Exec>("cargoHostBuild") {
    group = "rust"
    description = "Builds trilink-core for the host so UniFFI can extract metadata."
    workingDir(rustProjectDir)
    commandLine("cargo", "build", "-p", "trilink-core")
    inputs.files(rustProjectDir.file("Cargo.toml"), rustProjectDir.file("trilink-core/Cargo.toml"), rustProjectDir.file("trilink-core/uniffi.toml"))
    inputs.files(fileTree(rustProjectDir.dir("trilink-core/src")) { include("**/*.rs") })
    outputs.file(hostLibrary)
}

val generateUniffiBindings = tasks.register<Exec>("generateUniffiBindings") {
    group = "rust"
    description = "Generates Kotlin bindings from the host trilink-core library."
    dependsOn(cargoHostBuild)
    workingDir(rustProjectDir)
    val outDir = uniffiKotlinDir.get().asFile
    doFirst {
        outDir.deleteRecursively()
        outDir.mkdirs()
    }
    commandLine(
        "cargo", "run", "--quiet", "--package", "trilink-uniffi-bindgen", "--",
        "generate",
        "--library", hostLibrary.asFile.absolutePath,
        "--language", "kotlin",
        "--out-dir", outDir.absolutePath,
        "--no-format",
    )
    inputs.file(hostLibrary)
    inputs.file(rustProjectDir.file("trilink-core/uniffi.toml"))
    outputs.dir(uniffiKotlinDir)
}

val cargoNdkDebug = tasks.register<Exec>("cargoNdkDebug") {
    group = "rust"
    description = "Cross-compiles trilink-core for arm64-v8a and x86_64 (debug)."
    workingDir(rustProjectDir)
    val outDir = rustJniLibsDir.get().asFile
    doFirst {
        environment("ANDROID_NDK_HOME", ndkHome())
        outDir.mkdirs()
    }
    commandLine(
        "cargo", "ndk",
        "--platform", "29",
        "-t", "arm64-v8a",
        "-t", "x86_64",
        "-o", outDir.absolutePath,
        "build",
        "-p", "trilink-core",
    )
    outputs.dir(rustJniLibsDir)
}

tasks.named("preBuild").configure {
    dependsOn(generateUniffiBindings, cargoNdkDebug)
}

android {
    namespace = "com.trilink.app"

    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.trilink.app"
        minSdk = 29
        targetSdk = 36
        versionCode = 3
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        ndk {
            abiFilters += listOf("arm64-v8a", "x86_64")
        }
    }

    signingConfigs {
        create("release") {
            if (hasReleaseKeystore) {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            if (hasReleaseKeystore) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
        // TEMP diagnostic: identical to debug but non-debuggable, to test whether the
        // ROM refuses to stream predictive-back progress to debuggable apps.
        create("diag") {
            initWith(getByName("debug"))
            isDebuggable = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
    }

    sourceSets.getByName("main") {
        jniLibs.directories += rustJniLibsDir.get().asFile.absolutePath
        kotlin.directories += uniffiKotlinDir.get().asFile.absolutePath
    }

    lint {
        // R1 pins targetSdk 36 and dependency versions; upgrades go through a devlog proposal.
        disable += setOf(
            "OldTargetApi",
            "AndroidGradlePluginVersion",
            "NewerVersionAvailable",
            "GradleDependency",
        )
        warningsAsErrors = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    // UniFFI's Kotlin runtime uses JNA; Android needs the AAR variant.
    implementation(libs.jna) {
        artifact {
            type = "aar"
        }
    }

    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.espresso.core)
}
