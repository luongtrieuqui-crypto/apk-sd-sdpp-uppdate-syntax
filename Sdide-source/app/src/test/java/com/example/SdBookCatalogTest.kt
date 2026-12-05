package com.example

import com.example.sdide.engine.SdBookCatalog
import com.example.sdide.engine.SdLibraryWorkspace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SdBookCatalogTest {
  @Test
  fun bookCatalogCoversAllFortyOneChaptersAndMarksImplementedV11Content() {
    assertEquals(41, SdBookCatalog.chapters.size)
    assertEquals((1..41).toList(), SdBookCatalog.chapters.map { it.number })
    assertTrue(SdBookCatalog.chapters[23].implementationStatus.contains("SdM Studio"))
    assertTrue(SdBookCatalog.chapters[39].implementationStatus.contains("tra cứu"))
    assertTrue(SdBookCatalog.chapters[40].implementationStatus.contains("C99"))
    assertTrue(SdBookCatalog.definitions.any { it.term.contains("decentralization") })
    assertTrue(SdBookCatalog.definitions.any { it.term.contains("automatic memory") })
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
