package com.example.sdide.engine

private const val SDME_MEMORY_SIZE = 4_096
private const val SDME_STEP_LIMIT = 100_000

data class SdMEProgram(
  val words: List<Int>,
  val sourceLines: List<Int>,
  val symbols: Map<String, Int>,
)

data class SdMEAssemblyResult(
  val program: SdMEProgram? = null,
  val error: String? = null,
)

data class SdMEExecutionResult(
  val output: List<Int>,
  val registers: List<Int>,
  val changedMemory: Map<Int, Int>,
  val steps: Int,
  val cycles: Int,
  val pc: Int,
)

class SdMERuntimeException(message: String) : RuntimeException(message)

object SdMEAssembler {
  private data class Item(
    val line: Int,
    val opcode: String,
    val operands: List<String>,
    val data: List<Int>? = null,
  )

  private val opcodes = mapOf(
    "nop" to 0x00,
    "mv" to 0x01,
    "mr" to 0x02,
    "ad" to 0x03,
    "sb" to 0x04,
    "an" to 0x05,
    "or" to 0x06,
    "xr" to 0x07,
    "nt" to 0x08,
    "sl" to 0x09,
    "sr" to 0x0A,
    "ai" to 0x0B,
    "ld" to 0x0C,
    "st" to 0x0D,
    "jm" to 0x0E,
    "jz" to 0x0F,
    "jn" to 0x10,
    "jl" to 0x11,
    "cl" to 0x12,
    "rt" to 0x13,
    "ps" to 0x14,
    "pp" to 0x15,
    "pt" to 0x16,
    "hl" to 0x17,
    "lh" to 0x18,
  )

