plugins {
    kotlin("jvm")
    kotlin("plugin.serialization")
}

kotlin { jvmToolchain(21) }

dependencies {
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.0")
    testImplementation(kotlin("test-junit"))
}

val buildHost by
    tasks.registering(Exec::class) {
        workingDir(rootProject.file("native"))
        commandLine("cargo", "build", "--locked", "--target-dir", "target", "-p", "sudoku-jni")
    }

tasks.test {
    dependsOn(buildHost)
    val hostLibs = rootProject.file("native/target/debug")
    inputs.file(hostLibs.resolve(System.mapLibraryName("sudoku_jni")))
    systemProperty("java.library.path", hostLibs)
}
