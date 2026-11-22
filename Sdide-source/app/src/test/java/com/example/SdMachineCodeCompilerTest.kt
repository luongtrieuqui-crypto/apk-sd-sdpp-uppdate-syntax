package com.example

import com.example.sdide.engine.SdIdeEngine
import com.example.sdide.engine.SdMachineCodeCompiler
import com.example.sdide.engine.SdMachineTarget
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SdMachineCodeCompilerTest {
  @Test
  fun emitsRealReturnInstructionsForEachAndroidAbi() {
    val compilation = SdIdeEngine.compileAndCheck(
      "machine.sd",
      mapOf("machine.sd" to "sta(main){ iid: ref* 42 ed }"),
    )
    assertFalse(compilation.diagnostics.joinToString { it.format() }, compilation.hasErrors)

    val expectedBytes = mapOf(
      SdMachineTarget.ARM64 to byteArrayOf(0x40, 0x05, 0x80.toByte(), 0xD2.toByte(), 0xC0.toByte(), 0x03, 0x5F, 0xD6.toByte()),
      SdMachineTarget.ARM32 to byteArrayOf(
        0x2A, 0x00, 0x00, 0xE3.toByte(), 0x00, 0x00, 0x40, 0xE3.toByte(),
        0x1E, 0xFF.toByte(), 0x2F, 0xE1.toByte(),
      ),
      SdMachineTarget.X86_64 to byteArrayOf(
        0x48, 0xB8.toByte(), 0x2A, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0xC3.toByte(),
      ),
      SdMachineTarget.X86 to byteArrayOf(0xB8.toByte(), 0x2A, 0x00, 0x00, 0x00, 0xC3.toByte()),
    )

    for ((target, expected) in expectedBytes) {
      val result = SdMachineCodeCompiler.compile(compilation.unit!!, target)
      assertNull(result.error)
      val module = result.module ?: throw AssertionError("Expected machine code for ${target.abi}")
      assertEquals(42L, module.returnValue)
      assertArrayEquals(target.name, expected, module.bytes)
    }
  }

  @Test
  fun foldsConstantArithmeticAndRejectsProgramsOutsideTheNativeSubset() {
    val arithmetic = SdIdeEngine.compileAndCheck(
      "math.sd",
      mapOf("math.sd" to "sta(main){ iid: ref* 40 + 2 ed }"),
    )
    assertFalse(arithmetic.hasErrors)
    assertEquals(
      42L,
      SdMachineCodeCompiler.compile(arithmetic.unit!!, SdMachineTarget.ARM64).module?.returnValue,
    )

    val dynamic = SdIdeEngine.compileAndCheck(
      "dynamic.sd",
      mapOf(
        "dynamic.sd" to """
          sta(main){
              iid: sta(int x) => edt: sta(x = 7) ed
              iid: ref* x ed
          }
        """.trimIndent(),
      ),
    )
    assertFalse(dynamic.hasErrors)
    val result = SdMachineCodeCompiler.compile(dynamic.unit!!, SdMachineTarget.ARM64)
    assertNull(result.module)
    assertNotNull(result.error)
  }
}
