import java.util.Properties
import java.io.FileInputStream

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

val keystoreProperties = Properties().apply {
    val localProps = rootProject.file("local.properties")
    if (localProps.exists()) {
        load(FileInputStream(localProps))
    }
}

android {
    namespace = "com.pepperonas.brutus"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.pepperonas.brutus"
        minSdk = 26
        targetSdk = 35
        versionCode = 27
        versionName = "2.8.1"
    }

    signingConfigs {
        create("release") {
            val envStoreFile = System.getenv("RELEASE_STORE_FILE")
            val envStorePassword = System.getenv("RELEASE_STORE_PASSWORD")
            val envKeyAlias = System.getenv("RELEASE_KEY_ALIAS")
            val envKeyPassword = System.getenv("RELEASE_KEY_PASSWORD")

            val storePathLocal = keystoreProperties["brutus.storeFile"] as String?
            val storePasswordLocal = keystoreProperties["brutus.storePassword"] as String?
            val keyAliasLocal = keystoreProperties["brutus.keyAlias"] as String?
            val keyPasswordLocal = keystoreProperties["brutus.keyPassword"] as String?

            if (envStoreFile != null) {
                storeFile = file(envStoreFile)
                storePassword = envStorePassword
                keyAlias = envKeyAlias
                keyPassword = envKeyPassword
            } else if (storePathLocal != null) {
                storeFile = file(storePathLocal)
                storePassword = storePasswordLocal
                keyAlias = keyAliasLocal
                keyPassword = keyPasswordLocal
            }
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
            // Sign only when credentials are actually present. Assigning the
            // config unconditionally made `assembleRelease` die with
            // "SigningConfig "release" is missing required property storeFile"
            // on every fork and on CI without the keystore secret — now such a
            // build produces a plain unsigned APK instead. The release workflow
            // verifies the certificate afterwards, so an unsigned build can
            // never reach the releases page.
            signingConfig = signingConfigs.getByName("release").takeIf { it.storeFile != null }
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
    }

    testOptions {
        unitTests {
            // Robolectric (TimerViewModelTest needs a real-ish Application +
            // SharedPreferences on the JVM).
            isIncludeAndroidResources = true
        }
    }

    lint {
        // AGP 8.7.3's bundled lint crashes (IncompatibleClassChangeError in
        // NonNullableMutableLiveDataDetector) against the newer AndroidX
        // artifacts pulled by material3 1.5.0-alpha18 — the app uses no
        // LiveData at all, so disabling the check loses nothing.
        disable += "NullSafeMutableLiveData"
    }
}

ksp {
    // Emit Room schemas so future migrations have a baseline diff to test against.
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    // BOM 2026.06.01 maps material3 1.4.0 (stable) — but there the Expressive APIs
    // (MaterialExpressiveTheme, MotionScheme, expressiveLightColorScheme) are still
    // `internal`. They graduated in the 1.5.0-alpha channel, so material3 is pinned
    // past the BOM. 1.5.0-alpha18 is the newest alpha still on Compose 1.11
    // (alpha19+ pulls Compose 1.12 → requires compileSdk 37 + AGP 9.1); components
    // not yet graduated in alpha18 (ButtonGroup, LoadingIndicator, LinearWavyProgressIndicator) are used behind
    // an explicit @OptIn(ExperimentalMaterial3ExpressiveApi).
    val composeBom = platform("androidx.compose:compose-bom:2026.06.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3:1.5.0-alpha18")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.navigation:navigation-compose:2.8.5")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    // Opt-in daily update check (v2.3.0). 2.10.x is the newest line that still builds against
    // compileSdk 35.
    implementation("androidx.work:work-runtime-ktx:2.10.0")

    // Room
    val roomVersion = "2.6.1"
    implementation("androidx.room:room-runtime:$roomVersion")
    implementation("androidx.room:room-ktx:$roomVersion")
    ksp("androidx.room:room-compiler:$roomVersion")

    // CameraX
    val cameraVersion = "1.4.1"
    implementation("androidx.camera:camera-core:$cameraVersion")
    implementation("androidx.camera:camera-camera2:$cameraVersion")
    implementation("androidx.camera:camera-lifecycle:$cameraVersion")
    implementation("androidx.camera:camera-view:$cameraVersion")

    // ML Kit Barcode (unbundled — model is downloaded on first use via Play Services,
    // saves ~10 MB in the APK)
    implementation("com.google.android.gms:play-services-mlkit-barcode-scanning:18.3.1")

    // ZXing for QR generation
    implementation("com.google.zxing:core:3.5.3")

    // Test dependencies
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlin:kotlin-test:2.1.0")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.test:core:1.6.1")
    testImplementation("androidx.work:work-testing:2.10.0")
    // Compose layouts measured on the JVM through Robolectric (version from the Compose BOM)
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
