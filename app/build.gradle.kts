import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Load local.properties for private server URLs (not committed to git)
val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

fun sanitizeServerUrl(raw: String?, fallback: String): String {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty()) return fallback
    // Disallow raw IPv4 or IPv6 addresses from ever being baked into release/debug builds
    val ipRegex = Regex("""^https?://(\d{1,3}\.\d{1,3}\.\d{1,3}\.\d{1,3}|\[[0-9a-fA-F:]+\])""")
    if (ipRegex.containsMatchIn(trimmed)) {
        return fallback
    }
    return trimmed
}

// Release signing credentials are supplied either via gitignored keystore.properties
// at the repo root or via CI environment variables (KEYSTORE_PATH / KEYSTORE_PASSWORD /
// KEY_ALIAS / KEY_PASSWORD). Never commit keystores or passwords to version control.
val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
val releaseStoreFile: String? =
    System.getenv("KEYSTORE_PATH")?.takeIf { it.isNotBlank() }
        ?: keystoreProps.getProperty("storeFile")?.takeIf { it.isNotBlank() }
val releaseStorePassword: String? =
    System.getenv("KEYSTORE_PASSWORD")?.takeIf { it.isNotBlank() }
        ?: keystoreProps.getProperty("storePassword")?.takeIf { it.isNotBlank() }
val releaseKeyAlias: String? =
    System.getenv("KEY_ALIAS")?.takeIf { it.isNotBlank() }
        ?: keystoreProps.getProperty("keyAlias")?.takeIf { it.isNotBlank() }
val releaseKeyPassword: String? =
    System.getenv("KEY_PASSWORD")?.takeIf { it.isNotBlank() }
        ?: keystoreProps.getProperty("keyPassword")?.takeIf { it.isNotBlank() }
val hasReleaseSigning: Boolean =
    releaseStoreFile != null &&
        releaseStorePassword != null &&
        releaseKeyAlias != null &&
        releaseKeyPassword != null

// Base semantic version for LiveSub Pro v2.x. Local builds default to 2.0.0
// (debug suffix adds "-dev" -> 2.0.0-dev); CI builds can inject explicit
// ANDROID_VERSION_NAME / ANDROID_VERSION_CODE or derive 2.0.<run_number>.
val baseMajor = 2
val baseMinor = 2
val ciRunNumber: Int = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 0
val appVersionCode: Int = System.getenv("ANDROID_VERSION_CODE")?.toIntOrNull()
    ?: (baseMajor * 100_000 + baseMinor * 1_000 + ciRunNumber.coerceAtLeast(1))
val appVersionName: String = System.getenv("ANDROID_VERSION_NAME")?.takeIf { it.isNotBlank() }
    ?: if (ciRunNumber > 0) "$baseMajor.$baseMinor.$ciRunNumber" else "$baseMajor.$baseMinor.0"

android {
    namespace = "com.siam38.livesubpro"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.siam38.kitsusub"
        minSdk = 28
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersionName
        manifestPlaceholders["appLabel"] = "KitsuSub"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        ndk {
            // Phones only — keeps the APK lean by dropping x86/32-bit native libs.
            abiFilters += listOf("arm64-v8a")
        }
        vectorDrawables {
            useSupportLibrary = true
        }

        // Inject server URLs; sanitizes any raw IP address so builds never ship baked-in IPs
        val defaultTranslate = sanitizeServerUrl(localProps.getProperty("translate.url"), "http://localhost:3006")
        val defaultStt = sanitizeServerUrl(localProps.getProperty("stt.url"), "http://localhost:9000/asr?output=json")
        buildConfigField("String", "DEFAULT_TRANSLATE_URL", "\"$defaultTranslate\"")
        buildConfigField("String", "DEFAULT_STT_URL", "\"$defaultStt\"")
        // GitHub repo that the in-app update checker queries for new releases.
        buildConfigField("String", "UPDATE_REPO_OWNER", "\"siam38\"")
        buildConfigField("String", "UPDATE_REPO_NAME", "\"KitsuSub\"")
    }

    flavorDimensions += "distribution"
    productFlavors {
        create("github") {
            dimension = "distribution"
            isDefault = true
            buildConfigField("boolean", "GITHUB_SELF_UPDATE_ENABLED", "true")
        }
        create("playstore") {
            dimension = "distribution"
            isDefault = false
            buildConfigField("boolean", "GITHUB_SELF_UPDATE_ENABLED", "false")
        }
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                val storeFileName = releaseStoreFile!!
                val resolved = rootProject.file(storeFileName)
                storeFile = if (resolved.exists()) resolved else file(storeFileName)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
                enableV1Signing = true
                enableV2Signing = true
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".dev"
            versionNameSuffix = "-dev"
            manifestPlaceholders["appLabel"] = "KitsuSub Dev"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
        jniLibs {
            useLegacyPackaging = false
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.04.01")

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.6")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.6")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.6")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    implementation(composeBom)
    androidTestImplementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-moshi:2.11.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")
    implementation("com.squareup.moshi:moshi-kotlin:1.15.1")
    // sherpa-onnx runtime (Zipformer / Paraformer / T-One streaming ASR).
    // Fetched into app/libs/ with SHA-256 verification.
    implementation(files("libs/sherpa-onnx.aar"))
    implementation("androidx.work:work-runtime-ktx:2.9.1")

    // On-device translation (Google Translate models cached offline).
    implementation("com.google.mlkit:translate:17.0.3")

    implementation("com.google.android.material:material:1.11.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.7.0")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
