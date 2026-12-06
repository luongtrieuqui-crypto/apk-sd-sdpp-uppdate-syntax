package com.example.sdide.desktop

import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test

class DesktopWorkspaceTest {
  @Test
  fun loadsMachineFilesAndIgnoresBuildDirectories() {
    val root = Files.createTempDirectory("sdide-workspace")
    try {
      Files.createDirectories(root.resolve("src"))
      Files.createDirectories(root.resolve("build"))
      Files.writeString(root.resolve("src/main.sdpp"), "ssta { ## }")
      Files.writeString(root.resolve("machine.sdme"), "sta main")
      Files.writeString(root.resolve("build/generated.sd"), "ignored")

      val workspace = DesktopWorkspace.open(root)

      assertEquals(setOf("src/main.sdpp", "machine.sdme"), workspace.files.keys)
      assertEquals("machine.sdme", workspace.mainFile)
      assertEquals(setOf("main.sdpp", "machine.sdme"), workspace.engineFiles().keys)
    } finally {
      root.toFile().deleteRecursively()
    }
  }

  @Test
  fun rejectsTraversalAndDuplicateImportBasenames() {
    val root = Files.createTempDirectory("sdide-workspace")
    try {
      Files.createDirectories(root.resolve("a"))
      Files.createDirectories(root.resolve("b"))
      Files.writeString(root.resolve("a/lib.sd"), "a")
      Files.writeString(root.resolve("b/lib.sd"), "b")
      val workspace = DesktopWorkspace.open(root)

      assertThrows(IllegalArgumentException::class.java) { workspace.saveFile("../outside.sd", "bad") }
      assertThrows(IllegalArgumentException::class.java) { workspace.engineFiles() }
      assertFalse(Files.exists(root.parent.resolve("outside.sd")))
    } finally {
      root.toFile().deleteRecursively()
    }
  }
}
