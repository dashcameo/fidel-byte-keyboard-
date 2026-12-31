plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.gms.google-services") version "4.6.0"
}

android {
    namespace = "com.fidelbyte.keyboard"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.fidelbyte.keyboard"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"
        // real phones only: leaves out the x86 copies of the model engine
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
        // the grammar model is downloaded from the github.io repository's release "grammar-v1"
        resValue("string", "model_base",
            "https://github.com/dashcameo/dashcameo.github.io/releases/download/grammar-v2/")
    }

    // The upload key comes from GitHub secrets, never from a file in the repository
    val keystore = System.getenv("KEYSTORE_FILE")
    signingConfigs {
        if (keystore != null) create("upload") {
            storeFile = file(keystore)
            storePassword = System.getenv("KEYSTORE_PASSWORD")
            keyAlias = "upload"
            keyPassword = System.getenv("KEYSTORE_PASSWORD")
        }
    }

    buildTypes {
        debug {
            // same key on every build, so a new test APK installs over the old one
            if (keystore != null) signingConfig = signingConfigs.getByName("upload")
        }
        release {
            isMinifyEnabled = false
            if (keystore != null) signingConfig = signingConfigs.getByName("upload")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation(platform("com.google.firebase:firebase-bom:35.3.0"))
    implementation("com.google.firebase:firebase-messaging")
    // small engine built for this model; the workflow downloads it into app/libs
    implementation(files("libs/onnxruntime-small.aar"))
}
