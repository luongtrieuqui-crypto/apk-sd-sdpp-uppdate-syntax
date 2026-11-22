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
  fun `all backend targets produce non-empty source`() {
    SdTarget.entries.forEach { target ->
      val output = SdBackendGenerator.generate(target, cSource)
      assertEquals(target, output.target)
      assertTrue("$target source was empty", output.source.isNotBlank())
      val targetMarker = when (target) {
        SdTarget.C99 -> cSource
        SdTarget.RUST -> "Rust backend"
        SdTarget.GO -> "Go backend"
        SdTarget.LUA -> "Lua backend"
        SdTarget.ASSEMBLY -> "sd_main"
        SdTarget.KOTLIN -> "Kotlin backend"
        SdTarget.CPP -> "C++ backend"
      }
      assertTrue("$target source lost target marker", output.source.contains(targetMarker))
    }
  }

  @Test
  fun `C99 backend preserves source exactly`() {
    val output = SdBackendGenerator.generate(SdTarget.C99, cSource)
    assertEquals(cSource, output.source)
  }
}
