pluginManagement {
  repositories {
    google {
      content {
        includeGroupByRegex("com\\.android.*")
        includeGroupByRegex("com\\.google.*")
        includeGroupByRegex("androidx.*")
      }
    }
    // Google's mirror first: Maven Central rate-limits shared CI runners (HTTP 429).
    maven {
      url = uri("https://maven-central.storage-download.googleapis.com/maven2/")
    }
    mavenCentral()
    gradlePluginPortal()
  }
}

dependencyResolutionManagement {
  repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
  repositories {
    google()
    // Google's mirror first: Maven Central rate-limits shared CI runners (HTTP 429).
    maven {
      url = uri("https://maven-central.storage-download.googleapis.com/maven2/")
    }
    mavenCentral()
  }
}

rootProject.name = "WatchPilot"

include(":app")
include(":shared")
