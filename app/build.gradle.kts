import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "top.octest.water"
    compileSdk = 34
    defaultConfig {
        applicationId = "top.octest.water"
        minSdk = 26
        targetSdk = 34
        versionCode = 5
        versionName = "1.4"
    }
    signingConfigs {
        create("release") {
            // 签名信息放仓库外的 ../../keystore.properties，不进 git
            val ks = Properties()
            val ksFile = file("../../keystore.properties")
            if (ksFile.exists()) ksFile.inputStream().use { ks.load(it) }
            storeFile = file("../../release.keystore")
            storePassword = ks.getProperty("storePassword", "")
            keyAlias = ks.getProperty("keyAlias", "water")
            keyPassword = ks.getProperty("keyPassword", "")
        }
    }
    buildTypes {
        release { isMinifyEnabled = true; isShrinkResources = true; signingConfig = signingConfigs.getByName("release") }
        debug { signingConfig = signingConfigs.getByName("release") }
    }
    buildFeatures { compose = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.09.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.core:core-ktx:1.13.1")
}
