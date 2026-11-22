package com.example

import com.example.sdide.engine.SdLibraryCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SdLibraryCatalogTest {
  @Test
  fun libraryCatalogContainsCoreEcosystem() {
    val libraries = SdLibraryCatalog.entries.map { it.library }.distinct()
    assertTrue(libraries.contains("ioprt"))
    assertTrue(libraries.contains("math"))
    assertTrue(libraries.contains("str"))
    assertTrue(libraries.contains("mem"))
    assertTrue(libraries.contains("file"))
    assertTrue(libraries.contains("sys"))
    assertTrue(libraries.contains("array"))
    assertTrue(libraries.contains("json"))
  }

  @Test
  fun mathSearchReturnsUsefulSignatures() {
    val matches = SdLibraryCatalog.search("math.sqrt")
    assertEquals(1, matches.size)
    assertTrue(matches.single().example.contains("sqrt"))
  }
}
