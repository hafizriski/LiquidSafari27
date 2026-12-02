plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.liquid.safari27"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.liquid.safari27"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "27.0"
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.appcompat:appcompat:1.6.1")
    implementation("com.google.android.material:material:1.11.0")
    // Liquid Glass 原生库（可选，用于更重的光学效果）
    // implementation("com.github.QWEA0:liquidglass:v2.0.8")
}
