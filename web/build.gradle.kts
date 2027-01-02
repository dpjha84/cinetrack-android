// The web version: the shared screens in a browser. Nothing in here, or in what it is built from, may be
// secret: everything a page loads can be read. TMDB is asked through server/web-proxy, which holds the key.
plugins {
  alias(libs.plugins.kotlin.multiplatform)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.compose.multiplatform)
}

kotlin {
  @OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)
  wasmJs {
    browser { commonWebpackConfig { outputFileName = "watchpilot.js" } }
    binaries.executable()
  }

  sourceSets {
    wasmJsMain.dependencies {
      implementation(project(":shared"))
      implementation(libs.compose.multiplatform.resources)
      implementation(libs.compose.multiplatform.icons.core)
      implementation(libs.jetbrains.lifecycle.runtime.compose)
      implementation(libs.coil.compose)
      implementation(libs.coil.network.ktor)
      implementation(libs.ktor.client.js)
    }
  }
}

compose.resources {
  packageOfResClass = "com.example.web.res"
  generateResClass = always
}
