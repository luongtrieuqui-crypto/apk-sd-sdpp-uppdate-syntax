package com.example

import com.example.sdide.data.CurriculumExamples
import com.example.sdide.engine.SdIdeEngine
import com.example.sdide.engine.SdRegisterNames
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class SdCustomRegistersTest {
  @Test
  fun latestRegisterCurriculumSampleRuns() {
    val sample = CurriculumExamples.samples.single { it.id == "ch21_registers_aac" }
    val execution = SdIdeEngine.runProgram(sample.entryFile, sample.files)

    assertTrue(execution.diagnostics.joinToString("\n") { it.format() }, execution.success)
  }

  @Test
  fun acceptsCustomNamesAndRunsMoreThanFourRegisters() {
    val source = """
      ssta {
          #{ #sdbin: 0Ax[1], 0Bx[2], 0Cx[3], 0Dx[4], work_x1[40] # }#
          #{ #sdbin: work_x1[work_x1 + 2] # }#
          :p > sdppbin: int result = nx{work_x1, 0Ax, 0Bx, 0Cx, 0Dx} $
          ref* result $:
      } ##
    """.trimIndent()

    val compilation = SdIdeEngine.compileAndCheck("registers.sdpp", mapOf("registers.sdpp" to source))
    assertFalse(compilation.diagnostics.joinToString("\n") { it.format() }, compilation.hasErrors)

    val execution = SdIdeEngine.runProgram("registers.sdpp", mapOf("registers.sdpp" to source))
    assertTrue(execution.diagnostics.joinToString("\n") { it.format() }, execution.success)
    assertEquals(42L, execution.exitCode)
    assertNotNull(execution.finalSnapshot?.registers?.firstOrNull { it.name == "work_x1" })
    assertTrue(compilation.cSourceCode.orEmpty().contains("sdide_register_value(\"work_x1\")"))
  }

  @Test
  fun generatedCCompilesAndExecutesCustomRegistersWhenACompilerIsAvailable() {
    val compiler = listOf("clang", "cc", "gcc").firstOrNull { command ->
      runCatching {
        ProcessBuilder(command, "--version").redirectErrorStream(true).start().waitFor() == 0
      }.getOrDefault(false)
    }
    assumeTrue("A host C compiler is not installed.", compiler != null)
    val compilerCommand = compiler ?: return

    val source = """
      ssta {
          #{ #sdbin: work_x1[40] # }#
          #{ #sdbin: work_x1[work_x1 + 2] # }#
          :p > sdppbin: int result = nx{work_x1} $
          ref* result $:
      } ##
    """.trimIndent()
    val compilation = SdIdeEngine.compileAndCheck("native-register.sdpp", mapOf("native-register.sdpp" to source))
    assertFalse(compilation.diagnostics.joinToString("\n") { it.format() }, compilation.hasErrors)
    val cSource = compilation.cSourceCode ?: throw AssertionError("Expected generated C source.")

    val directory = Files.createTempDirectory("sd-register-native-test")
    val cFile = directory.resolve("program.c")
    val executable = directory.resolve(if (System.getProperty("os.name").startsWith("Windows")) "program.exe" else "program")
    try {
      Files.writeString(cFile, cSource)
      val build = ProcessBuilder(
        compilerCommand,
        "-std=c99",
        cFile.toString(),
        "-o",
        executable.toString(),
      ).redirectErrorStream(true).start()
      val buildOutput = build.inputStream.bufferedReader().use { it.readText() }
      assertEquals(buildOutput, 0, build.waitFor())

      val run = ProcessBuilder(executable.toString()).start()
      run.inputStream.close()
      run.errorStream.close()
      assertEquals(42, run.waitFor())
    } finally {
      Files.deleteIfExists(executable)
      Files.deleteIfExists(cFile)
      Files.deleteIfExists(directory)
    }
  }

  @Test
  fun validatesCustomRegisterNamingConvention() {
    assertTrue(SdRegisterNames.isValid("0Ax"))
    assertTrue(SdRegisterNames.isValid("0Working_x"))
    assertTrue(SdRegisterNames.isValid("work_x1"))
    assertTrue(SdRegisterNames.isValid("cacheSlot_x42"))
    assertFalse(SdRegisterNames.isValid("0Working"))
    assertFalse(SdRegisterNames.isValid("0bad-namex"))
    assertFalse(SdRegisterNames.isValid("work_x"))
    assertFalse(SdRegisterNames.isValid("work_xabc"))
  }

  @Test
  fun enforcesRegisterBlockLimitAt256Entries() {
    fun sourceWithRegisterCount(count: Int): String {
      val names = (1..count).joinToString(", ") { "0R${it}x" }
      val loads = (1..count).joinToString(", ") { "0R${it}x[$it]" }
      return "ssta { #{ #sdbin: $loads #}# :p > sdppbin: nx{$names} $ } ##"
    }

    val accepted = SdIdeEngine.compileAndCheck(
      "register-limit.sdpp",
      mapOf("register-limit.sdpp" to sourceWithRegisterCount(256)),
    )
    assertFalse(accepted.diagnostics.joinToString("\n") { it.format() }, accepted.hasErrors)

    val rejected = SdIdeEngine.compileAndCheck(
      "register-limit.sdpp",
      mapOf("register-limit.sdpp" to sourceWithRegisterCount(257)),
    )
    assertTrue(rejected.diagnostics.joinToString("\n") { it.format() }, rejected.hasErrors)
    assertTrue(rejected.diagnostics.any { it.code == "E221" })
  }
}
