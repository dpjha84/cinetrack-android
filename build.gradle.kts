// Top-level build file where you can add configuration options common to all sub-projects/modules.
// The Android plugin brings its own, older Kotlin and R8. Kotlin is the version the app is built with,
// and R8 must be new enough to read it, or it warns and shrinks less.
buildscript {
  dependencies {
    classpath(libs.r8)
    classpath(libs.kotlin.gradle.plugin)
  }
}

plugins {
  alias(libs.plugins.android.application) apply false
  alias(libs.plugins.android.kotlin.multiplatform.library) apply false
  alias(libs.plugins.kotlin.multiplatform) apply false
  alias(libs.plugins.compose.multiplatform) apply false
  alias(libs.plugins.kotlin.serialization) apply false
  alias(libs.plugins.kotlin.compose) apply false
  alias(libs.plugins.google.devtools.ksp) apply false
  alias(libs.plugins.secrets) apply false
  alias(libs.plugins.google.services) apply false
  alias(libs.plugins.firebase.crashlytics) apply false
}
