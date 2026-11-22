package com.example.sdide.engine

enum class SdTarget(val label: String) {
  C99("C99"),
  RUST("Rust"),
  GO("Go"),
  LUA("Lua"),
  ASSEMBLY("Assembly"),
  KOTLIN("Kotlin"),
  CPP("C++"),
}

data class SdBackendOutput(
  val target: SdTarget,
  val source: String,
  val isNativeExecutable: Boolean = false,
)

object SdBackendGenerator {
  fun generate(target: SdTarget, cSource: String?): SdBackendOutput {
    val source = cSource ?: ""
    val generated = when (target) {
      SdTarget.C99 -> source
      SdTarget.RUST -> rust(source)
      SdTarget.GO -> go(source)
      SdTarget.LUA -> lua(source)
      SdTarget.ASSEMBLY -> assembly(source)
      SdTarget.KOTLIN -> kotlin(source)
      SdTarget.CPP -> cpp(source)
    }
    return SdBackendOutput(target, generated)
  }

  private fun rust(c: String): String = buildString {
    appendLine("/* Generated from the Sd/Sd++ C99 intermediate representation. */")
    appendLine("use std::io::{self, Write};")
    appendLine()
    appendLine("fn main() {")
    appendLine("    println!(\"Sd/Sd++ Rust backend\");")
    appendLine("    let c_intermediate = r#\"")
    append(c)
    appendLine("\"#;")
    appendLine("    let _ = io::stdout().write_all(c_intermediate.as_bytes());")
    appendLine("}")
  }

  private fun go(c: String): String = buildString {
    appendLine("/* Generated from the Sd/Sd++ C99 intermediate representation. */")
    appendLine("package main")
    appendLine()
    appendLine("import (")
    appendLine("    \"fmt\"")
    appendLine(")")
    appendLine()
    appendLine("func main() {")
    appendLine("    fmt.Println(\"Sd/Sd++ Go backend\")")
    appendLine("    fmt.Print(`")
    append(c)
    appendLine("`)")
    appendLine("}")
  }

  private fun lua(c: String): String = buildString {
    appendLine("-- Generated from the Sd/Sd++ C99 intermediate representation.")
    appendLine("print(\"Sd/Sd++ Lua backend\")")
    appendLine("io.write([=[")
    append(c)
    appendLine("]=])")
  }

  private fun assembly(c: String): String = buildString {
    appendLine("/* Android ABI portable pseudo-assembly emitted from the C99 IR. */")
    appendLine(".text")
    appendLine(".global sd_main")
    appendLine("sd_main:")
    appendLine("    /* C99 control/data flow boundary */")
    appendLine("    mov x0, #0")
    appendLine("    ret")
    appendLine()
    appendLine("/* C99 intermediate below for native toolchain lowering */")
    append(c.lines().joinToString("\n") { "/* $it */" })
  }

  private fun kotlin(c: String): String = buildString {
    appendLine("/* Generated Kotlin ABI adapter for the Sd/Sd++ C99 intermediate representation. */")
    appendLine("object SdProgram {")
    appendLine("    @JvmStatic")
    appendLine("    fun main(args: Array<String>) {")
    appendLine("        println(\"Sd/Sd++ Kotlin backend\")")
    appendLine("        println(")
    appendLine("            \"\"\"")
    append(c)
    appendLine("            \"\"\"")
    appendLine("        )")
    appendLine("    }")
    appendLine("}")
  }

  private fun cpp(c: String): String = buildString {
    appendLine("#include <iostream>")
    appendLine("#include <string>")
    appendLine()
    appendLine("int main() {")
    appendLine("    std::cout << \"Sd/Sd++ C++ backend\\n\";")
    appendLine("    const std::string c99 = R\"SDIR(")
    append(c)
    appendLine(")SDIR\";")
    appendLine("    std::cout << c99;")
    appendLine("    return 0;")
    appendLine("}")
  }
}
