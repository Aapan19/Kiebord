plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// The About page links follow the repository this app is built from (GitHub Actions sets GITHUB_REPOSITORY).
val repoSlug = System.getenv("GITHUB_REPOSITORY")?.takeIf { it.matches(Regex("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+")) } ?: "ilimon/NBoard"

android {
    namespace = "com.codepotro.borno.kiebord"
    compileSdk = 36
    ndkVersion = "26.2.11394342"

    defaultConfig {
        applicationId = "io.github.ilimon.nboard"
        minSdk = 24
        targetSdk = 36
        versionCode = 3
        versionName = "1.0.2"
        buildConfigField("String", "REPO_SLUG", "\"$repoSlug\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        create("release") {
            val keystorePath = System.getenv("KEYSTORE_FILE")
            val isCi = System.getenv("CI") == "true"
            if (keystorePath.isNullOrBlank() || !file(keystorePath).exists()) {
                if (isCi) {
                    throw GradleException(
                        "KEYSTORE_FILE is missing or invalid in CI — refusing to build unsigned release APK. " +
                        "Set KEYSTORE_FILE, KEYSTORE_PASSWORD, KEY_ALIAS, KEY_PASSWORD env vars."
                    )
                }
                // Local non-CI fallback: leave storeFile null (debug signing)
            } else {
                storeFile = file(keystorePath)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
                // Enable v1 (JAR) signing alongside v2 for compatibility with
                // tools that only verify v1 signatures (e.g. some file managers).
                enableV1Signing = true
            }
        }
    }

    // One smaller APK per phone type instead of a single huge APK with every CPU type inside.
    // Almost all current phones (including Redmi Note 12) need arm64-v8a.
    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a")
            isUniversalApk = false
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            val releaseSigning = signingConfigs.getByName("release")
            if (System.getenv("CI") == "true" && releaseSigning.storeFile == null) {
                throw GradleException(
                    "Release signingConfig has no storeFile in CI — refusing to build unsigned APK."
                )
            }
            signingConfig = releaseSigning.takeIf { it.storeFile != null }
        }
        debug {
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    androidResources {
        noCompress += listOf("dict")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:data"))
    implementation(project(":core:theme"))
    implementation(project(":feature:ime"))
    // Optional Theme Studio module (can be scoped to "regularImplementation" in a future lite/regular flavor split)
    implementation(project(":feature:themedesigner"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)

    debugImplementation(libs.androidx.compose.ui.tooling)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}
