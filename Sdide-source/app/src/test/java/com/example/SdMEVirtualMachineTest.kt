package com.example

import com.example.sdide.engine.SdMEAssembler
import com.example.sdide.engine.SdMERuntimeException
import com.example.sdide.engine.SdMEVirtualMachine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SdMEVirtualMachineTest {
  @Test
  fun expandsWideImmediatesAndExecutesRelativeBranches() {
    val assembled = SdMEAssembler.assemble(
      """
        sta main
        *m
        mv r1,300
        mv r2,2
        lp:
        ad r1,r2
        ai r2,-1
        jn r2,lp
        pt r1
        hl
        :&
        ed
      """.trimIndent(),
    )

    assertNull(assembled.error)
    val program = assembled.program ?: throw AssertionError("Expected assembled SdM-E program")
    assertEquals(3, program.symbols["lp"])
    val result = SdMEVirtualMachine.run(program)
    assertEquals(listOf(303), result.output)
    assertEquals(11, result.steps)
    assertEquals(0, result.registers[0])
  }

  @Test
  fun loadsAndStoresSixteenBitWordsAndReportsCycleCounts() {
    val assembled = SdMEAssembler.assemble(
      """
        sta main
        *m
        mv r2,data
        ld r1,[r2+0]
        ai r1,1
        st [r2+1],r1
        pt r1
        hl
        data:
        dd 32767,0
        :&
        ed
      """.trimIndent(),
    )

    assertNull(assembled.error)
    val result = SdMEVirtualMachine.run(assembled.program!!)
    assertEquals(listOf(-32768), result.output)
    assertEquals(-32768, result.changedMemory[8])
    assertEquals(16, result.cycles)
  }

  @Test
  fun rejectsSdMOnlyOpcodesAndStopsOnOutOfRangeBranches() {
    val unsupported = SdMEAssembler.assemble(
      """
        sta main
        *m
        ml r1,r2
        hl
        :&
        ed
      """.trimIndent(),
    )
    assertNull(unsupported.program)
    assertTrue(unsupported.error.orEmpty().contains("không có lệnh ml"))

    val invalidBranch = SdMEAssembler.assemble(
      """
        sta main
        *m
        jm -1
        :&
        ed
      """.trimIndent(),
    )
    assertNull(invalidBranch.program)
    assertNotNull(invalidBranch.error)
  }

  @Test
  fun validatesRelativeOffsetRangesAndDataWordSize() {
    val tooLargeData = SdMEAssembler.assemble(
      """
        sta main
        *m
        dd 65536
        hl
        :&
        ed
      """.trimIndent(),
    )
    assertNull(tooLargeData.program)
    assertTrue(tooLargeData.error.orEmpty().contains("16 bit"))

    val outOfRangeBranch = buildString {
      appendLine("sta main")
      appendLine("*m")
      appendLine("jm far")
      repeat(1_024) { appendLine("nop") }
      appendLine("far:")
      appendLine("hl")
      appendLine(":&")
      appendLine("ed")
    }
    val branchResult = SdMEAssembler.assemble(outOfRangeBranch)
    assertNull(branchResult.program)
    assertTrue(branchResult.error.orEmpty().contains("Khoảng nhảy"))

    val badRuntime = SdMEAssembler.assemble(
      """
        sta main
        *m
        mv r1,4095
        ai r1,1
        jm target
        target:
        ld r2,[r1+0]
        hl
        :&
        ed
      """.trimIndent(),
    )
    assertNull(badRuntime.error)
    try {
      SdMEVirtualMachine.run(badRuntime.program!!)
      throw AssertionError("Expected invalid memory access to stop the machine")
    } catch (error: SdMERuntimeException) {
      assertTrue(error.message.orEmpty().contains("ngoài phạm vi"))
    }
  }
}
