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
    // The tools that pack the web version. Each address is asked for its own tool and nothing else.
    fun tool(address: String, path: String, group: String, name: String) = exclusiveContent {
      forRepository {
        ivy(address) {
          patternLayout { artifact(path) }
          metadataSources { artifact() }
        }
      }
      filter { includeModule(group, name) }
    }
    tool("https://nodejs.org/dist", "v[revision]/[artifact](-v[revision]-[classifier]).[ext]", "org.nodejs", "node")
    tool("https://github.com/yarnpkg/yarn/releases/download", "v[revision]/[artifact](-v[revision]).[ext]", "com.yarnpkg", "yarn")
    tool("https://github.com/WebAssembly/binaryen/releases/download", "version_[revision]/[module]-version_[revision]-[classifier].[ext]", "com.github.webassembly", "binaryen")
  }
}

rootProject.name = "WatchPilot"

include(":app")
include(":shared")
include(":web")
