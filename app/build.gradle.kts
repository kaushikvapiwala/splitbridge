plugins {
  id("com.android.application")
  id("org.jetbrains.kotlin.plugin.compose") version "2.2.10"
  id("com.google.devtools.ksp")
  id("org.jetbrains.kotlin.plugin.serialization") version "2.2.10"
  id("com.google.dagger.hilt.android")
}

android {
  namespace = "com.splitbridge"
  compileSdk = 35

  defaultConfig {
    applicationId = "com.splitbridge"
    minSdk = 26
    targetSdk = 35
    versionCode = 1
    versionName = "0.1.0"
  }

  buildTypes {
    release {
      isMinifyEnabled = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
    }
  }

  buildFeatures {
    compose = true
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }

  packaging {
    resources.excludes += setOf("META-INF/AL2.0", "META-INF/LGPL2.1")
  }

  testOptions {
    unitTests.isIncludeAndroidResources = true
  }
}

dependencies {
  val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
  implementation(composeBom)
  androidTestImplementation(composeBom)

  implementation("androidx.core:core-ktx:1.13.1")
  implementation("androidx.activity:activity-compose:1.9.3")
  implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.6")
  implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.6")

  implementation("androidx.compose.ui:ui")
  implementation("androidx.compose.ui:ui-tooling-preview")
  debugImplementation("androidx.compose.ui:ui-tooling")
  implementation("androidx.compose.material3:material3:1.4.0")
  implementation("androidx.compose.material:material-icons-extended")
  implementation("androidx.compose.material3:material3-adaptive-navigation-suite:1.4.0")

  implementation("androidx.navigation:navigation-compose:2.8.3")
  implementation("androidx.hilt:hilt-navigation-compose:1.2.0")

  implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
  implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")

  implementation("androidx.datastore:datastore-preferences:1.1.1")

  implementation("androidx.room:room-runtime:2.8.4")
  implementation("androidx.room:room-ktx:2.8.4")
  ksp("androidx.room:room-compiler:2.8.4")

  implementation("com.squareup.okhttp3:okhttp:4.12.0")
  implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")
  implementation("com.squareup.retrofit2:retrofit:2.11.0")
  implementation("com.jakewharton.retrofit:retrofit2-kotlinx-serialization-converter:1.0.0")

  implementation("com.google.dagger:hilt-android:2.59.2")
  ksp("com.google.dagger:hilt-compiler:2.59.2")

  // On-device prompting (Gemini Nano / Gemma 4 via AICore) – device dependent.
  implementation("com.google.mlkit:genai-prompt:1.0.0-alpha1")

  testImplementation("junit:junit:4.13.2")
  testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
  testImplementation("com.google.truth:truth:1.4.4")
  testImplementation("io.mockk:mockk:1.13.13")
}
