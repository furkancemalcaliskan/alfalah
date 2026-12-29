plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}
val releaseSigning = listOf(
    "ALFALAH_KEYSTORE_FILE",
    "ALFALAH_KEYSTORE_PASSWORD",
    "ALFALAH_KEY_ALIAS",
    "ALFALAH_KEY_PASSWORD",
).associateWith { providers.environmentVariable(it).orNull }
val useReleaseSigning = releaseSigning.values.any { !it.isNullOrBlank() }
require(!useReleaseSigning || releaseSigning.values.all { !it.isNullOrBlank() }) {
    "Provide all Al-Falah Android release signing values, or build without signing."
}

android {
    namespace = "com.alfalah.android"
    compileSdk = 36
    buildToolsVersion = "36.0.0"
    sourceSets.getByName("main").assets.directories.add(rootProject.file("third_party").absolutePath)
    defaultConfig {
        applicationId = "com.alfalah.android"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"
        resValue("string", "app_name_generated", "Al-Falah")
    }
    buildFeatures {
        compose = true
        buildConfig = true
        resValues = true
    }
    val productionSigning = if (useReleaseSigning) signingConfigs.create("production") {
        storeFile = file(releaseSigning.getValue("ALFALAH_KEYSTORE_FILE")!!)
        storePassword = releaseSigning.getValue("ALFALAH_KEYSTORE_PASSWORD")
        keyAlias = releaseSigning.getValue("ALFALAH_KEY_ALIAS")
        keyPassword = releaseSigning.getValue("ALFALAH_KEY_PASSWORD")
    } else null
    buildTypes.getByName("release") {
        signingConfig = productionSigning
        isMinifyEnabled = true
        isShrinkResources = true
        proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
    }
    buildTypes.getByName("debug") {
        applicationIdSuffix = ".debug"
        versionNameSuffix = "-debug"
        resValue("string", "app_name_generated", "Al-Falah Debug")
    }
}
dependencies {
    implementation(project(":shared"))
    implementation(platform("androidx.compose:compose-bom:2026.05.01"))
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.core:core-splashscreen:1.2.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
}
