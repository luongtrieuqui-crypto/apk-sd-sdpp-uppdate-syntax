package com.example

import com.example.sdide.engine.SdIdeEngine
import com.example.sdide.data.CurriculumExamples
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SdForeignCodeTest {
  @Test
  fun chapter41SampleCompilesAndProducesBothLanguageSources() {
    val sample = CurriculumExamples.samples.single { it.id == "ch41_foreign_blocks" }
    val compilation = SdIdeEngine.compileAndCheck(sample.entryFile, sample.files)

    assertFalse(compilation.diagnostics.joinToString { it.format() }, compilation.hasErrors)
    assertTrue(compilation.cSourceCode.orEmpty().contains("cong(20LL, 22LL)"))
    assertTrue(compilation.foreignSources["SdForeignJava.java"].orEmpty().contains("public static long cong"))
  }

  @Test
  fun cExportIsTypeCheckedIncludedInC99AndNeverFalselyRunByTheInterpreter() {
    val source = """
      %C
      // sd export: int add(int left, int right)
      int64_t add(int64_t left, int64_t right) {
        return left + right;
      }
      %endC
      sta(main){
        iid: ref* C.add(20 ' 22) ed
      }
    """.trimIndent()
    val compilation = SdIdeEngine.compileAndCheck("foreign.sd", mapOf("foreign.sd" to source))

    assertFalse(compilation.diagnostics.joinToString { it.format() }, compilation.hasErrors)
    assertTrue(compilation.cSourceCode.orEmpty().contains("int64_t add(int64_t left, int64_t right)"))
    assertTrue(compilation.cSourceCode.orEmpty().contains("add(20LL, 22LL)"))
    assertTrue(compilation.foreignSources["SdForeignC.c"].orEmpty().contains("// sd export: int add"))

    val execution = SdIdeEngine.runProgram("foreign.sd", mapOf("foreign.sd" to source))
    assertFalse(execution.success)
    assertEquals("E502", execution.diagnostics.last().code)
  }

  @Test
  fun javaExportIsGeneratedSeparatelyAndSameNamesRemainLanguageQualified() {
    val source = """
      %C
      // sd export: int value()
      int64_t value(void) { return 1; }
      %endC
      %Java
      // sd export: int value()
      public static long value() { return 2L; }
      %endJava
      sta(main){
        iid: ref* C.value() ed
      }
    """.trimIndent()
    val compilation = SdIdeEngine.compileAndCheck("both.sd", mapOf("both.sd" to source))

    assertFalse(compilation.diagnostics.joinToString { it.format() }, compilation.hasErrors)
    assertTrue(compilation.cSourceCode.orEmpty().contains("value()"))
    val javaSource = compilation.foreignSources["SdForeignJava.java"].orEmpty()
    assertTrue(javaSource.contains("public final class SdForeignJava"))
    assertTrue(javaSource.contains("public static long value()"))

    val javaCall = source.replace("C.value()", "Java.value()")
    val javaCompilation = SdIdeEngine.compileAndCheck("both.sd", mapOf("both.sd" to javaCall))
    assertNull(javaCompilation.cSourceCode)
    assertTrue(javaCompilation.cExportIssue.orEmpty().contains("JNI"))
    assertTrue(javaCompilation.foreignSources.containsKey("SdForeignJava.java"))
  }

  @Test
  fun genericLanguageDirectiveSupportsCAndJavaWithMatchingTerminator() {
    val source = """
      %language C
      // sd export: int add(int left, int right)
      int64_t add(int64_t left, int64_t right) { return left + right; }
      %endlanguage
      %language Java
      // sd export: int twice(int value)
      public static long twice(long value) { return value * 2; }
      %endlanguage
      sta(main){
        iid: ref* C.add(20 ' 22) ed
      }
    """.trimIndent()

    val compilation = SdIdeEngine.compileAndCheck("language.sd", mapOf("language.sd" to source))

    assertFalse(compilation.diagnostics.joinToString { it.format() }, compilation.hasErrors)
    assertTrue(compilation.cSourceCode.orEmpty().contains("add(20LL, 22LL)"))
    assertTrue(compilation.foreignSources["SdForeignJava.java"].orEmpty().contains("twice"))

    val wrongEnd = source.replace("%endlanguage", "%endC")
    val boundaryError = SdIdeEngine.compileAndCheck("language.sd", mapOf("language.sd" to wrongEnd))
    assertTrue(boundaryError.diagnostics.any { it.code == "E223" })
  }

  @Test
  fun checksForeignSignaturesAndRejectsDuplicateExports() {
    val wrongType = """
      %C
      // sd export: int add(int left)
      int64_t add(int64_t left) { return left; }
      %endC
      sta(main){
        iid: ref* C.add(true) ed
      }
    """.trimIndent()
    val typeResult = SdIdeEngine.compileAndCheck("types.sd", mapOf("types.sd" to wrongType))
    assertTrue(typeResult.diagnostics.any { it.code == "E303" })

    val duplicate = """
      %C
      // sd export: int value()
      int64_t value(void) { return 1; }
      %endC
      %C
      // sd export: int value()
      int64_t value_again(void) { return 2; }
      %endC
      sta(main){ iid: ref* 0 ed }
    """.trimIndent()
    val duplicateResult = SdIdeEngine.compileAndCheck("duplicate.sd", mapOf("duplicate.sd" to duplicate))
    assertTrue(duplicateResult.diagnostics.any { it.code == "E302" })
  }

  @Test
  fun distinguishesDirectivesFromModuloAndSdCommentsAndReportsBrokenBoundaries() {
    val source = """
      \\*
      %C
      int notForeign(void) { return 0; }
      %endC
      *\\
      sta(main){ iid: ref* 9 % 4 ed }
    """.trimIndent()
    val compilation = SdIdeEngine.compileAndCheck("percent.sd", mapOf("percent.sd" to source))
    assertFalse(compilation.diagnostics.joinToString { it.format() }, compilation.hasErrors)
    assertTrue(compilation.foreignSources.isEmpty())

    val mismatched = """
      %C
      int value(void) { return 0; }
      %endJava
      sta(main){ iid: ref* 0 ed }
    """.trimIndent()
    val boundaryResult = SdIdeEngine.compileAndCheck("boundary.sd", mapOf("boundary.sd" to mismatched))
    assertTrue(boundaryResult.diagnostics.any { it.code == "E223" })

    val unsupported = """
      %Python
      x = 1
      %endPython
      sta(main){ iid: ref* 0 ed }
    """.trimIndent()
    val languageResult = SdIdeEngine.compileAndCheck("unsupported.sd", mapOf("unsupported.sd" to unsupported))
    assertTrue(languageResult.diagnostics.any { it.code == "E223" })
  }
}
