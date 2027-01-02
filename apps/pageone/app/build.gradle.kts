plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.sushant.pageone"
    // Compose BOM 2026.11.01 (material3 1.5.0) needs compileSdk 37.1
    compileSdk { version = release(37) { minorApiLevel = 1 } }

    defaultConfig {
        applicationId = "com.sushant.pageone"
        minSdk = 31
        targetSdk = 36
        versionCode = 13
        versionName = "2.0.2"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Permanent release key comes only from CI secrets (PAGEONE_KEYSTORE_*). Without them CI signs with the
    // test-only debug key so emulator tests can install. No release key or password is ever committed.
    signingConfigs {
        getByName("debug") { storeFile = rootProject.file("debug.keystore") }
        val ks = System.getenv("PAGEONE_KEYSTORE_FILE")
        if (ks != null && file(ks).exists()) {
            create("release") {
                storeFile = file(ks)
                storePassword = System.getenv("PAGEONE_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("PAGEONE_KEY_ALIAS")
                keyPassword = System.getenv("PAGEONE_KEY_PASSWORD")
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true; buildConfig = true }
    testOptions { unitTests.isIncludeAndroidResources = true }
    lint { abortOnError = false; xmlReport = true; htmlReport = true; checkReleaseBuilds = false; disable += listOf("OldTargetApi", "RestrictedApi") }
    packaging { resources.excludes += listOf("/META-INF/{AL2.0,LGPL2.1}", "META-INF/DEPENDENCIES") }
    androidResources { noCompress += listOf("pdf") }
    // 2.0.0: one APK per CPU type (OCR and translation bring native code for each); phones get the arm64 one, x86_64 is for the test emulator.
    splits { abi { isEnable = true; reset(); include("arm64-v8a", "armeabi-v7a", "x86_64"); isUniversalApk = false } }
}

val abiCodes = mapOf("armeabi-v7a" to 1, "arm64-v8a" to 2, "x86_64" to 3)
androidComponents {
    onVariants { variant ->
        variant.outputs.forEach { out ->
            val abi = out.filters.find { it.filterType == com.android.build.api.variant.FilterConfiguration.FilterType.ABI }?.identifier
            out.versionCode.set((out.versionCode.orNull ?: 1) * 10 + (abiCodes[abi] ?: 0))
        }
    }
}

// 2.0.2 key rotation: when the release key is present, re-sign the release APKs with the old→new lineage
// (signing/resign.sh), so they install over builds signed with the old public key and only the new key can update.
val resignScript = rootProject.file("signing/resign.sh")
val apksignerTool = androidComponents.sdkComponents.sdkDirectory.map { it.dir("build-tools/${android.buildToolsVersion}").file("apksigner").asFile.path }
val releaseApkDir = layout.buildDirectory.dir("outputs/apk/release")
tasks.matching { it.name == "assembleRelease" }.configureEach {
    val script = resignScript; val signer = apksignerTool; val dir = releaseApkDir
    doLast {
        if (System.getenv("PAGEONE_KEYSTORE_FILE").isNullOrEmpty()) return@doLast
        val apks = dir.get().asFile.listFiles { f -> f.name.endsWith(".apk") }.orEmpty().map { it.path }
        if (apks.isEmpty()) return@doLast
        val pb = ProcessBuilder(listOf("bash", script.path) + apks).inheritIO()
        pb.environment()["APKSIGNER"] = signer.get()
        check(pb.start().waitFor() == 0) { "Signing with the key-rotation lineage failed" }
    }
}

ksp { arg("room.generateKotlin", "true"); arg("room.schemaLocation", "$projectDir/schemas") }

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2026.11.01")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.19.1")
    implementation("androidx.core:core-splashscreen:1.2.0")
    implementation("androidx.appcompat:appcompat:1.8.0")
    implementation("androidx.fragment:fragment-ktx:1.8.5")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.1")
    implementation("androidx.lifecycle:lifecycle-process:2.11.1")
    implementation("androidx.navigation:navigation-compose:2.10.2")
    implementation("androidx.navigationevent:navigationevent:1.1.2")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    // Material 3 Expressive (same version proven in Tarang)
    implementation("androidx.compose.material3:material3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
    implementation("androidx.room:room-runtime:2.8.5")
    implementation("androidx.room:room-ktx:2.8.5")
    ksp("androidx.room:room-compiler:2.8.5")
    implementation("androidx.biometric:biometric:1.1.0")
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")
    // PDF editing (merge, split, compress, save annotations, fill forms, outline): Apache-2.0 Android port of PDFBox.
    // Rendering, text, search and selection use Android's own PdfRenderer (no proprietary engine).
    implementation("com.tom-roush:pdfbox-android:2.0.27.0")
    // 2.0.0: on-device OCR for scanned PDFs (bundled Hindi + English model, no download)
    implementation("com.google.mlkit:text-recognition-devanagari:16.0.1")
    // translate selected text English ↔ Hindi on the phone (model downloads once)
    implementation("com.google.mlkit:translate:17.0.3")
    // Scan to PDF: Google's document scanner (runs in Play services, no camera permission)
    implementation("com.google.android.gms:play-services-mlkit-document-scanner:16.0.0")
    // read scanned PDFs in the background while charging
    implementation("androidx.work:work-runtime-ktx:2.10.1")

    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.18.1")
    testImplementation("androidx.test:core:1.7.0")

    androidTestImplementation(composeBom)
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test:rules:1.7.0")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.7.0")
    androidTestImplementation("androidx.test.uiautomator:uiautomator:2.4.1")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.room:room-testing:2.8.5")
}
