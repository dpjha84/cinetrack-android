// Code the phone, TV and web versions share. Nothing here may use Android directly: what differs
// between them is listed in platform/Platform.kt.
plugins {
  alias(libs.plugins.kotlin.multiplatform)
  alias(libs.plugins.android.kotlin.multiplatform.library)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.compose.multiplatform)
}

kotlin {
  android {
    namespace = "com.example.shared"
    compileSdk { version = release(37) }
    minSdk = 24
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11) }
  }

  @OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)
  wasmJs { browser() }

  sourceSets {
    commonMain.dependencies {
      api(libs.compose.multiplatform.runtime)
      api(libs.compose.multiplatform.foundation)
      api(libs.compose.multiplatform.material3)
      // Only the markers on the saved types; the database itself stays in the app.
      api(libs.androidx.room.common)
      api(libs.kotlinx.serialization.json)
      api(libs.kotlinx.coroutines.core)
    }
    commonTest.dependencies { implementation(kotlin("test")) }
  }
}
