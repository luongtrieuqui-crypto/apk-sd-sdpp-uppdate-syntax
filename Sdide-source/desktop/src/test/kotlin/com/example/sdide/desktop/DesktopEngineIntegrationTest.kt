package com.example.sdide.desktop

import com.example.sdide.data.CurriculumExamples
import com.example.sdide.engine.SdIdeEngine
import com.example.sdide.engine.SdMAssembler
import com.example.sdide.engine.SdMVirtualMachine
import com.example.sdide.engine.SdMEAssembler
import com.example.sdide.engine.SdMEVirtualMachine
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopEngineIntegrationTest {
  @Test
  fun bundledSdProgramRunsThroughTheDesktopSharedEngine() {
    val sample = CurriculumExamples.samples.first()

    val result = SdIdeEngine.runProgram(sample.entryFile, sample.files)

    assertTrue(result.diagnostics.joinToString("\n") { it.format() }, result.success)
  }

  @Test
  fun bundledSdmeProgramRunsThroughTheDesktopSharedMachine() {
    val sample = CurriculumExamples.samples.first { it.id == "ch32_sdme_relative_loop" }
    val assembled = SdMEAssembler.assemble(sample.files.getValue(sample.entryFile))
    val program = requireNotNull(assembled.program) { assembled.error ?: "SdM-E assembly failed." }

    val result = SdMEVirtualMachine.run(program)

    assertTrue(result.steps > 0)
    assertTrue(result.output.isNotEmpty())
  }

  @Test
  fun sdMachineProgramsUseTheSeparateBoundedVm() {
    val assembled = SdMAssembler.assemble(
      """
        sta main
        *m
        mv r1,5
        pt r1
        hl
        :&
        ed
      """.trimIndent(),
    )
    val program = requireNotNull(assembled.program) { assembled.error ?: "SdM assembly failed." }

    val result = SdMVirtualMachine.run(program)

    assertTrue(result.steps > 0)
    assertTrue(result.output.isNotEmpty())
  }
}
