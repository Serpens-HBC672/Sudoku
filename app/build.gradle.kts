plugins {
    id("com.android.application")
    kotlin("android")
    kotlin("plugin.compose")
    kotlin("plugin.serialization")
}

android {
    namespace = "io.github.serpenshbc672.sudoku"
    compileSdk = 36
    ndkVersion = "27.2.12479018"

    defaultConfig {
        applicationId = namespace
        minSdk = 24
        ndk { abiFilters += listOf("arm64-v8a", "x86_64") }
        targetSdk = 36
        versionCode = providers.environmentVariable("APP_VERSION_CODE").orElse("5").get().toInt()
        require(versionCode!! in 5..2_100_000_000)
        versionName = providers.environmentVariable("APP_VERSION_NAME").orElse("4.0.0-dev").get()
    }
    buildTypes { debug { applicationIdSuffix = ".nativepreview" } }
    buildFeatures { compose = true }
    testOptions.unitTests.isIncludeAndroidResources = true
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
}

kotlin { jvmToolchain(21) }

dependencies {
    implementation(project(":engine"))
    implementation(platform("androidx.compose:compose-bom:2025.02.00"))
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.0")
    testImplementation(kotlin("test-junit"))
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.compose.ui:ui-test-junit4")
}

// Build one library per ABI. Keep the NDK linkers and Rust artifacts out of source control.
val sdkDir = androidComponents.sdkComponents.sdkDirectory
val jniLibsDir = layout.buildDirectory.dir("generated/rust/jniLibs")

android.sourceSets["main"].jniLibs.srcDir(jniLibsDir)

val ndkRevision = android.ndkVersion!!
val hostOs = System.getProperty("os.name")
val hostTag =
    when {
        hostOs.startsWith("Mac") -> "darwin-x86_64"
        hostOs.startsWith("Windows") -> "windows-x86_64"
        else -> "linux-x86_64"
    }
val rustBuilds =
    android.defaultConfig.ndk.abiFilters.map { abi ->
        val target =
            when (abi) {
                "arm64-v8a" -> "aarch64-linux-android"
                "x86_64" -> "x86_64-linux-android"
                else -> error("No Rust target configured for $abi")
            }
        val native = rootProject.file("native")
        val output = jniLibsDir.map { it.file("$abi/libsudoku_jni.so") }
        tasks.register<Exec>(
            "buildRust" + abi.filter { it.isLetterOrDigit() }.replaceFirstChar { it.uppercase() }
        ) {
            workingDir(native)
            inputs.files(
                fileTree(native) {
                    include("*.toml", "Cargo.lock", "*/Cargo.toml", "*/src/**/*.rs")
                },
                rootProject.file("rust-toolchain.toml"),
            )
            inputs.property("ndkVersion", ndkRevision)
            outputs.file(output)
            val triple = target.uppercase().replace('-', '_')
            val bin = sdkDir.get().dir("ndk/$ndkRevision/toolchains/llvm/prebuilt/$hostTag/bin")
            val suffix = if (hostOs.startsWith("Windows")) ".cmd" else ""
            environment(
                "CARGO_TARGET_${triple}_LINKER",
                bin.file("${target}24-clang$suffix").asFile,
            )
            environment(
                "CARGO_TARGET_${triple}_RUSTFLAGS",
                "-C link-arg=-Wl,-z,max-page-size=16384",
            )
            commandLine(
                "cargo",
                "build",
                "--locked",
                "--release",
                "--target",
                target,
                "--target-dir",
                "target",
                "-p",
                "sudoku-jni",
            )
            doLast {
                val destination = output.get().asFile
                destination.parentFile.mkdirs()
                native
                    .resolve("target/$target/release/libsudoku_jni.so")
                    .copyTo(destination, overwrite = true)
            }
        }
    }

tasks.named("preBuild") { dependsOn(rustBuilds) }

tasks.withType<Test>().configureEach {
    dependsOn(":engine:buildHost")
    val hostLibs = rootProject.file("native/target/debug")
    inputs.file(hostLibs.resolve(System.mapLibraryName("sudoku_jni")))
    systemProperty("java.library.path", hostLibs)
    systemProperty("robolectric.dependency.repo.url", "https://repo.maven.apache.org/maven2")
}
