plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    packaging { jniLibs { useLegacyPackaging = true } }
  namespace = "com.moontunnel.app"
  compileSdk = 34
  defaultConfig {
    applicationId = "com.moontunnel.app"
    minSdk = 26; targetSdk = 34
    versionCode = 2; versionName = "1.1"
    ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
    buildConfigField("String", "API_BASE", "\"https://YOUR-DOMAIN.com/api\"")
  }
  buildFeatures { compose = true; buildConfig = true }
  composeOptions { kotlinCompilerExtensionVersion = "1.5.14" }
  buildTypes { release { isMinifyEnabled = true
    proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt")) } }
  compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
  kotlinOptions { jvmTarget = "17" }
}
dependencies {
  implementation(platform("androidx.compose:compose-bom:2024.06.00"))
  implementation("androidx.compose.material3:material3")
  implementation("androidx.compose.material:material-icons-extended")
  implementation("androidx.compose.foundation:foundation")
  implementation("androidx.activity:activity-compose:1.9.0")
  implementation("androidx.core:core-ktx:1.13.1")
  implementation("com.squareup.okhttp3:okhttp:4.12.0")
  implementation(files("libs/libbox.aar"))
  implementation("com.journeyapps:zxing-android-embedded:4.3.0")
}