  fun assemble(source: String): SdMEAssemblyResult {
    val items = mutableListOf<Item>()
    val symbols = linkedMapOf<String, Int>()
    var address = 0
    var inSegment = false
    var inMirror = false
    var sawMain = false

    fun fail(line: Int, message: String): Nothing =
      throw SdMEAssemblyException(line, message)

    fun defineLabel(name: String, line: Int) {
      if (!name.matches(Regex("[A-Za-z_][A-Za-z0-9_]*"))) fail(line, "Tên nhãn không hợp lệ: $name")
      if (address !in 0 until SDME_MEMORY_SIZE) fail(line, "Nhãn nằm ngoài bộ nhớ SdM-E 0..4095.")
      if (symbols.putIfAbsent(name, address) != null) fail(line, "Nhãn bị khai báo trùng: $name")
    }

    try {
      source.lineSequence().forEachIndexed { index, originalLine ->
        val lineNumber = index + 1
        var line = originalLine.substringBefore("//").trim()
        if (line.isEmpty()) return@forEachIndexed

        if (line.startsWith("ref*")) {
          if (inSegment) fail(lineNumber, "ref* phải nằm ngoài khung sta ... ed.")
          val directive = Regex("""ref\*\s*([A-Za-z_][A-Za-z0-9_]*)\s*:\s*([^:]+)\s*:\s*\$""")
            .matchEntire(line) ?: fail(lineNumber, "Cú pháp ref*: ref* tên : địa_chỉ : $")
          val value = parseNumber(directive.groupValues[2].trim())
            ?: fail(lineNumber, "Địa chỉ ref* không hợp lệ.")
          if (value !in 0 until SDME_MEMORY_SIZE.toLong()) fail(lineNumber, "Địa chỉ ref* phải nằm trong 0..4095.")
          val name = directive.groupValues[1]
          if (symbols.putIfAbsent(name, value.toInt()) != null) fail(lineNumber, "Nhãn bị khai báo trùng: $name")
          return@forEachIndexed
        }

        if (line.startsWith("init.endcomand:")) return@forEachIndexed

        if (line.startsWith("sta ")) {
          if (inSegment) fail(lineNumber, "Không thể mở sta mới trước khi đóng khung bằng ed.")
          val name = line.removePrefix("sta ").trim()
          if (!name.matches(Regex("[A-Za-z_][A-Za-z0-9_]*"))) fail(lineNumber, "Tên khung sta không hợp lệ: $name")
          if (!sawMain && (name != "main" || items.isNotEmpty())) fail(lineNumber, "Khung main phải đứng đầu và bắt đầu tại ô 0.")
          if (sawMain && name == "main") fail(lineNumber, "Khung main chỉ được khai báo một lần.")
          defineLabel(name, lineNumber)
          if (name == "main") sawMain = true
          inSegment = true
          inMirror = false
          return@forEachIndexed
        }

        if (line == "ed") {
          if (!inSegment) fail(lineNumber, "ed không có khung sta tương ứng.")
          inSegment = false
          inMirror = false
          return@forEachIndexed
        }

        if (line == "*m") {
          if (!inSegment) fail(lineNumber, "*m phải nằm trong khung sta ... ed.")
          if (inMirror) fail(lineNumber, "Không được lồng vùng *m.")
          inMirror = true
          return@forEachIndexed
        }

        if (line == ":&") {
          if (!inSegment || !inMirror) fail(lineNumber, ":& không có vùng *m đang mở.")
          inMirror = false
          return@forEachIndexed
        }

        if (!inSegment) fail(lineNumber, "Lệnh phải nằm trong khung sta ... ed.")
        if (line.endsWith(":")) {
          defineLabel(line.dropLast(1).trim(), lineNumber)
          return@forEachIndexed
        }

        val fullLine = line.startsWith("iid:")
        if (fullLine) {
          line = line.removePrefix("iid:").trim()
          line = line.replace(Regex("""\s*:\s*[$₫]\s*$"""), "").trim()
        } else if (!inMirror) {
          fail(lineNumber, "Lệnh dạng gọn phải nằm trong vùng *m ... :&; dạng đầy đủ bắt đầu bằng iid:.")
        }

        val instruction = Regex("""([A-Za-z]+)\s*(.*)""").matchEntire(line)
          ?: fail(lineNumber, "Không đọc được lệnh.")
        val mnemonic = instruction.groupValues[1].lowercase()
        val argumentText = instruction.groupValues[2].trim()
        if (mnemonic == "dd") {
          if (fullLine && !originalLine.substringBefore("//").trimEnd().endsWith("₫")) {
            fail(lineNumber, "dd phải kết thúc bằng ₫.")
          }
          val values = splitOperands(argumentText, lineNumber).map { token ->
            val value = parseNumber(token) ?: fail(lineNumber, "Giá trị dd không hợp lệ: $token")
            if (value !in Short.MIN_VALUE.toLong()..0xFFFFL) fail(lineNumber, "Giá trị dd vượt ngoài một từ 16 bit.")
            value.toInt() and 0xFFFF
          }
          if (values.isEmpty()) fail(lineNumber, "dd cần ít nhất một giá trị.")
          items += Item(lineNumber, mnemonic, emptyList(), values)
          address += values.size
        } else {
          if (mnemonic !in opcodes) {
            val detail = if (mnemonic == "ml" || mnemonic == "dv") "SdM-E không có lệnh $mnemonic; hãy viết hàm bằng dịch bit." else "Lệnh SdM-E không được hỗ trợ: $mnemonic"
            fail(lineNumber, detail)
          }
          if (fullLine && originalLine.substringBefore("//").trimEnd().endsWith("₫")) {
            fail(lineNumber, "Lệnh máy phải kết thúc bằng $.")
          }
          val operands = splitOperands(argumentText, lineNumber)
          items += Item(lineNumber, mnemonic, operands)
          address += when (mnemonic) {
            "mv" -> {
              val value = operands.getOrNull(1)?.let(::parseNumber)
              if (value == null || value !in -128L..127L) 2 else 1
            }
            else -> 1
          }
        }
        if (address > SDME_MEMORY_SIZE) fail(lineNumber, "Chương trình vượt quá 4096 ô nhớ.")
      }

      if (inSegment) fail(source.lineSequence().count(), "Thiếu ed để đóng khung sta.")
      if (!sawMain || symbols["main"] != 0) fail(1, "Chương trình cần khung sta main ở ô 0.")
      if (items.isEmpty()) fail(1, "Chương trình SdM-E không có lệnh hoặc dữ liệu.")

      val words = mutableListOf<Int>()
      val sourceLines = mutableListOf<Int>()
      items.forEach { item ->
        val encoded = if (item.data != null) item.data else encodeItem(item, symbols, words.size)
        if (words.size + encoded.size > SDME_MEMORY_SIZE) fail(item.line, "Chương trình vượt quá 4096 ô nhớ.")
        encoded.forEach { word ->
          words += word and 0xFFFF
          sourceLines += item.line
        }
      }
      return SdMEAssemblyResult(SdMEProgram(words, sourceLines, symbols.toMap()))
    } catch (error: SdMEAssemblyException) {
      return SdMEAssemblyResult(error = "Dòng ${error.line}: ${error.message}")
    }
  }

