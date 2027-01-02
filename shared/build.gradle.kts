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
    androidResources.enable = true
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11) }
  }

  @OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)
  wasmJs { browser() }

  sourceSets {
    commonMain.dependencies {
      api(libs.compose.multiplatform.runtime)
      api(libs.compose.multiplatform.foundation)
      api(libs.compose.multiplatform.material3)
      api(libs.compose.multiplatform.resources)
      implementation(libs.compose.multiplatform.icons.core)
      implementation(libs.jetbrains.lifecycle.runtime.compose)
      implementation(libs.coil.compose)
      // Only the markers on the saved types; the database itself stays in the app.
      api(libs.androidx.room.common)
      api(libs.kotlinx.serialization.json)
      api(libs.kotlinx.coroutines.core)
    }
    androidMain.dependencies {
      implementation(libs.androidx.activity.compose)
      implementation(libs.androidx.core.ktx)
    }
    commonTest.dependencies { implementation(kotlin("test")) }
  }
}

/**
 * The shared screens' texts come from the app's own strings.xml, so each text is written once. Only those the
 * shared code uses are taken, in the form Compose reads on every platform.
 */
abstract class SharedTexts : DefaultTask() {
  @get:InputFile @get:PathSensitive(PathSensitivity.NONE) abstract val texts: RegularFileProperty
  @get:InputFiles @get:PathSensitive(PathSensitivity.NONE) abstract val code: ConfigurableFileCollection
  @get:InputDirectory @get:PathSensitive(PathSensitivity.RELATIVE) abstract val pictures: DirectoryProperty
  @get:OutputDirectory abstract val resources: DirectoryProperty

  @TaskAction
  fun write() {
    val used = code.flatMap { file ->
      Regex("""Res\.(?:string|plurals)\.(\w+)""").findAll(file.readText()).map { it.groupValues[1] }.toList()
    }.toSet()
    val all = Regex("""<(string|plurals) name="(\w+)".*?</\1>""", RegexOption.DOT_MATCHES_ALL)
      .findAll(texts.get().asFile.readText()).associate { it.groupValues[2] to it.value }
    val missing = used - all.keys
    check(missing.isEmpty()) { "Not in strings.xml: $missing" }
    // Compose wants every placeholder numbered and doesn't undo Android's escapes.
    val lines = all.filterKeys { it in used }.values.map { text ->
      // Each form of a plural is a text of its own, so its placeholders start again at 1.
      text.replace(Regex("<(string|item)\\b.*?</\\1>", RegexOption.DOT_MATCHES_ALL)) { one ->
        var n = 0
        one.value.replace(Regex("%([sd])")) { "%${++n}$" + it.groupValues[1] }
      }
        .replace("%%", "%").replace("\\'", "'").replace("\\\"", "\"").replace("\\@", "@")
    }
    val out = resources.get().asFile
    out.deleteRecursively()
    pictures.get().asFile.copyRecursively(out)
    out.resolve("values").mkdirs()
    out.resolve("values/strings.xml").writeText(
      lines.joinToString("\n", "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<resources>\n", "\n</resources>\n")
    )
  }
}

val sharedTexts = tasks.register<SharedTexts>("sharedTexts") {
  texts = rootProject.file("app/src/main/res/values/strings.xml")
  code.from(fileTree("src") { include("**/*.kt") }, fileTree("../web/src") { include("**/*.kt") })
  pictures = file("src/commonMain/composeResources")
  resources = layout.buildDirectory.dir("sharedResources")
}

compose.resources {
  packageOfResClass = "com.example.res"
  publicResClass = true
  customDirectory("commonMain", sharedTexts.flatMap { it.resources })
}
