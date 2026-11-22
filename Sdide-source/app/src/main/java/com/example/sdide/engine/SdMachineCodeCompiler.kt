package com.example.sdide.engine

enum class SdMachineTarget(
  val abi: String,
  val label: String,
) {
  ARM64("arm64-v8a", "ARM64"),
  ARM32("armeabi-v7a", "ARMv7"),
  X86_64("x86_64", "x86-64"),
  X86("x86", "x86"),
  ;

  companion object {
    fun forAndroidAbi(abi: String?): SdMachineTarget =
      entries.firstOrNull { it.abi == abi } ?: ARM64
  }
}

data class SdMachineCodeModule(
  val target: SdMachineTarget,
  val returnValue: Long,
  val bytes: ByteArray,
) {
  fun hexDump(): String = buildString {
    appendLine("; Sd machine code: ${target.label} (${target.abi})")
    appendLine("; Raw function bytes; returns $returnValue")
    appendLine("; This output is not an ELF/shared library and is not loaded by the APK")
    bytes.forEachIndexed { index, byte ->
      if (index % 8 == 0) append("%04X  ".format(index))
      append("%02X ".format(byte.toInt() and 0xFF))
      if (index % 8 == 7 || index == bytes.lastIndex) appendLine()
    }
  }
}

data class SdMachineCodeCompileResult(
  val module: SdMachineCodeModule? = null,
  val error: String? = null,
)

object SdMachineCodeCompiler {
  fun compile(unit: SdCompilationUnit, target: SdMachineTarget): SdMachineCodeCompileResult {
    val program = when (unit) {
      is SdCompilationUnit.SingleProgram -> unit.program
      is SdCompilationUnit.SdAllProgram ->
        return SdMachineCodeCompileResult(error = "Mã máy hiện chưa hỗ trợ chương trình .sdall.")
    }
    if (program.imports.isNotEmpty() ||
      program.globals.isNotEmpty() ||
      program.structs.isNotEmpty() ||
      program.functions.isNotEmpty() ||
      program.voids.isNotEmpty() ||
      program.aacMilestones.isNotEmpty() ||
      program.defks.isNotEmpty() ||
      program.defineRenames.isNotEmpty()
    ) {
      return SdMachineCodeCompileResult(
        error = "Backend mã máy hiện chỉ hỗ trợ chương trình độc lập không có thư viện, biến toàn cục hoặc hàm phụ.",
      )
    }

    val returnStmt = program.mainBody.singleOrNull() as? Stmt.RefStmt
      ?: return SdMachineCodeCompileResult(
        error = "Backend mã máy hiện chỉ hỗ trợ main gồm một lệnh trả về biểu thức số nguyên hằng. " +
          "Có thể chạy chương trình đầy đủ bằng nút Chạy.",
      )
    val returnValue = evaluateIntegerConstant(returnStmt.value)
      ?: return SdMachineCodeCompileResult(
        error = "Biểu thức trả về chưa thể biên dịch thành mã máy tĩnh. " +
          "Có thể chạy chương trình đầy đủ bằng nút Chạy.",
      )
    val bytes = try {
      encodeReturn(returnValue, target)
    } catch (e: IllegalArgumentException) {
      return SdMachineCodeCompileResult(error = e.message ?: "Giá trị không được hỗ trợ cho ${target.label}.")
    }
    return SdMachineCodeCompileResult(SdMachineCodeModule(target, returnValue, bytes))
  }

  private fun evaluateIntegerConstant(expr: Expr): Long? {
    return when (expr) {
      is Expr.IntLit -> expr.value
      is Expr.UnaryExpr -> {
        val value = evaluateIntegerConstant(expr.operand) ?: return null
        when (expr.op) {
          "+" -> value
          "-" -> if (value == Long.MIN_VALUE) null else -value
          else -> null
        }
      }
      is Expr.BinaryExpr -> {
        val left = evaluateIntegerConstant(expr.left) ?: return null
        val right = evaluateIntegerConstant(expr.right) ?: return null
        try {
          when (expr.op) {
            "+" -> Math.addExact(left, right)
            "-" -> Math.subtractExact(left, right)
            "*" -> Math.multiplyExact(left, right)
            "/" -> if (right == 0L || (left == Long.MIN_VALUE && right == -1L)) null else left / right
            "%" -> if (right == 0L) null else left % right
            else -> null
          }
        } catch (_: ArithmeticException) {
          null
        }
      }
      else -> null
    }
  }

  private fun encodeReturn(value: Long, target: SdMachineTarget): ByteArray = when (target) {
    SdMachineTarget.ARM64 -> encodeArm64Return(value)
    SdMachineTarget.ARM32 -> encodeArm32Return(value)
    SdMachineTarget.X86_64 -> byteArrayOf(0x48, 0xB8.toByte()) + littleEndian(value, 8) + byteArrayOf(0xC3.toByte())
    SdMachineTarget.X86 -> {
      require(value in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()) {
        "Giá trị trả về vượt phạm vi thanh ghi 32-bit của x86."
      }
      byteArrayOf(0xB8.toByte()) + littleEndian(value, 4) + byteArrayOf(0xC3.toByte())
    }
  }

  private fun encodeArm64Return(value: Long): ByteArray {
    val chunks = (0..3).map { shift -> ((value ushr (shift * 16)) and 0xFFFF).toInt() }
    val first = chunks.indexOfFirst { it != 0 }.let { if (it < 0) 0 else it }
    val words = mutableListOf(0xD2800000.toInt() or (first shl 21) or (chunks[first] shl 5))
    for (shift in first + 1..3) {
      if (chunks[shift] != 0) {
        words += 0xF2800000.toInt() or (shift shl 21) or (chunks[shift] shl 5)
      }
    }
    words += 0xD65F03C0.toInt()
    return words.flatMap(::littleEndianWord).toByteArray()
  }

  private fun encodeArm32Return(value: Long): ByteArray {
    require(value in Int.MIN_VALUE.toLong()..0xFFFF_FFFFL) {
      "Giá trị trả về vượt phạm vi thanh ghi 32-bit của ARMv7."
    }
    val bits = value.toInt()
    val low = bits and 0xFFFF
    val high = bits ushr 16
    val words = listOf(
      0xE3000000.toInt() or ((low and 0xF000) shl 4) or (low and 0x0FFF),
      0xE3400000.toInt() or ((high and 0xF000) shl 4) or (high and 0x0FFF),
      0xE12FFF1E.toInt(),
    )
    return words.flatMap(::littleEndianWord).toByteArray()
  }

  private fun littleEndian(value: Long, byteCount: Int): ByteArray =
    ByteArray(byteCount) { index -> (value ushr (index * 8)).toByte() }

  private fun littleEndianWord(word: Int): List<Byte> =
    (0..3).map { shift -> (word ushr (shift * 8)).toByte() }
}
