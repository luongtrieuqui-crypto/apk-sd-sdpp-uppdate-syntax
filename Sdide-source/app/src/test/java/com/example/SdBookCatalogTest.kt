package com.example

import com.example.sdide.engine.SdBookCatalog
import com.example.sdide.engine.SdLibraryWorkspace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SdBookCatalogTest {
  @Test
  fun bookCatalogCoversAllTwentyThreeChapters() {
    assertEquals(23, SdBookCatalog.chapters.size)
    assertEquals((1..23).toList(), SdBookCatalog.chapters.map { it.number })
  }

  @Test
  fun libraryWorkspaceHasUniqueNamedPackages() {
    val names = SdLibraryWorkspace.packages.map { it.name }
    assertEquals(names.size, names.distinct().size)
    assertTrue(SdLibraryWorkspace.find("math") != null)
    assertTrue(SdLibraryWorkspace.find("does-not-exist") == null)
  }

  @Test
  fun libraryWorkspacePackagesContainRealSourceAndDescription() {
    SdLibraryWorkspace.packages.forEach { pkg ->
      assertTrue(pkg.source.isNotBlank())
      assertFalse(pkg.description.isBlank())
    }
  }
}
