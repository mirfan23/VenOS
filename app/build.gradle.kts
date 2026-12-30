plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// VenOS is signed with one key, kept outside the repository: debug builds here, release builds by the scripts.
// Without it an update cannot be installed over VenOS, so a missing key fails the build instead of making a new one.
val venosKeystore = file(System.getenv("VENOS_KEYSTORE") ?: "${System.getProperty("user.home")}/Documents/key_store/venos_keystore_debug.keystore")

android {
    namespace = "com.vendsar.venos"
    compileSdk = 36

    signingConfigs {
        getByName("debug") { storeFile = venosKeystore }
    }

    defaultConfig {
        applicationId = "com.vendsar.venos"
        minSdk = 29
        targetSdk = 36
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        versionCode = 121
        versionName = "1.0.0-rc3"
    }

    buildFeatures { compose = true }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin { jvmToolchain(17) }

dependencies {
    implementation(libs.activity.compose)
    implementation(libs.compose.material3)
    implementation("androidx.media:media:1.1.0")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test:core:1.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    // ui-test-junit4 1.8.2 brings Espresso 3.5.0, which calls InputManager.getInstance, removed in Android 17.
    androidTestImplementation("androidx.test.espresso:espresso-core:3.7.0")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4:1.8.2")
    debugImplementation("androidx.compose.ui:ui-test-manifest:1.8.2")
}
