plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
val run = (System.getenv("GITHUB_RUN_NUMBER") ?: "0").toInt()
val base = file("../version.txt").readText().trim()
val gtoken = System.getenv("CADDIE_TOKEN") ?: ""
val gid = System.getenv("CADDIE_GIST") ?: ""
val repo = System.getenv("GITHUB_REPOSITORY") ?: "OWNER/REPO"
android {
    namespace = "fr.exemple.courses"
    compileSdk = 34
    defaultConfig {
        applicationId = "fr.exemple.courses"
        minSdk = 24
        targetSdk = 34
        versionCode = if (run > 0) run else 1
        versionName = "$base.$run"
        buildConfigField("String", "REPO", "\"$repo\"")
        buildConfigField("String", "GIST_TOKEN", "\"$gtoken\"")
        buildConfigField("String", "GIST_ID", "\"$gid\"")
    }
    buildFeatures { buildConfig = true }
    signingConfigs {
        create("fixed") {
            storeFile = file("caddie.jks")
            storePassword = "caddie123"
            keyAlias = "caddie"
            keyPassword = "caddie123"
        }
    }
    buildTypes {
        getByName("debug") {
            if (file("caddie.jks").exists()) signingConfig = signingConfigs.getByName("fixed")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation("com.google.mlkit:text-recognition:16.0.1")
    implementation("androidx.webkit:webkit:1.11.0")
}
