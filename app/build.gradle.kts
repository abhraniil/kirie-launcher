plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "dev.kirie.launcher"
    // Compose 1.13 (BOM 2026.12.00) needs the Android 17 QPR SDK, API 37.1 or newer.
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "dev.kirie.launcher"
        minSdk = 26
        // Android 16: Play's minimum for new apps and updates since 31 August 2026. Android 17 (37)
        // would bring Play's contacts rule (mandatory from 27 January 2027); see docs/PLAY_STORE.md.
        targetSdk = 36
        // CI passes its run number, so every upload to Play and every release has a higher code.
        val build = System.getenv("KIRIE_VERSION_CODE")?.toIntOrNull()
        versionCode = build ?: 1
        // The same as the release's tag, which is what update apps such as Obtainium compare.
        versionName = "0.1.${build ?: 0}"
    }

    // The Play upload key, from the environment only: it is never in the repository.
    val uploadKey = System.getenv("KIRIE_KEYSTORE_FILE")?.takeIf { it.isNotBlank() }
    signingConfigs {
        if (uploadKey != null) {
            create("upload") {
                storeFile = file(uploadKey)
                storePassword = System.getenv("KIRIE_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KIRIE_KEY_ALIAS")
                keyPassword = System.getenv("KIRIE_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Without the upload key, the debug key: enough to side-load, not to publish.
            signingConfig = signingConfigs.getByName(if (uploadKey != null) "upload" else "debug")
        }
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        // Release code (R8, no debugger) under its own package, so its speed can be measured on
        // a device or emulator next to the debug build without replacing either install.
        create("benchmark") {
            initWith(getByName("release"))
            applicationIdSuffix = ".bench"
            versionNameSuffix = "-bench"
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        // BuildConfig.DEBUG: only a test build may unlock Kirie Ultimate without paying.
        buildConfig = true
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                // Screens are drawn for real, and each test's pictures land in build/pictures.
                it.systemProperty("robolectric.graphicsMode", "NATIVE")
                it.systemProperty("roborazzi.test.record", "true")
                it.maxHeapSize = "3g"
                it.testLogging.exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
            }
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.datastore.preferences)
    // Wallpaper rotation timer (survives reboots, batched for battery).
    implementation(libs.androidx.work.runtime)
    // The one-time Kirie Ultimate purchase.
    implementation(libs.play.billing)
    // Billing brings an old Fragment along, which breaks activity results.
    implementation(libs.androidx.fragment)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    // Real org.json for unit tests (android.jar only has stubs that throw).
    testImplementation(libs.org.json)
    // Whole screens in unit tests, with pictures of them.
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
