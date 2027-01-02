plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// Editions (build with -Pedition=full|medium|lite, default full):
//   full   = ML Kit + Bergamot offline engines + online engines
//   medium = Bergamot offline engine + online engines (no ML Kit)
//   lite   = online engines only (no ML Kit, no Bergamot)
val edition = (project.findProperty("edition") as String?) ?: if (project.hasProperty("lite")) "medium" else "full"
require(edition in listOf("full", "medium", "lite")) { "edition must be full, medium or lite" }
val hasMlKit = edition == "full"
val hasBergamot = edition != "lite"
val repoSlug = System.getenv("GITHUB_REPOSITORY")?.takeIf { it.matches(Regex("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+")) } ?: "Aapan19/Kiebord"

android {
    namespace = "com.codepotro.borno.feature.ime"
    compileSdk = 36
    ndkVersion = "26.2.11394342"

    defaultConfig {
        minSdk = 24
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("boolean", "HAS_BERGAMOT", hasBergamot.toString())
        buildConfigField("String", "REPO_SLUG", "\"$repoSlug\"")
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        if (!hasBergamot) jniLibs.excludes += "**/libbergamot_jni.so"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    sourceSets {
        named("main") {
            jniLibs.srcDirs("src/main/jniLibs")
            java.srcDir(if (!hasMlKit) "src/lite/java" else "src/full/java")
        }
    }
}

// Automated cargo-ndk bridge task to build Rust core into jniLibs
val repoRootDir = projectDir.parentFile.parentFile
val buildRustCore = tasks.register<Exec>("buildRustCore") {
    val rustProjectDir = repoRootDir.resolve("native/borno-engine")
    val jniLibsDir = file("${projectDir}/src/main/jniLibs")
    val cargoExecutable = run {
        val userHome = System.getProperty("user.home")
        val winCargo = file("$userHome/.cargo/bin/cargo.exe")
        val unixCargo = file("$userHome/.cargo/bin/cargo")
        when {
            winCargo.exists() -> winCargo.absolutePath
            unixCargo.exists() -> unixCargo.absolutePath
            else -> "cargo"
        }
    }

    workingDir = rustProjectDir

    // Use cargo-ndk to compile for 64-bit and 32-bit ARM & x86_64
    commandLine(
        cargoExecutable, "ndk",
        "-t", "arm64-v8a",
        "-t", "armeabi-v7a",
        "-t", "x86_64",
        "-o", jniLibsDir.absolutePath,
        "build", "--release"
    )

    inputs.dir(rustProjectDir.resolve("src"))
    inputs.file(rustProjectDir.resolve("Cargo.toml"))
    outputs.dir(jniLibsDir)
}

// Offline speech recognizer (native/tinyasr), arm64 only.
val buildTinyAsr = tasks.register<Exec>("buildTinyAsr") {
    val crate = repoRootDir.resolve("native/tinyasr-jni")
    val jniLibsDir = file("${projectDir}/src/main/jniLibs")
    val userHome = System.getProperty("user.home")
    val cargo = listOf("$userHome/.cargo/bin/cargo.exe", "$userHome/.cargo/bin/cargo")
        .firstOrNull { file(it).exists() } ?: "cargo"

    workingDir = crate
    commandLine(cargo, "ndk", "-t", "arm64-v8a", "-o", jniLibsDir.absolutePath, "build", "--release", "--locked")

    inputs.dir(crate.resolve("src"))
    inputs.dir(repoRootDir.resolve("native/tinyasr/src"))
    inputs.file(crate.resolve("Cargo.lock"))
    outputs.file(jniLibsDir.resolve("arm64-v8a/libtinyasr_jni.so"))
    mustRunAfter(buildRustCore)
}

tasks.matching { it.name.startsWith("merge") && it.name.endsWith("JniLibFolders") }.configureEach {
    dependsOn(buildRustCore, buildTinyAsr)
}

// Compile .combined dictionaries into binary .dict assets
val compileDictionaries = tasks.register<Exec>("compileDictionaries") {
    val rustProjectDir = repoRootDir.resolve("native/borno-engine")
    val cargoExecutable = run {
        val userHome = System.getProperty("user.home")
        val winCargo = file("$userHome/.cargo/bin/cargo.exe")
        val unixCargo = file("$userHome/.cargo/bin/cargo")
        when {
            winCargo.exists() -> winCargo.absolutePath
            unixCargo.exists() -> unixCargo.absolutePath
            else -> "cargo"
        }
    }

    workingDir = rustProjectDir
    commandLine(cargoExecutable, "run", "--bin", "compile_dict")

    inputs.dir(repoRootDir.resolve("assets-src/dictionaries"))
    outputs.dir(file("${projectDir}/src/main/assets/dictionaries"))
}

tasks.matching {
    (it.name.startsWith("merge") && it.name.endsWith("Assets")) ||
        (it.name.startsWith("generate") && it.name.contains("Lint") && it.name.endsWith("Model")) ||
        (it.name.startsWith("lint") && it.name.contains("Analyze"))
}.configureEach {
    dependsOn(compileDictionaries)
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:data"))
    implementation(project(":core:theme"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)
    implementation(libs.androidx.emoji2.emojipicker)
    implementation(libs.androidx.emoji2)
    implementation(libs.androidx.autofill)

    if (hasMlKit) implementation("com.google.mlkit:translate:17.0.3")

    testImplementation(libs.junit)
}
