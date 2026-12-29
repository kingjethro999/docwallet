import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jlleitschuh.gradle.ktlint")
}

val releaseStoreFile = System.getenv("RELEASE_STORE_FILE")?.takeIf { it.isNotBlank() }
val releaseStorePassword = System.getenv("RELEASE_STORE_PASSWORD")
val releaseKeyAlias = System.getenv("RELEASE_KEY_ALIAS")
val releaseKeyPassword = System.getenv("RELEASE_KEY_PASSWORD")
val hasReleaseSigning =
    releaseStoreFile != null &&
        !releaseStorePassword.isNullOrBlank() &&
        !releaseKeyAlias.isNullOrBlank() &&
        !releaseKeyPassword.isNullOrBlank()

val enableAbiSplits = providers.gradleProperty("splitApks").orNull == "true"

android {
    namespace = "com.instantdocs.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.instantdocs.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 110
        versionName = "0.11.0"
        if (!enableAbiSplits) {
            ndk {
                abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64")
            }
        }
    }

    bundle {
        abi {
            enableSplit = true
        }
    }

    splits {
        abi {
            isEnable = enableAbiSplits
            reset()
            include("arm64-v8a", "armeabi-v7a", "x86_64")
            isUniversalApk = true
        }
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(releaseStoreFile!!)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
    }
    lint {
        abortOnError = true
        checkReleaseBuilds = false
    }
    packaging {
        resources {
            excludes +=
                listOf(
                    "/META-INF/{AL2.0,LGPL2.1}",
                    "/META-INF/DEPENDENCIES",
                    "/META-INF/versions/9/OSGI-INF/MANIFEST.MF",
                )
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

ktlint {
    android.set(true)
    outputToConsole.set(true)
    ignoreFailures.set(false)
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.06.01")
    val cameraxVersion = "1.5.3"
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    // Bundled on-device OCR (model ships in the APK, works offline after install)
    implementation("com.google.mlkit:text-recognition:16.0.1")
    // Offline computer vision engine (lazy-loaded on scanner entry, never at cold start)
    implementation("org.opencv:opencv:4.12.0")
    // Live CameraX viewfinder and capture for custom Apple HIG scanner UI
    implementation("androidx.camera:camera-core:$cameraxVersion")
    implementation("androidx.camera:camera-camera2:$cameraxVersion")
    implementation("androidx.camera:camera-lifecycle:$cameraxVersion")
    implementation("androidx.camera:camera-compose:$cameraxVersion")
    // EXIF orientation normalization on capture and import
    implementation("androidx.exifinterface:exifinterface:1.4.2")
    // Local-only image loader (no network artifact)
    implementation("io.coil-kt.coil3:coil-compose:3.3.0")
    // Bundled SQLite with FTS5, trigram, fts5vocab, and WAL across API 26-35
    implementation("androidx.sqlite:sqlite-bundled:2.5.0")
    // Offline multi-page PDF text-layer extractor (lazy-initialized off launch path)
    implementation("com.tom-roush:pdfbox-android:2.0.27.0")
    // Persistent background indexing and backfill queue
    implementation("androidx.work:work-runtime-ktx:2.10.5")
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
    testImplementation("net.sf.kxml:kxml2:2.3.0")
    testImplementation("org.xerial:sqlite-jdbc:3.49.1.0")
}
