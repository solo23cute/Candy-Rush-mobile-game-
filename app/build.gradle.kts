import java.util.Base64
import java.nio.ByteBuffer
import java.nio.ByteOrder

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Release signing values come from the environment (GitHub Actions secrets) or from
// -P properties. They are never written in the repository.
fun signingValue(name: String): String? =
    System.getenv(name) ?: (project.findProperty(name) as String?)

val releaseStoreFile = signingValue("ANDROID_KEYSTORE_FILE")
val releaseStorePassword = signingValue("ANDROID_KEYSTORE_PASSWORD")
val releaseKeyAlias = signingValue("ANDROID_KEY_ALIAS")
val releaseKeyPassword = signingValue("ANDROID_KEY_PASSWORD")
val hasReleaseKey = releaseStoreFile != null && releaseStorePassword != null &&
    releaseKeyAlias != null && releaseKeyPassword != null

android {
    namespace = "com.example"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.aistudio.candyrush.kxmpzq"
        // minSdk 24 (Android 7) keeps Android 9 (API 28) devices installable.
        minSdk = 24
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // targetSdk 36 = Android 16; Android 15 is API 35. Edge-to-edge is
        // already handled via enableEdgeToEdge() in MainActivity.
        targetSdk = 36
        versionCode = 55
        versionName = "1.4.52"
    }

    signingConfigs {
        getByName("debug") {
            storeFile = file("${rootDir}/debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        create("release") {
            if (hasReleaseKey) {
                storeFile = file(releaseStoreFile!!)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            } else {
                // Local build only. This APK is signed with the debug key and must not be published.
                logger.warn("No release signing key found (ANDROID_KEYSTORE_FILE and friends). The release APK will use debug.keystore and is not fit for Google Play.")
                storeFile = file("${rootDir}/debug.keystore")
                storePassword = "android"
                keyAlias = "androiddebugkey"
                keyPassword = "android"
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
        debug {
            // Keep the QA build installable beside the existing production app.
            applicationIdSuffix = ".test"
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}


/**
 * Materialize the 13 approved Companion Puffle GLBs from text-safe base64
 * sources before Android asset merging. This keeps the exact binary payloads
 * in Git while remaining compatible with text-only repository upload tooling.
 */
val decodeCompanionModels by tasks.registering {
    val encodedDir = layout.projectDirectory.dir("src/main/assets/model_sources")
    val modelDir = layout.projectDirectory.dir("src/main/assets/models")
    val modelNames = listOf(
        "booberry_classic", "booberry_frozen", "booberry_infinite",
        "dripple_classic", "dripple_frozen", "dripple_infinite", "dripple_mastered",
        "emburr_classic", "emburr_frozen", "emburr_infinite",
        "paige_classic", "paige_frozen", "paige_infinite"
    )
    val encodedFiles = modelNames.map { encodedDir.file("$it.glb.b64") }
    inputs.files(encodedFiles)
    outputs.files(modelNames.map { modelDir.file("companion_$it.glb") })
    doLast {
        val decoder = Base64.getMimeDecoder()
        modelNames.forEach { name ->
            val source = encodedDir.file("$name.glb.b64").asFile
            check(source.isFile) { "Missing Companion Puffle source model: ${source.path}" }
            val decodedBytes: ByteArray = decoder.decode(source.readText(Charsets.US_ASCII))
            check(decodedBytes.size >= 20) { "Companion model is too small: $name" }
            val header = ByteBuffer.wrap(decodedBytes).order(ByteOrder.LITTLE_ENDIAN)
            check(decodedBytes.copyOfRange(0, 4).contentEquals(
                byteArrayOf(0x67.toByte(), 0x6C.toByte(), 0x54.toByte(), 0x46.toByte())
            )) { "Invalid GLB magic for $name" }
            check(header.getInt(4) == 2) { "Expected GLB v2 for $name" }
            check(header.getInt(8) == decodedBytes.size) { "GLB length mismatch for $name" }
            val output = modelDir.file("companion_$name.glb").asFile
            output.parentFile.mkdirs()
            output.writeBytes(decodedBytes)
        }
        logger.lifecycle("Decoded and validated 13 Companion Puffle GLB models.")
    }
}

tasks.named("preBuild").configure {
    dependsOn(decodeCompanionModels)
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.uiautomator:uiautomator:2.3.0")
    // Keep instrumentation Compose artifacts on the same version as the app UI.
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation(platform(libs.androidx.compose.bom))
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.datastore.preferences)
}
