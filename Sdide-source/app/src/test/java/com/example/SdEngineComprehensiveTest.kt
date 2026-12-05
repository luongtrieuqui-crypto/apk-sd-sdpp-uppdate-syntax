package com.example

import com.example.sdide.data.CurriculumExamples
import com.example.sdide.engine.DiagnosticSeverity
import com.example.sdide.engine.QueueStdinProvider
import com.example.sdide.engine.SdIdeEngine
import com.example.sdide.engine.SdMEAssembler
import com.example.sdide.engine.SdMEVirtualMachine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SdEngineComprehensiveTest {

  private fun runSingle(
    code: String,
    fileName: String = "test.sd",
    stdin: List<String> = emptyList(),
  ) = SdIdeEngine.runProgram(
    mainFileName = fileName,
    projectFiles = mapOf(fileName to code),
    stdinProvider = QueueStdinProvider(stdin),
  )

  private fun hasCode(diags: List<com.example.sdide.engine.SdDiagnostic>, code: String): Boolean =
    diags.any { it.code == code }

  @Test
  fun testV11RepeatStopNextAndResult() {
    val result = runSingle(
      """
      ssta {
          imp*ioprt.$
          iptedt.int x = 0 $
          iptedt.int work = 0 $
          ids.repeat(max: 5) => rpr sta() {
              x = x + 1 $
              nxt[x == 2] $
              work = work + 1 $
              stp[x == 3] $
          } cdn.rpr(x >= 4) $
          ids.pri: rpr.count $
          ids.pri: rpr.why $
          ids.pri: work $
          ref*0 $
      } ##
      """.trimIndent(),
      fileName = "repeat.sdpp",
    )

    assertTrue(result.diagnostics.joinToString { it.format() }, result.success)
    assertEquals("3\nstp\n2\n", result.output)
    assertTrue(result.cExportIssue?.contains("ids.repeat") == true)
  }

  @Test
  fun testV11RepeatMinimumAndCondition() {
    val result = runSingle(
      """
      ssta {
          imp*ioprt.$
          iptedt.int count = 0 $
          ids.repeat(3) => rpr sta() {
              count = count + 1 $
          } cdn.rpr(count >= 1) $
          ids.pri: rpr.count $
          ids.pri: rpr.why $
          ref*0 $
      } ##
      """.trimIndent(),
      fileName = "repeat_min.sdpp",
    )

    assertTrue(result.diagnostics.joinToString { it.format() }, result.success)
    assertEquals("3\ncdn\n", result.output)
  }

  @Test
  fun testV11RepeatAfterBoundAllowsOneExtraTurn() {
    val result = runSingle(
      """
      ssta {
          imp*ioprt.$
          iptedt.int count = 0 $
          ids.repeat(after: 2) => rpr sta() {
              count = count + 1 $
          } cdn.rpr(count >= 99) $
          ids.pri: rpr.count $
          ids.pri: rpr.why $
          ref*0 $
      } ##
      """.trimIndent(),
      fileName = "repeat_after.sdpp",
    )

    assertTrue(result.diagnostics.joinToString { it.format() }, result.success)
    assertEquals("3\nmax\n", result.output)
  }

  @Test
  fun testV11ZeroMinimumWithNoConditionRunsZeroTurns() {
    val result = runSingle(
      """
      ssta {
          imp*ioprt.$
          ids.repeat(0) => rpr sta() {
          } cdn.rpr() $
          ids.pri: rpr.count $
          ids.pri: rpr.why $
          ref*0 $
      } ##
      """.trimIndent(),
      fileName = "repeat_zero.sdpp",
    )

    assertTrue(result.diagnostics.joinToString { it.format() }, result.success)
    assertEquals("0\nmax\n", result.output)
  }

  @Test
  fun testV11RepeatHardIterationLimit() {
    val result = runSingle(
      """
      ssta {
          ids.repeat(65537) => rpr sta() {
          } cdn.rpr() $
          ref*0 $
      } ##
      """.trimIndent(),
      fileName = "repeat_limit.sdpp",
    )

    assertFalse(result.success)
    assertTrue(result.diagnostics.joinToString { it.format() }, hasCode(result.diagnostics, "E415"))
  }

  @Test
  fun testV11RepeatCurriculumSampleAndNativeIr() {
    val sample = CurriculumExamples.samples.first { it.id == "ch34_repeat" }
    val result = runSingle(sample.files.getValue(sample.entryFile), sample.entryFile)
    assertTrue(result.diagnostics.joinToString { it.format() }, result.success)
    assertEquals("So luot\n5\nLy do\nstp\nViec da lam\n4\n", result.output)

    val (native, diagnostics) = SdIdeEngine.compileNative(sample.entryFile, sample.files)
    assertTrue(diagnostics.joinToString { it.format() }, diagnostics.none { it.severity == DiagnosticSeverity.ERROR })
    val ir = native?.disassemble().orEmpty()
    assertTrue(ir, ir.contains("REPEAT_BEGIN"))
    assertTrue(ir, ir.contains("REPEAT_STOP"))
    assertTrue(ir, ir.contains("REPEAT_CONTINUE"))
  }

  @Test
  fun testAllCurriculumSamplesExceptIntentionalBugHunt() {
    for (sample in CurriculumExamples.samples) {
      val res = SdIdeEngine.runProgram(
        mainFileName = sample.entryFile,
        projectFiles = sample.files,
      )
      if (sample.id == "ch9_bughunt") {
        assertFalse("ch9_bughunt should fail with diagnostics", res.success)
        assertTrue(res.diagnostics.any { it.severity == DiagnosticSeverity.ERROR })
      } else if (sample.id == "ch41_foreign_blocks") {
        assertFalse("foreign exports are not executed by the interpreter", res.success)
        assertTrue(hasCode(res.diagnostics, "E502"))
        assertTrue("foreign sample should still generate C99", !res.cSourceCode.isNullOrBlank())
      } else if (sample.id == "ch32_sdme_relative_loop") {
        val program = SdMEAssembler.assemble(sample.files.getValue(sample.entryFile)).program
          ?: throw AssertionError("SdM-E sample failed to assemble")
        assertEquals(listOf(15), SdMEVirtualMachine.run(program).output)
      } else if (sample.id in setOf("ch35_nclean", "ch36_numeric_error_refs", "ch37_lenient_mode", "ch38_enum_match")) {
        assertTrue(
          "Sample '${sample.id}' must report C99 support or a clear export limitation",
          !res.cSourceCode.isNullOrBlank() || !res.cExportIssue.isNullOrBlank(),
        )
      } else {
        assertTrue(
          "Sample '${sample.id}' failed with: ${res.diagnostics.joinToString { it.format() }}",
          res.success,
        )
        assertTrue("Sample '${sample.id}' should produce output", res.output.isNotBlank())
        if (sample.id == "ch34_repeat") {
          assertTrue("repeat C-export limitation should be explicit", res.cExportIssue?.contains("ids.repeat") == true)
        } else {
          assertTrue("Sample '${sample.id}' should produce C99 code", !res.cSourceCode.isNullOrBlank())
        }
      }
    }
  }

  @Test
  fun testV11Chapter35To38Samples() {
    val expectedOutputs = mapOf(
      "ch35_nclean" to "nclean da giai phong bo nho\n",
      "ch36_numeric_error_refs" to "0\n401\n36\nb\n3\n256\n",
      "ch38_enum_match" to "running\n",
    )
    for ((sampleId, output) in expectedOutputs) {
      val sample = CurriculumExamples.samples.first { it.id == sampleId }
      val result = runSingle(sample.files.getValue(sample.entryFile), sample.entryFile)
      assertTrue("$sampleId: ${result.diagnostics.joinToString { it.format() }}", result.success)
      assertEquals(sampleId, output, result.output)
    }

    val lenient = CurriculumExamples.samples.first { it.id == "ch37_lenient_mode" }
    val result = runSingle(lenient.files.getValue(lenient.entryFile), lenient.entryFile)
    assertTrue("ch37_lenient_mode: ${result.diagnostics.joinToString { it.format() }}", result.success)
    assertEquals("5\n", result.output)
    assertTrue(result.diagnostics.any { it.code == "W303" })
    assertTrue(result.diagnostics.any { it.code == "W307" })
    assertTrue(result.diagnostics.any { it.code == "W311" })
  }

  @Test
  fun strictRepeatWithoutExplicitOuterBoundKeepsW309AsAWarning() {
    val result = SdIdeEngine.compileAndCheck(
      "repeat_warning.sdpp",
      mapOf(
        "repeat_warning.sdpp" to """
        ssta {
            imp*ioprt.$
            ids.repeat(1) => rpr sta() {
            } cdn.rpr(false) $
            ids.pri: rpr.count $
            ref*0 $:
        } ##
        """.trimIndent(),
      ),
    )

    assertFalse(result.diagnostics.joinToString { it.format() }, result.hasErrors)
    assertTrue(result.diagnostics.any { it.code == "W309" && it.severity == DiagnosticSeverity.WARNING })
  }

  @Test
  fun ncleanStrictLeakFailsButLenientModeReclaimsAndWarns() {
    fun source(mode: String) = """
      ssta {
          ids.mode: $mode $
          imp*ioprt.$
          imp*mem.$
          idsMemor.clr: make.dta{ p = sta.alloc(8) }, space.local{}, ed.last{} [
              p[0] = 1 $
          ] cln $
          ids.pri: "continued" $
          ref*0 $:
      } ##
    """.trimIndent()

    val strict = runSingle(source("strict"), "strict_nclean.sdpp")
    assertFalse(strict.success)
    assertTrue(hasCode(strict.diagnostics, "E412"))

    val lenient = runSingle(source("lenient"), "lenient_nclean.sdpp")
    assertTrue(lenient.diagnostics.joinToString { it.format() }, lenient.success)
    assertEquals("continued\n", lenient.output)
    assertTrue(lenient.diagnostics.any { it.code == "W302" })
    assertTrue(lenient.finalSnapshot?.heapBlocks.isNullOrEmpty())
  }

  @Test
  fun boundedIntsAndFloatToIntConversionsFollowExecutionMode() {
    val strictBound = runSingle(
      """
      ssta {
          int(3) value = 9 $
          ref*0 $:
      } ##
      """.trimIndent(),
      "strict_int_bound.sdpp",
    )
    assertFalse(strictBound.success)
    assertTrue(hasCode(strictBound.diagnostics, "E410"))

    val lenientBound = runSingle(
      """
      ssta {
          ids.mode: lenient $
          imp*ioprt.$
          int(3) value = 9 $
          ids.pri: value $
          ref*0 $:
      } ##
      """.trimIndent(),
      "lenient_int_bound.sdpp",
    )
    assertTrue(lenientBound.diagnostics.joinToString { it.format() }, lenientBound.success)
    assertEquals("8\n", lenientBound.output)
    assertTrue(lenientBound.diagnostics.any { it.code == "W306" })

    val strictCast = runSingle(
      """
      ssta {
          iptedt.int value = 2.7 $
          ref*0 $:
      } ##
      """.trimIndent(),
      "strict_float_cast.sdpp",
    )
    assertFalse(strictCast.success)
    assertTrue(hasCode(strictCast.diagnostics, "E303"))

    val lenientCast = runSingle(
      """
      ssta {
          ids.mode: lenient $
          imp*ioprt.$
          iptedt.int value = 2.7 $
          ids.pri: value $
          ref*0 $:
      } ##
      """.trimIndent(),
      "lenient_float_cast.sdpp",
    )
    assertTrue(lenientCast.diagnostics.joinToString { it.format() }, lenientCast.success)
    assertEquals("2\n", lenientCast.output)
    assertTrue(lenientCast.diagnostics.any { it.code == "W304" })
  }

  @Test
  fun lenientEnumMatchReportsUnmatchedValueAndConstMutationIsRejected() {
    val unmatched = runSingle(
      """
      ssta {
          ids.mode: lenient $
          imp*ioprt.$
          enum State { idle ' done } $
          State current = State.done $
          ids.match(current) {
              when State.idle {
                  ids.pri: "idle" $
              }
          } $
          ref*0 $:
      } ##
      """.trimIndent(),
      "lenient_match.sdpp",
    )
    assertTrue(unmatched.diagnostics.joinToString { it.format() }, unmatched.success)
    assertTrue(unmatched.diagnostics.any { it.code == "W310" })

    val constantWrite = runSingle(
      """
      ssta {
          const int value = 1 $
          value = 2 $
          ref*0 $:
      } ##
      """.trimIndent(),
      "const_write.sdpp",
    )
    assertFalse(constantWrite.success)
    assertTrue(hasCode(constantWrite.diagnostics, "E308"))
  }

  @Test
  fun testStringSlashSlashAndE104() {
    val ok = runSingle(
      """
      imp*ioprt.ed
      sta(main){
          iid: sta(pri) => "Ti le 3//4 va//eDong moi" ed
          iid: ref* 0 ed
      }
      """.trimIndent(),
    )
    assertTrue(ok.diagnostics.joinToString { it.format() }, ok.success)
    assertEquals("Ti le 3/4 va\nDong moi\n", ok.output)

    val bad = runSingle(
      """
      imp*ioprt.ed
      sta(main){
          iid: sta(pri) => "Sai //x o day" ed
          iid: ref* 0 ed
      }
      """.trimIndent(),
    )
    assertFalse(bad.success)
    assertTrue(hasCode(bad.diagnostics, "E104"))
  }

  @Test
  fun testArrayPassByReferenceAndStructByValue() {
    val res = runSingle(
      """
      imp*ioprt.ed
      iid: sta(struct) => dta:
      sta Box{ int val }
      strt ed

      iid: sta(void) => unkw:
      sta modify(int arr[2] ' Box b){
          iid: sta(arr[0] = 99) ed
          iid: sta(b.val = 777) ed
      }
      void ed

      sta(main){
          iid: sta(int a[2]) => edt: sta(a = [1 ' 2]) ed
          iid: sta(Box bx) ed
          iid: sta(bx.val = 10) ed
          iid: call modify(a ' bx) ed
          iid: sta(pri) => "/d{a[0]}-/d{bx.val}" ed
          iid: ref* 0 ed
      }
      """.trimIndent(),
    )
    assertTrue(res.diagnostics.joinToString { it.format() }, res.success)
    assertEquals("99-10\n", res.output)
  }

  @Test
  fun testIptInteractiveStdinAndBoleanElse() {
    val res = runSingle(
      code = """
      imp*ioprt.ed
      sta(main){
          iid: sta(int diem) ed
          iid: sta(ipt) => edt: sta(diem) ed
          iid: sta(bolean) => cdn,tf:
          sta(diem >= 8){
              iid: sta(pri) => "Gioi" ed
          }
          sta(else){
              iid: sta(pri) => "Kha" ed
          }
          bln ed
          iid: ref* 0 ed
      }
      """.trimIndent(),
      stdin = listOf("9"),
    )
    assertTrue(res.diagnostics.joinToString { it.format() }, res.success)
    assertEquals("Gioi\n", res.output)
  }

  @Test
  fun testMirrorFirstAssignmentErrorE301() {
    // Ch 14 page 71: dem = dem + 1 on first use in *m must throw E301
    val res = runSingle(
      fileName = "mirror_err.sdpp",
      code = """
      ssta {
          imp*ioprt.$
          *m
              dem = dem + 1
          :&
          ref*0 $:
      } ##
      """.trimIndent(),
    )
    assertFalse(res.success)
    assertTrue(hasCode(res.diagnostics, "E301"))
  }

  @Test
  fun testHeapDoubleFreeE406AndOutOfBoundsE408() {
    val dblFree = runSingle(
      fileName = "heap1.sdpp",
      code = """
      ssta {
          imp*mem.$
          iptedt.ptr p = sta.alloc(2) $
          sta.free(p) $
          sta.free(p) $
          ref*0 $:
      } ##
      """.trimIndent(),
    )
    assertFalse(dblFree.success)
    assertTrue(hasCode(dblFree.diagnostics, "E406"))

    val oob = runSingle(
      fileName = "heap2.sdpp",
      code = """
      ssta {
          imp*mem.$
          iptedt.ptr p = sta.alloc(2) $
          *(p + 5) = 10 $
          sta.free(p) $
          ref*0 $:
      } ##
      """.trimIndent(),
    )
    assertFalse(oob.success)
    assertTrue(hasCode(oob.diagnostics, "E408"))
  }

  @Test
  fun strictCompilationRejectsWarningsWithoutProducingOutput() {
    val result = SdIdeEngine.compileAndCheck(
      "strict.sdpp",
      mapOf(
        "strict.sdpp" to """
        ssta {
            iptedt.int unused = 7 $
            ref*0 $:
        } ##
        """.trimIndent(),
      ),
    )

    assertTrue(result.hasErrors)
    assertTrue(hasCode(result.diagnostics, "W301"))
    assertTrue(result.diagnostics.all { it.severity == DiagnosticSeverity.ERROR })
    assertEquals(null, result.cSourceCode)
  }

  @Test
  fun lenientModeKeepsWarningsAsWarningsAndContinuesAfterAssert() {
    val source = """
      ssta {
          ids.mode: lenient $
          imp*ioprt.$
          iptedt.int unused = 7 $
          ids.assert: false $
          ids.pri: "continued" $
          ref*0 $:
      } ##
    """.trimIndent()

    val compiled = SdIdeEngine.compileAndCheck("lenient.sdpp", mapOf("lenient.sdpp" to source))
    assertFalse(compiled.diagnostics.joinToString { it.format() }, compiled.hasErrors)
    assertTrue(compiled.diagnostics.any { it.code == "W301" && it.severity == DiagnosticSeverity.WARNING })

    val run = runSingle(source, "lenient.sdpp")
    assertTrue(run.diagnostics.joinToString { it.format() }, run.success)
    assertEquals("continued\n", run.output)
    assertTrue(run.diagnostics.any { it.code == "W311" && it.severity == DiagnosticSeverity.WARNING })

    val missingModeTerminator = runSingle(
      """
      ssta {
          ids.mode: lenient
          ref*0 $:
      } ##
      """.trimIndent(),
      "missing_mode_terminator.sdpp",
    )
    assertFalse(missingModeTerminator.success)
    assertTrue(hasCode(missingModeTerminator.diagnostics, "E201"))
  }

  @Test
  fun memoryCollectionReclaimsOnlyUnreachableHeapBlocks() {
    val result = runSingle(
      fileName = "collect.sdpp",
      code = """
      ssta {
          imp*ioprt.$
          imp*mem.$
          iptedt.ptr<int> keep = sta.alloc(1) $
          *(keep) = 7 $
          mem.alloc(2) $
          iptedt.int reclaimed = mem.collect() $
          ids.pri: "/d{reclaimed}-/d{*(keep)}" $
          ref*0 $:
      } ##
      """.trimIndent(),
    )

    assertTrue(result.diagnostics.joinToString { it.format() }, result.success)
    assertEquals("2-7\n", result.output)
    assertTrue(result.finalSnapshot?.heapBlocks?.size == 1)
    assertEquals(null, result.cSourceCode)
    assertTrue(result.cExportIssue?.contains("mem.collect()") == true)
  }

  @Test
  fun testHardHaltE409AndRegisterE220AndE218() {
    val hardHalt = runSingle(
      fileName = "halt.sdpp",
      code = """
      ssta {
          imp*ioprt.$
          $$
          ref*0 $:
      } ##
      """.trimIndent(),
    )
    assertFalse(hardHalt.success)
    assertTrue(hasCode(hardHalt.diagnostics, "E409"))

    val unnullified = runSingle(
      fileName = "reg220.sdpp",
      code = """
      ssta {
          #{ #sdbin: 0Ax[7] # }#
          ref*0 $:
      } ##
      """.trimIndent(),
    )
    assertFalse(unnullified.success)
    assertTrue(hasCode(unnullified.diagnostics, "E220"))

    val borrowErr = runSingle(
      fileName = "reg218.sdpp",
      code = """
      ssta {
          imp*ioprt.$
          iptedt.int x = 5 $
          ids.pri: "/d{*m(x)}" $
          ref*0 $:
      } ##
      """.trimIndent(),
    )
    assertFalse(borrowErr.success)
    assertTrue(hasCode(borrowErr.diagnostics, "E218"))
  }

  @Test
  fun testSdAllStopAndWarningsW208AndW201() {
    val sdall = runSingle(
      fileName = "chain.sdall",
      code = """
      start ssta {
          imp*ioprt.$
          ids.pri: "1" $
      } ##
      ;
      stop ssta {
          imp*ioprt.$
          ids.pri: "2" $
      } ##
      ;
      on ssta {
          imp*ioprt.$
          ids.pri: "3" $
      } ##
      """.trimIndent(),
    )
    assertTrue(sdall.diagnostics.joinToString { it.format() }, sdall.success)
    assertEquals("1\n2\n", sdall.output)
    assertTrue(hasCode(sdall.diagnostics, "W208"))
  }

  @Test
  fun testCircularImportE211() {
    val res = SdIdeEngine.runProgram(
      mainFileName = "a.sd",
      projectFiles = mapOf(
        "a.sd" to "imp*b.ed\nsta(main){\niid: ref* 0 ed\n}",
        "b.sd" to "imp*a.ed\niid: sta(fn) => rtn:\nsta f() -> int{\niid: ref* 1 ed\n}\nfn ed",
      ),
    )
    assertFalse(res.success)
    assertTrue(hasCode(res.diagnostics, "E211"))
  }
}