  private fun encodeItem(item: Item, symbols: Map<String, Int>, pc: Int): List<Int> {
    val args = item.operands
    fun requireCount(count: Int) {
      if (args.size != count) throw SdMEAssemblyException(item.line, "${item.opcode} cần $count toán hạng, nhận được ${args.size}.")
    }
    fun reg(index: Int): Int = parseRegister(args[index])
      ?: throw SdMEAssemblyException(item.line, "Thanh ghi không hợp lệ: ${args[index]}")
    fun number(index: Int): Long = parseNumber(args[index])
      ?: throw SdMEAssemblyException(item.line, "Số không hợp lệ: ${args[index]}")
    fun labelAddress(index: Int): Int {
      val token = args[index]
      parseNumber(token)?.let { value ->
        if (value !in 0 until SDME_MEMORY_SIZE.toLong()) {
          throw SdMEAssemblyException(item.line, "Địa chỉ nhảy phải nằm trong 0..4095.")
        }
        return value.toInt()
      }
      return symbols[token] ?: throw SdMEAssemblyException(item.line, "Không tìm thấy nhãn: $token")
    }
    fun base(opcode: String, a: Int = 0, b: Int = 0): Int =
      (opcodes.getValue(opcode) shl 11) or (a shl 8) or (b shl 5)
    fun signedImm8(opcode: String, a: Int, value: Long): Int {
      if (value !in -128L..127L) throw SdMEAssemblyException(item.line, "$opcode nhận số từ -128 đến 127.")
      return base(opcode, a) or (value.toInt() and 0xFF)
    }
    fun unsignedImm8(opcode: String, a: Int, value: Long): Int {
      if (value !in 0..255) throw SdMEAssemblyException(item.line, "$opcode nhận số từ 0 đến 255.")
      return base(opcode, a) or value.toInt()
    }
    fun relative(opcode: String, targetIndex: Int, bits: Int, registerIndex: Int? = null): Int {
      val offset = labelAddress(targetIndex) - (pc + 1)
      val minimum = -(1 shl (bits - 1))
      val maximum = (1 shl (bits - 1)) - 1
      if (offset !in minimum..maximum) {
        throw SdMEAssemblyException(item.line, "Khoảng nhảy của $opcode vượt ngoài $minimum..$maximum lệnh.")
      }
      return base(opcode, registerIndex ?: 0) or (offset and ((1 shl bits) - 1))
    }

    return when (item.opcode) {
      "nop", "rt", "hl" -> {
        requireCount(0)
        listOf(base(item.opcode))
      }
      "mv" -> {
        requireCount(2)
        val destination = reg(0)
        val isSymbol = parseNumber(args[1]) == null
        val value = parseNumber(args[1]) ?: symbols[args[1]]?.toLong()
          ?: throw SdMEAssemblyException(item.line, "Số hoặc nhãn không hợp lệ: ${args[1]}")
        if (!isSymbol && value in -128L..127L) {
          listOf(signedImm8("mv", destination, value))
        } else {
          if (value !in Short.MIN_VALUE.toLong()..0xFFFFL) {
            throw SdMEAssemblyException(item.line, "mv chỉ nạp được giá trị 16 bit.")
          }
          val word = value.toInt() and 0xFFFF
          val high = ((word ushr 8) and 0xFF).let { if (it >= 128) it - 256 else it }
          listOf(signedImm8("mv", destination, high.toLong()), unsignedImm8("lh", destination, (word and 0xFF).toLong()))
        }
      }
      "ai" -> {
        requireCount(2)
        listOf(signedImm8("ai", reg(0), number(1)))
      }
      "lh" -> {
        requireCount(2)
        val value = number(1)
        if (value !in 0..255) throw SdMEAssemblyException(item.line, "lh nhận số từ 0 đến 255.")
        listOf(unsignedImm8("lh", reg(0), value))
      }
      "sl", "sr" -> {
        requireCount(2)
        val shift = number(1)
        if (shift !in 0..15) throw SdMEAssemblyException(item.line, "Số bit dịch phải nằm trong 0..15.")
        listOf(base(item.opcode, reg(0)) or shift.toInt())
      }
      "mr", "ad", "sb", "an", "or", "xr" -> {
        requireCount(2)
        listOf(base(item.opcode, reg(0), reg(1)))
      }
      "nt", "ps", "pp", "pt" -> {
        requireCount(1)
        listOf(base(item.opcode, reg(0)))
      }
      "ld", "st" -> {
        requireCount(2)
        val memoryIndex = if (item.opcode == "ld") 1 else 0
        val memory = Regex("""\[\s*(r[0-7]|sp|lr)\s*(?:\+\s*(\d+))?\s*]""").matchEntire(args[memoryIndex])
          ?: throw SdMEAssemblyException(item.line, "Ô nhớ phải có dạng [rN+n], với n từ 0 đến 31.")
        val baseReg = parseRegister(memory.groupValues[1])
          ?: throw SdMEAssemblyException(item.line, "Thanh ghi địa chỉ không hợp lệ.")
        val offset = memory.groupValues[2].toIntOrNull() ?: 0
        if (offset !in 0..31) throw SdMEAssemblyException(item.line, "Độ lệch bộ nhớ phải nằm trong 0..31.")
        val dataReg = reg(if (item.opcode == "ld") 0 else 1)
        listOf(base(item.opcode, dataReg, baseReg) or offset)
      }
      "jm", "cl" -> {
        requireCount(1)
        listOf(relative(item.opcode, 0, 11))
      }
      "jz", "jn", "jl" -> {
        requireCount(2)
        listOf(relative(item.opcode, 1, 8, reg(0)))
      }
      else -> throw SdMEAssemblyException(item.line, "Lệnh chưa có bộ mã hóa: ${item.opcode}")
    }
  }

