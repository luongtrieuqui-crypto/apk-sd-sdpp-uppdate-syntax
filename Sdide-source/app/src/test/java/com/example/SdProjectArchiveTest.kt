package com.example

import com.example.sdide.data.SdProjectArchive
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class SdProjectArchiveTest {
  @Test
  fun roundTripsProjectFilesAndEntryFile() {
    val files = linkedMapOf(
      "main.sd" to "sta(main){ iid: ref* 0 ed }",
      "helpers.sdpp" to "ssta { } ##",
      "demo.sdm" to "sta main\n*m\nhl\n:&\ned",
      "demo.sdme" to "sta main\n*m\nhl\n:&\ned",
      "notes.txt" to "project notes",
    )
    val archive = ByteArrayOutputStream()

    SdProjectArchive.write(files, "main.sd", archive)
    val imported = SdProjectArchive.read(ByteArrayInputStream(archive.toByteArray()))

    assertEquals(files, imported.files)
    assertEquals("main.sd", imported.entryFile)
  }

  @Test
  fun rejectsPathTraversalAndUnsupportedFiles() {
    val traversal = zipOf("../outside.sd" to "bad")
    assertThrows(IllegalArgumentException::class.java) {
      SdProjectArchive.read(ByteArrayInputStream(traversal))
    }

    val unsupported = zipOf("main.sd" to "code", "payload.bin" to "not a source file")
    assertThrows(IllegalArgumentException::class.java) {
      SdProjectArchive.read(ByteArrayInputStream(unsupported))
    }
  }

  @Test
  fun rejectsArchivesWithoutRunnableSdSource() {
    val textOnly = zipOf("notes.txt" to "no entry point")
    assertThrows(IllegalArgumentException::class.java) {
      SdProjectArchive.read(ByteArrayInputStream(textOnly))
    }
  }

  private fun zipOf(vararg entries: Pair<String, String>): ByteArray {
    val output = ByteArrayOutputStream()
    ZipOutputStream(output).use { zip ->
      entries.forEach { (name, value) ->
        zip.putNextEntry(ZipEntry(name))
        zip.write(value.toByteArray())
        zip.closeEntry()
      }
    }
    return output.toByteArray()
  }
}
