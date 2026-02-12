plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.example.arinterior"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.example.arinterior"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.appcompat)
    implementation(libs.material)
    testImplementation(libs.junit)
    androidTestImplementation(libs.ext.junit)
    androidTestImplementation(libs.espresso.core)
    
    // AR Core dependencies
    implementation("com.google.ar:core:1.42.0")
    
    // SceneView AR dependencies
    implementation("io.github.sceneview:arsceneview:2.0.3")
}