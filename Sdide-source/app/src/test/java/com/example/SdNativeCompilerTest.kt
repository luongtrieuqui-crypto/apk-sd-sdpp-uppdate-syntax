package com.example

import com.example.sdide.engine.SdIdeEngine
import com.example.sdide.engine.SdNativeCompiler
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SdNativeCompilerTest {
  @Test
  fun nativeIrIsProducedDirectlyFromAst() {
    val code = """
      imp*ioprt.ed
      sta(main){
          iid: sta(int x) => edt: sta(x = 7) ed
          iid: sta(pri) => "x=/d{x}" ed
          iid: ref* 0 ed
      }
    """.trimIndent()
    val result = SdIdeEngine.compileAndCheck("native.sd", mapOf("native.sd" to code))
    assertFalse(result.hasErrors)
    val native = SdNativeCompiler.compile(result.unit!!, "native.sd")
    val ir = native.disassemble()
    val wordCode = native.wordCode()
    assertTrue(ir.contains(".module native.sd"))
    assertTrue(ir.contains("LOCAL"))
    assertTrue(ir.contains("PRINT"))
    assertTrue(ir.contains("RETURN"))
    assertTrue(wordCode.contains("ENTRY"))
  }
}
