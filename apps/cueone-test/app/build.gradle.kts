import java.net.URI
import java.util.zip.ZipFile

plugins {
    alias(libs.plugins.android.application)
}

// Offline Hindi speech model (Apache 2.0), downloaded at build time so it is never committed.
abstract class FetchModel : DefaultTask() {
    @get:OutputDirectory abstract val out: DirectoryProperty
    @TaskAction fun run() {
        val root = out.get().asFile.apply { deleteRecursively(); mkdirs() }
        val zip = File(temporaryDir, "m.zip")
        URI("https://alphacephei.com/vosk/models/vosk-model-small-hi-0.22.zip").toURL().openStream()
            .use { i -> zip.outputStream().use { i.copyTo(it) } }
        ZipFile(zip).use { z ->
            z.entries().asSequence().filter { !it.isDirectory }.forEach { e ->
                val f = File(root, "model-hi/" + e.name.substringAfter('/'))
                require(f.canonicalPath.startsWith(root.canonicalPath))
                f.parentFile.mkdirs()
                z.getInputStream(e).use { i -> f.outputStream().use { i.copyTo(it) } }
            }
        }
        File(root, "model-hi/uuid").writeText("small-hi-0.22")
    }
}
val fetchModel = tasks.register<FetchModel>("fetchModel")

android {
    namespace = "com.sushant.cueone.test"
    compileSdk { version = release(37) { minorApiLevel = 1 } }
    defaultConfig {
        applicationId = "com.sushant.cueone.test"
        minSdk = 30
        targetSdk = 36
        versionCode = 1
        versionName = "0.1-voice-test"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        ndk { abiFilters += listOf("arm64-v8a", "x86_64") }
    }
    // Throwaway test build: signed with the test-only debug key.
    signingConfigs { getByName("debug") { storeFile = rootProject.file("debug.keystore") } }
    buildTypes { release { isMinifyEnabled = false; signingConfig = signingConfigs.getByName("debug") } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    lint { abortOnError = false; checkReleaseBuilds = false; xmlReport = true }
}

androidComponents {
    onVariants { it.sources.assets?.addGeneratedSourceDirectory(fetchModel, FetchModel::out) }
}

dependencies {
    implementation("com.alphacephei:vosk-android:0.3.75@aar")
    implementation("net.java.dev.jna:jna:5.18.1@aar")
    testImplementation(libs.junit)
}
