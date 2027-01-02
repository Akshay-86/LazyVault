plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    id("com.google.gms.google-services")
}

val buildCommitSha: String = providers.environmentVariable("GITHUB_SHA")
    .orNull
    ?.trim()
    ?.takeIf { it.isNotEmpty() }
    ?.take(7)
    ?.lowercase()
    ?.takeIf { it.all { ch -> ch in '0'..'9' || ch in 'a'..'f' } }
    ?: run {
        try {
            val gitExec = providers.exec {
                workingDir(rootProject.projectDir)
                commandLine("git", "rev-parse", "--short=7", "HEAD")
                isIgnoreExitValue = true
            }
            val exitCode = gitExec.result.get().exitValue
            val output = gitExec.standardOutput.asText.get().trim().lowercase()
            if (exitCode == 0 && output.matches(Regex("[0-9a-f]{7,40}"))) {
                output.take(7)
            } else {
                "local"
            }
        } catch (_: Exception) {
            "local"
        }
    }

android {
    namespace = "com.akshay.lazyvault"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.akshay.lazyvault"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
        buildConfigField("String", "BUILD_COMMIT_SHA", "\"$buildCommitSha\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        ndk {
            abiFilters += listOf("armeabi-v7a", "arm64-v8a", "x86_64")
        }
    }

    splits {
        abi {
            isEnable = true
            reset()
            include("armeabi-v7a", "arm64-v8a", "x86_64")
            isUniversalApk = true
        }
    }

    signingConfigs {
        create("release") {
            val ksPath = System.getenv("KEYSTORE_PATH") ?: "release-key.jks"
            val ksFile = file(ksPath)
            val rootFile = rootProject.file(ksPath)
            val altFile = file("android/app/$ksPath")
            val targetFile = when {
                ksFile.exists() -> ksFile
                rootFile.exists() -> rootFile
                else -> altFile
            }

            if (targetFile.exists()) {
                storeFile = targetFile
                storePassword = System.getenv("KEYSTORE_PASSWORD") ?: ""
                keyAlias = System.getenv("KEY_ALIAS") ?: ""
                keyPassword = System.getenv("KEY_PASSWORD") ?: ""
            }
        }
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
            val releaseSigning = signingConfigs.getByName("release")
            if (releaseSigning.storeFile != null && releaseSigning.storeFile!!.exists()) {
                signingConfig = releaseSigning
            } else {
                signingConfig = signingConfigs.getByName("debug")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        jniLibs {
            useLegacyPackaging = false
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.activity.compose)

    // Jetpack Compose + Pure Material 3 Expressive (NO Compose Material 2 library)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.animation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    debugImplementation(libs.androidx.compose.ui.tooling)

    // DocumentFile for SAF folder picking
    implementation("androidx.documentfile:documentfile:1.0.1")

    // WorkManager (Periodic background indexing)
    implementation("androidx.work:work-runtime-ktx:2.9.0")

    // Firebase Cloud Messaging (FCM Data Messages)
    implementation("com.google.firebase:firebase-messaging:24.0.0")
    // Cloud Firestore (Serverless Catalog & Signaling)
    implementation("com.google.firebase:firebase-firestore-ktx:25.0.0")

    // OkHttp & Coroutines
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    // QR Code Generator (ZXing core - offline QR bitmap)
    implementation("com.google.zxing:core:3.5.3")

    // WebRTC Android SDK (Maven Central, 16 KB page-size aligned for arm64-v8a & x86_64)
    implementation("io.github.webrtc-sdk:android:150.7871.10")

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)

    constraints {
        implementation("androidx.fragment:fragment:1.8.6") {
            because("play-services-basement/base transitively pull fragment:1.1.0, which fails InvalidFragmentVersionForActivityResult lint check on release builds")
        }
    }
}
