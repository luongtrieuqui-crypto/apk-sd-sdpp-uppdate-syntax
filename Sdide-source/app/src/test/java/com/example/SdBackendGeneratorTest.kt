package com.example

import com.example.sdide.engine.SdBackendGenerator
import com.example.sdide.engine.SdTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SdBackendGeneratorTest {
  private val cSource = """
    #include <stdio.h>
    int main(void) { printf("hello\n"); return 0; }
  """.trimIndent()

  @Test
  fun `C99 is the only backend and preserves generated source`() {
    val output = SdBackendGenerator.generate(SdTarget.C99, cSource)
    assertEquals(SdTarget.C99, output.target)
    assertTrue(output.source.isNotBlank())
    assertEquals(cSource, output.source)
  }

  @Test
  fun `C99 backend preserves source exactly`() {
    val output = SdBackendGenerator.generate(SdTarget.C99, cSource)
    assertEquals(cSource, output.source)
  }
}