  private fun splitOperands(text: String, line: Int): List<String> {
    if (text.isBlank()) return emptyList()
    val operands = text.split(',').map(String::trim)
    if (operands.any(String::isEmpty)) throw SdMEAssemblyException(line, "Toán hạng không được để trống.")
    return operands
  }

  private fun parseRegister(token: String): Int? = when (token.lowercase()) {
    "sp" -> 6
    "lr" -> 7
    else -> Regex("""r([0-7])""").matchEntire(token.lowercase())?.groupValues?.get(1)?.toInt()
  }

  private fun parseNumber(token: String): Long? {
    val normalized = token.trim().replace("_", "")
    val sign = if (normalized.startsWith("-")) -1 else 1
    val digits = normalized.removePrefix("-").removePrefix("+")
    val magnitude = if (digits.startsWith("0x", ignoreCase = true)) {
      digits.drop(2).toLongOrNull(16)
    } else {
      digits.toLongOrNull()
    } ?: return null
    return if (sign < 0) -magnitude else magnitude
  }

  private class SdMEAssemblyException(val line: Int, message: String) : RuntimeException(message)
}

object SdMEVirtualMachine {
  fun run(program: SdMEProgram, maxSteps: Int = SDME_STEP_LIMIT): SdMEExecutionResult {
    require(maxSteps > 0) { "maxSteps must be positive." }
    val memory = IntArray(SDME_MEMORY_SIZE)
    program.words.forEachIndexed { address, word -> memory[address] = word and 0xFFFF }
    val changedMemory = linkedMapOf<Int, Int>()
    val registers = IntArray(8)
    registers[6] = SDME_MEMORY_SIZE
    val output = mutableListOf<Int>()
    var pc = 0
    var steps = 0
    var cycles = 0

    fun fail(atPc: Int, message: String): Nothing {
      val line = program.sourceLines.getOrNull(atPc)
      throw SdMERuntimeException("$message${line?.let { " (dòng $it, ô $atPc)" } ?: " (ô $atPc)"}")
    }

    fun read(address: Int, atPc: Int): Int {
      if (address !in memory.indices) fail(atPc, "Địa chỉ bộ nhớ ngoài phạm vi 0..4095: $address")
      return memory[address]
    }

    fun write(address: Int, value: Int, atPc: Int) {
      if (address !in memory.indices) fail(atPc, "Địa chỉ bộ nhớ ngoài phạm vi 0..4095: $address")
      memory[address] = value and 0xFFFF
      changedMemory[address] = memory[address].toShort().toInt()
    }

    fun setReg(index: Int, value: Int) {
      if (index != 0) registers[index] = value.toShort().toInt()
      registers[0] = 0
    }

    while (true) {
      if (steps >= maxSteps) fail(pc, "Máy dừng vì vượt quá giới hạn $maxSteps lệnh.")
      if (pc !in memory.indices) fail(pc, "PC ra ngoài bộ nhớ.")
      val atPc = pc
      val instruction = memory[pc]
      pc++
      steps++
      val opcode = instruction ushr 11
      val a = (instruction ushr 8) and 0x7
      val b = (instruction ushr 5) and 0x7
      val imm5 = instruction and 0x1F
      val imm8 = (instruction and 0xFF).toByte().toInt()
      val off8 = imm8
      val rawOff11 = instruction and 0x7FF
      val off11 = if (rawOff11 >= 0x400) rawOff11 - 0x800 else rawOff11
      val cost = if (opcode in setOf(0x0C, 0x0D, 0x14, 0x15)) 3 else 2
      cycles += cost

      when (opcode) {
        0x00 -> Unit
        0x01 -> setReg(a, imm8)
        0x02 -> setReg(a, registers[b])
        0x03 -> setReg(a, registers[a] + registers[b])
        0x04 -> setReg(a, registers[a] - registers[b])
        0x05 -> setReg(a, registers[a] and registers[b])
        0x06 -> setReg(a, registers[a] or registers[b])
        0x07 -> setReg(a, registers[a] xor registers[b])
        0x08 -> setReg(a, registers[a].inv())
        0x09 -> setReg(a, registers[a] shl imm5)
        0x0A -> setReg(a, registers[a] ushr imm5)
        0x0B -> setReg(a, registers[a] + imm8)
        0x0C -> setReg(a, read(registers[b] + imm5, atPc))
        0x0D -> write(registers[b] + imm5, registers[a], atPc)
        0x0E -> pc += off11
        0x0F -> if (registers[a] == 0) pc += off8
        0x10 -> if (registers[a] != 0) pc += off8
        0x11 -> if (registers[a] < 0) pc += off8
        0x12 -> {
          setReg(7, pc)
          pc += off11
        }
        0x13 -> pc = registers[7]
        0x14 -> {
          val address = registers[6] - 1
          write(address, registers[a], atPc)
          setReg(6, address)
        }
        0x15 -> {
          setReg(a, read(registers[6], atPc))
          setReg(6, registers[6] + 1)
        }
        0x16 -> output += registers[a]
        0x17 -> return SdMEExecutionResult(output, registers.toList(), changedMemory.toMap(), steps, cycles, pc)
        0x18 -> setReg(a, (registers[a] shl 8) or (instruction and 0xFF))
        else -> fail(atPc, "Mã lệnh không hợp lệ: 0x${opcode.toString(16).uppercase()}.")
      }
    }
  }
}
