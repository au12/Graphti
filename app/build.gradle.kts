import java.io.File

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

// The one place the version lives is the VERSION file at the repo root.
val appVersion = rootProject.file("VERSION").readText().trim()
val (vMajor, vMinor, vPatch) = appVersion.split(".").map { it.toInt() }

// Release signing comes from the environment (CI secrets). Without it the release
// build is signed with the debug key, which cannot update an installed release copy.
val keystorePath: String? = System.getenv("ANDROID_KEYSTORE_FILE")
val hasReleaseKey = keystorePath != null && File(keystorePath).exists()

android {
    namespace = "com.au12.graphti"
    compileSdk = 36
    ndkVersion = "28.2.13676358"

    defaultConfig {
        applicationId = "com.au12.graphti"
        minSdk = 26
        targetSdk = 36
        versionCode = vMajor * 10000 + vMinor * 100 + vPatch
        versionName = appVersion
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64") }
        externalNativeBuild { cmake { arguments += "-DANDROID_STL=c++_static" } }
    }

    signingConfigs {
        if (hasReleaseKey) {
            create("release") {
                storeFile = File(keystorePath!!)
                storePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("ANDROID_KEY_ALIAS")
                keyPassword = System.getenv("ANDROID_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = if (hasReleaseKey) signingConfigs.getByName("release") else signingConfigs.getByName("debug")
        }
    }

    externalNativeBuild { cmake { path = file("src/main/cpp/CMakeLists.txt"); version = "3.22.1" } }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
    buildFeatures { compose = true; buildConfig = true }
    packaging { resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" } }
    testOptions { unitTests { isReturnDefaultValues = true; isIncludeAndroidResources = true } }
}

// The unit tests drive the real emulator core, built here for the machine running the tests.
val hostCoreDir = layout.buildDirectory.dir("host-core")
val buildHostCore = tasks.register<Exec>("buildHostCore") {
    val src = rootProject.file("core")
    inputs.dir(src)
    inputs.dir("src/main/cpp")
    outputs.dir(hostCoreDir)
    val out = hostCoreDir.get().asFile
    commandLine("sh", "-c", "cmake -S '$src' -B '$out' -DGRAPHTI_HOST_JNI=ON -DCMAKE_BUILD_TYPE=Release && cmake --build '$out' --target graphti -j 2")
}

// Built-in themes are read from the app's assets by the unit tests; declare them as an
// input so Gradle re-runs the tests when a theme changes.
tasks.withType<Test>().configureEach {
    dependsOn(buildHostCore)
    systemProperty("java.library.path", hostCoreDir.get().asFile.absolutePath)
    val themes = layout.projectDirectory.dir("src/main/assets/themes")
    inputs.dir(themes)
    systemProperty("graphti.themes", themes.asFile.absolutePath)
    // Screenshot tests write the README pictures. Pass -Pscreenshots to record them.
    systemProperty("graphti.screenshots", rootProject.file("docs/screenshots").absolutePath)
    systemProperty("roborazzi.test.record", project.hasProperty("screenshots").toString())
    System.getenv("ROBOLECTRIC_REPO")?.let { systemProperty("robolectric.dependency.repo.url", it) }
    // RealOsTest runs only when this names a ROM of your own; saying so here makes Gradle run it when it is given.
    val rom = System.getenv("GRAPHTI_ROM") ?: ""
    inputs.property("graphti.rom", rom)
    // Java loads a native library once per process, and RealOsTest loads the core through Robolectric, EmulatorTest without it.
    if (rom.isNotEmpty()) setForkEvery(1L)
    maxHeapSize = "2g"
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.12.01")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.9.4")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.4")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.16")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.50.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.50.0")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
