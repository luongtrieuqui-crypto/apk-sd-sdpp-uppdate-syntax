import org.gradle.api.GradleException
import org.gradle.api.tasks.bundling.Zip

plugins {
  alias(libs.plugins.kotlin.jvm)
  application
}

group = "com.example.sdide"
version = "10.1.0"

application {
  applicationName = "Sd IDE"
  mainClass = "com.example.sdide.desktop.MainKt"
}

kotlin {
  jvmToolchain(17)
  sourceSets.main {
    kotlin.srcDir("../app/src/main/java/com/example/sdide/engine")
    kotlin.srcDir("../app/src/main/java/com/example/sdide/data")
    kotlin.include(
      "SdAst.kt",
      "SdBackendGenerator.kt",
      "SdBookCatalog.kt",
      "SdCToTranspiler.kt",
      "SdDiagnostics.kt",
      "SdForeignCode.kt",
      "SdIdeEngine.kt",
      "SdInterpreter.kt",
      "SdLexer.kt",
      "SdLibraryCatalog.kt",
      "SdLibraryWorkspace.kt",
      "SdMEVirtualMachine.kt",
      "SdMVirtualMachine.kt",
      "SdMachineCodeCompiler.kt",
      "SdNativeCompiler.kt",
      "SdParser.kt",
      "SdRegisterNames.kt",
      "SdSemanticAnalyzer.kt",
      "SdTypes.kt",
      "CurriculumExamples.kt",
      "SdProjectArchive.kt",
      "**/DesktopMain.kt",
      "**/DesktopWorkspace.kt",
      "**/DesktopWorkbench.kt",
    )
    kotlin.srcDir("src/main/kotlin")
  }
  sourceSets.test {
    kotlin.srcDir("src/test/kotlin")
  }
}

dependencies {
  testImplementation("junit:junit:4.13.2")
}

tasks.test {
  useJUnit()
}

tasks.jar {
  archiveFileName.set("sd-ide-desktop.jar")
}

val windowsOnly = tasks.register("checkWindowsPackagingHost") {
  doLast {
    if (!System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) {
      throw GradleException("Windows packages must be built on a Windows runner. Run the Build Sd IDE for Windows workflow.")
    }
  }
}

val jpackageExecutable = javaToolchains.launcherFor {
  languageVersion.set(JavaLanguageVersion.of(17))
}.map { launcher ->
  launcher.metadata.installationPath.file("bin/jpackage.exe").asFile
}

fun registerJpackageTask(taskName: String, packageType: String, destination: String) =
  tasks.register<Exec>(taskName) {
    dependsOn(tasks.installDist, windowsOnly)
    val inputDirectory = layout.buildDirectory.dir("install/Sd IDE/lib")
    val outputDirectory = layout.buildDirectory.dir(destination)
    doFirst {
      val input = inputDirectory.get().asFile
      val output = outputDirectory.get().asFile
      if (!input.isDirectory) throw GradleException("Application distribution is missing: $input")
      output.mkdirs()
      val args = mutableListOf(
        jpackageExecutable.get().absolutePath,
        "--type", packageType,
        "--name", "Sd IDE",
        "--app-version", project.version.toString(),
        "--vendor", "Sd IDE",
        "--description", "IDE cho Sd/Sd++ và máy ảo SdM/SdM-E",
        "--icon", file("src/windows/sdide.ico").absolutePath,
        "--input", input.absolutePath,
        "--main-jar", "sd-ide-desktop.jar",
        "--main-class", application.mainClass.get(),
        "--dest", output.absolutePath,
      )
      if (packageType == "exe") {
        args.addAll(
          listOf(
            "--win-upgrade-uuid", "bbf16a30-88c6-4d74-98ee-98190100db11",
            "--win-dir-chooser",
            "--win-menu",
            "--win-shortcut",
            "--win-per-user-install",
          ),
        )
        listOf("sd", "sdpp", "sdall", "sdm", "sdme").forEach { extension ->
          args.addAll(
            listOf(
              "--file-associations",
              file("src/windows/file-associations/$extension.properties").absolutePath,
            ),
          )
        }
      }
      commandLine(args)
    }
  }

registerJpackageTask("packageWindowsExe", "exe", "windows-installer")
registerJpackageTask("packagePortableImage", "app-image", "portable-image")

tasks.register<Zip>("packagePortableZip") {
  dependsOn("packagePortableImage")
  from(layout.buildDirectory.dir("portable-image/Sd IDE"))
  archiveFileName.set("Sd-IDE-Windows-x64-portable.zip")
  destinationDirectory.set(layout.buildDirectory.dir("distributions"))
}

tasks.register("packageWindows") {
  group = "distribution"
  description = "Build the Windows installer and portable ZIP. Requires a Windows host."
  dependsOn("packageWindowsExe", "packagePortableZip")
}
