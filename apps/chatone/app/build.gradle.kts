plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.roborazzi)
}

android {
    namespace = "com.sushant.chatone"
    // Compose BOM 2026.11.01 (material3 1.5.0) needs compileSdk 37.1
    compileSdk { version = release(37) { minorApiLevel = 1 } }

    defaultConfig {
        applicationId = "com.sushant.chatone"
        minSdk = 26
        targetSdk = 36   // Google Play requirement since 31 Aug 2026
        versionCode = 1
        versionName = "1.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // Backend config (public by design: the publishable key is safe with RLS; no secret is ever in the app)
        buildConfigField("String", "SUPABASE_URL", "\"https://aismpcffbtextncjxslu.supabase.co\"")
        buildConfigField("String", "SUPABASE_KEY", "\"sb_publishable_QfaWRUo_9rZVbetMaoSelg_S-G5vaaa\"")
        // Google sign-in: the Web OAuth client ID once it exists (empty hides the button)
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"${System.getenv("CHATONE_GOOGLE_WEB_CLIENT_ID") ?: ""}\"")
        // Firebase is initialised by hand from google-services.json (no google-services Gradle plugin needed)
        val gs = groovy.json.JsonSlurper().parse(file("google-services.json")) as Map<*, *>
        val pi = gs["project_info"] as Map<*, *>
        val cl = (gs["client"] as List<*>).first() as Map<*, *>
        val appId = (cl["client_info"] as Map<*, *>)["mobilesdk_app_id"]
        val apiKey = ((cl["api_key"] as List<*>).first() as Map<*, *>)["current_key"]
        buildConfigField("String", "FB_PROJECT_ID", "\"${pi["project_id"]}\"")
        buildConfigField("String", "FB_SENDER_ID", "\"${pi["project_number"]}\"")
        buildConfigField("String", "FB_APP_ID", "\"$appId\"")
        buildConfigField("String", "FB_API_KEY", "\"$apiKey\"")
    }

    // Permanent release key only from CI secrets (<APP>_KEYSTORE_* → RELEASE_* env). Without them CI signs
    // with the test-only debug key so emulator tests can install. No release key or password is ever committed.
    signingConfigs {
        getByName("debug") { storeFile = rootProject.file("debug.keystore") }
        val ks = System.getenv("RELEASE_KEYSTORE_FILE")
        if (ks != null && file(ks).exists()) {
            create("release") {
                storeFile = file(ks)
                storePassword = System.getenv("RELEASE_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("RELEASE_KEY_ALIAS")
                keyPassword = System.getenv("RELEASE_KEY_PASSWORD")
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
    lint {
        abortOnError = false; xmlReport = true; htmlReport = true; checkReleaseBuilds = false
        disable += listOf("OldTargetApi")   // targetSdk 36 = Play requirement (policy), compileSdk is newer on purpose
    }
    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
    sourceSets { getByName("androidTest").assets.srcDir("$projectDir/schemas") }
}

ksp { arg("room.generateKotlin", "true"); arg("room.schemaLocation", "$projectDir/schemas") }

roborazzi { outputDir.set(file("src/test/screenshots")) }

dependencies {
    val composeBom = platform(libs.compose.bom)
    implementation(composeBom)
    implementation(libs.core.ktx)
    implementation(libs.core.splashscreen)
    implementation(libs.appcompat)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.navigation.compose)
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)
    implementation(libs.coroutines.android)
    implementation(libs.serialization.json)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.datastore.preferences)
    implementation(libs.profileinstaller)
    implementation(libs.work.runtime.ktx)
    implementation(libs.lifecycle.process)
    implementation(libs.coil.compose)
    implementation(platform(libs.supabase.bom))
    implementation(libs.supabase.auth)
    implementation(libs.supabase.postgrest)
    implementation(libs.supabase.realtime)
    implementation(libs.supabase.storage)
    implementation(libs.supabase.functions)
    implementation(libs.ktor.client.okhttp)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)
    implementation(libs.tink.android)
    implementation(libs.zxing.core)
    implementation(libs.code.scanner)
    implementation(libs.graphics.shapes)

    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)
    debugImplementation(libs.leakcanary)   // audit T5

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(composeBom)
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.junit.rule)

    androidTestImplementation(composeBom)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.rules)
    androidTestImplementation(libs.espresso.core)   // Android 17: older Espresso calls a removed InputManager method
    androidTestImplementation(libs.uiautomator)
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.compose.ui.test.junit4.accessibility)   // audit T2
    androidTestImplementation(libs.room.testing)
}
