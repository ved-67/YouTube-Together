plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.vedant.youtubetogether"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.vedant.youtubetogether"
        minSdk = 23
        targetSdk = 28
        versionCode = 1
        versionName = "1.0.0"
        buildConfigField("String", "SUPABASE_URL", "\"\${providers.gradleProperty("SUPABASE_URL").orNull ?: ""}\"")
        buildConfigField("String", "SUPABASE_ANON_KEY", "\"\${providers.gradleProperty("SUPABASE_ANON_KEY").orNull ?: ""}\"")
    }
    buildFeatures { buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.webkit:webkit:1.11.0")
    implementation("androidx.security:security-crypto:1.1.0-alpha06")
}
