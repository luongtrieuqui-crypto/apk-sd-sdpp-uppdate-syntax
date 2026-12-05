package com.example.sdide.engine

private const val SDM_MEMORY_SIZE = 65_536
private const val SDM_STACK_START = 61_440

data class SdMProgram(
  val words: List<Int>,
  val sourceLines: List<Int>,
  val symbols: Map<String, Int>,
)

data class SdMAssemblyResult(
  val program: SdMProgram? = null,
  val error: String? = null,
)

data class SdMExecutionResult(
  val output: List<Int>,
  val registers: List<Int>,
  val changedMemory: Map<Int, Int>,
  val steps: Int,
  val pc: Int,
)

class SdMRuntimeException(message: String) : RuntimeException(message)

object SdMAssembler {
  private data class Item(
    val line: Int,
    val opcode: String,
    val operands: List<String>,
    val data: List<Int>? = null,
  )

  private data class EncodedItem(
    val line: Int,
    val words: List<Int>,
  )

  private val opcodes = mapOf(
    "nop" to 0x00,
    "mv" to 0x01,
    "mr" to 0x02,
    "ad" to 0x03,
    "sb" to 0x04,
    "ml" to 0x05,
    "dv" to 0x06,
    "an" to 0x07,
    "or" to 0x08,
    "xr" to 0x09,
    "nt" to 0x0A,
    "sl" to 0x0B,
    "sr" to 0x0C,
    "ai" to 0x0D,
    "ld" to 0x10,
    "st" to 0x11,
    "jm" to 0x20,
    "jz" to 0x21,
    "jn" to 0x22,
    "cl" to 0x23,
    "rt" to 0x24,
    "jl" to 0x25,
    "ps" to 0x30,
    "pp" to 0x31,
    "pt" to 0x32,
    "hl" to 0x3F,
  )

  fun assemble(source: String): SdMAssemblyResult {
    val items = mutableListOf<Item>()
    val symbols = linkedMapOf<String, Int>()
    var address = 0
    var inSegment = false
    var inMirror = false
    var sawMain = false

    fun fail(line: Int, message: String): Nothing =
      throw SdMAssemblyException(line, message)

    fun defineLabel(name: String, line: Int) {
      if (!name.matches(Regex("[A-Za-z_][A-Za-z0-9_]*"))) {
        fail(line, "Tên nhãn không hợp lệ: $name")
      }
      if (address !in 0 until SDM_MEMORY_SIZE) {
        fail(line, "Nhãn nằm ngoài bộ nhớ SdM 0..65535.")
      }
      if (symbols.putIfAbsent(name, address) != null) {
        fail(line, "Nhãn bị khai báo trùng: $name")
      }
    }

    try {
      source.lineSequence().forEachIndexed { index, originalLine ->
        val lineNumber = index + 1
        var line = originalLine.substringBefore("//").trim()
        if (line.isEmpty()) return@forEachIndexed

        if (line.startsWith("ref*")) {
          if (inSegment) fail(lineNumber, "ref* phải nằm ngoài khung sta ... ed.")
          val directive = Regex("""ref\*\s*([A-Za-z_][A-Za-z0-9_]*)\s*:\s*([^:]+)\s*:\s*\$""")
            .matchEntire(line)
            ?: fail(lineNumber, "Cú pháp ref*: ref* tên : địa_chỉ : $")
          val address = parseNumber(directive.groupValues[2].trim())
            ?: fail(lineNumber, "Địa chỉ ref* không hợp lệ.")
          if (address !in 0 until SDM_MEMORY_SIZE.toLong()) {
            fail(lineNumber, "Địa chỉ ref* phải nằm trong 0..65535.")
          }
          val name = directive.groupValues[1]
          if (symbols.putIfAbsent(name, address.toInt()) != null) {
            fail(lineNumber, "Nhãn bị khai báo trùng: $name")
          }
          return@forEachIndexed
        }

        if (line.startsWith("init.endcomand:")) return@forEachIndexed

        if (line.startsWith("sta ")) {
          if (inSegment) fail(lineNumber, "Không thể mở sta mới trước khi đóng khung bằng ed.")
          val name = line.removePrefix("sta ").trim()
          if (!name.matches(Regex("[A-Za-z_][A-Za-z0-9_]*"))) {
            fail(lineNumber, "Tên khung sta không hợp lệ: $name")
          }
          if (!sawMain && (name != "main" || items.isNotEmpty())) {
            fail(lineNumber, "Khung main phải đứng đầu và bắt đầu tại ô 0.")
          }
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
          line = line.replace(Regex("""\s*:\s*[ $₫]\s*$"""), "").trim()
        } else if (!inMirror) {
          fail(lineNumber, "Lệnh dạng gọn phải nằm trong vùng *m ... :&; dạng đầy đủ bắt đầu bằng iid:.")
        }

        if (line.isEmpty()) fail(lineNumber, "Thiếu lệnh sau iid:.")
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
            if (value !in Int.MIN_VALUE.toLong()..0xFFFF_FFFFL) {
              fail(lineNumber, "Giá trị dd vượt ngoài một từ 32 bit.")
            }
            value.toInt()
          }
          if (values.isEmpty()) fail(lineNumber, "dd cần ít nhất một giá trị.")
          items += Item(lineNumber, mnemonic, emptyList(), values)
          address += values.size
        } else {
          if (fullLine && originalLine.substringBefore("//").trimEnd().endsWith("₫")) {
            fail(lineNumber, "Lệnh máy phải kết thúc bằng $.")
          }
          if (mnemonic !in opcodes) fail(lineNumber, "Lệnh SdM không được hỗ trợ: $mnemonic")
          items += Item(lineNumber, mnemonic, splitOperands(argumentText, lineNumber))
          address++
        }
        if (address > SDM_MEMORY_SIZE) fail(lineNumber, "Chương trình vượt quá 65536 ô nhớ.")
      }

      if (inSegment) fail(source.lineSequence().count(), "Thiếu ed để đóng khung sta.")
      if (!sawMain || symbols["main"] != 0) fail(1, "Chương trình cần khung sta main ở ô 0.")
      if (items.isEmpty()) fail(1, "Chương trình SdM không có lệnh hoặc dữ liệu.")

      val encoded = items.map { item ->
        val words = if (item.data != null) {
          item.data
        } else {
          listOf(encodeInstruction(item, symbols))
        }
        EncodedItem(item.line, words)
      }
      val words = mutableListOf<Int>()
      val sourceLines = mutableListOf<Int>()
      encoded.forEach { item ->
        if (words.size + item.words.size > SDM_MEMORY_SIZE) {
          fail(item.line, "Chương trình vượt quá 65536 ô nhớ.")
        }
        item.words.forEach { word ->
          words += word
          sourceLines += item.line
        }
      }
      return SdMAssemblyResult(SdMProgram(words, sourceLines, symbols.toMap()))
    } catch (e: SdMAssemblyException) {
      return SdMAssemblyResult(error = "Dòng ${e.line}: ${e.message}")
    }
  }

  private fun encodeInstruction(item: Item, symbols: Map<String, Int>): Int {
    val args = item.operands
    fun requireCount(count: Int) {
      if (args.size != count) {
        throw SdMAssemblyException(item.line, "${item.opcode} cần $count toán hạng, nhận được ${args.size}.")
      }
    }
    fun register(index: Int): Int = parseRegister(args[index])
      ?: throw SdMAssemblyException(item.line, "Thanh ghi không hợp lệ: ${args[index]}")
    fun immediate(index: Int): Long = parseNumber(args[index])
      ?: throw SdMAssemblyException(item.line, "Số không hợp lệ: ${args[index]}")
    fun symbolAddress(index: Int): Int {
      val token = args[index]
      parseNumber(token)?.let {
        if (it !in 0 until SDM_MEMORY_SIZE.toLong()) {
          throw SdMAssemblyException(item.line, "Địa chỉ nhảy phải nằm trong 0..65535.")
        }
        return it.toInt()
      }
      return symbols[token]
        ?: throw SdMAssemblyException(item.line, "Không tìm thấy nhãn: $token")
    }
    fun make(op: Int, a: Int = 0, b: Int = 0, imm: Long = 0): Int {
      if (a !in 0..15 || b !in 0..15) {
        throw SdMAssemblyException(item.line, "Trường thanh ghi phải nằm trong 0..15.")
      }
      if (imm !in Short.MIN_VALUE.toLong()..0xFFFFL) {
        throw SdMAssemblyException(item.line, "Trường imm phải vừa 16 bit.")
      }
      return (op shl 24) or (a shl 20) or (b shl 16) or (imm.toInt() and 0xFFFF)
    }

    val op = opcodes.getValue(item.opcode)
    return when (item.opcode) {
      "nop", "rt", "hl" -> {
        requireCount(0)
        make(op)
      }
      "mv", "ai" -> {
        requireCount(2)
        val value = if (item.opcode == "mv") {
          parseNumber(args[1]) ?: symbols[args[1]]?.toLong()
            ?: throw SdMAssemblyException(item.line, "Số hoặc nhãn không hợp lệ: ${args[1]}")
        } else {
          immediate(1)
        }
        if (value !in Short.MIN_VALUE.toLong()..Short.MAX_VALUE.toLong()) {
          throw SdMAssemblyException(item.line, "${item.opcode} nhận số từ -32768 đến 32767.")
        }
        make(op, register(0), imm = value)
      }
      "sl", "sr" -> {
        requireCount(2)
        val shift = immediate(1)
        if (shift !in 0..31) throw SdMAssemblyException(item.line, "Số bit dịch phải nằm trong 0..31.")
        make(op, register(0), imm = shift)
      }
      "mr", "ad", "sb", "ml", "dv", "an", "or", "xr" -> {
        requireCount(2)
        make(op, register(0), register(1))
      }
      "nt", "ps", "pp", "pt" -> {
        requireCount(1)
        make(op, register(0))
      }
      "ld" -> {
        requireCount(2)
        val (base, offset) = parseMemoryOperand(args[1], item.line)
        make(op, register(0), base, offset)
      }
      "st" -> {
        requireCount(2)
        val (base, offset) = parseMemoryOperand(args[0], item.line)
        make(op, register(1), base, offset)
      }
      "jm", "cl" -> {
        requireCount(1)
        make(op, imm = symbolAddress(0).toLong())
      }
      "jz", "jn", "jl" -> {
        requireCount(2)
        make(op, register(0), imm = symbolAddress(1).toLong())
      }
      else -> throw SdMAssemblyException(item.line, "Lệnh chưa có bộ mã hóa: ${item.opcode}")
    }
  }

  private fun splitOperands(text: String, line: Int): List<String> {
    if (text.isBlank()) return emptyList()
    val operands = text.split(',').map(String::trim)
    if (operands.any(String::isEmpty)) {
      throw SdMAssemblyException(line, "Toán hạng không được để trống.")
    }
    return operands
  }

  private fun parseRegister(token: String): Int? = when (token.lowercase()) {
    "sp" -> 6
    "lr" -> 7
    else -> Regex("""r([0-7])""").matchEntire(token.lowercase())
      ?.groupValues?.get(1)?.toInt()
  }

  private fun parseMemoryOperand(token: String, line: Int): Pair<Int, Long> {
    val match = Regex("""\[\s*(r[0-7]|sp|lr)\s*(?:([+-])\s*(0x[0-9a-fA-F]+|\d+))?\s*]""")
      .matchEntire(token)
      ?: throw SdMAssemblyException(line, "Ô nhớ phải có dạng [rN+n] hoặc [rN-n].")
    val base = parseRegister(match.groupValues[1])
      ?: throw SdMAssemblyException(line, "Thanh ghi địa chỉ không hợp lệ.")
    val amount = match.groupValues[3].takeIf(String::isNotEmpty)?.let(::parseNumber) ?: 0L
    val offset = if (match.groupValues[2] == "-") -amount else amount
    if (offset !in Short.MIN_VALUE.toLong()..Short.MAX_VALUE.toLong()) {
      throw SdMAssemblyException(line, "Độ dời bộ nhớ phải nằm trong -32768..32767.")
    }
    return base to offset
  }

  private fun parseNumber(token: String): Long? {
    val normalized = token.trim().replace("_", "")
    val sign = when {
      normalized.startsWith("-") -> -1
      normalized.startsWith("+") -> 1
      else -> 1
    }
    val digits = normalized.removePrefix("-").removePrefix("+")
    val magnitude = if (digits.startsWith("0x", ignoreCase = true)) {
      digits.drop(2).toLongOrNull(16)
    } else {
      digits.toLongOrNull()
    } ?: return null
    return     if (sign < 0) -magnitude else magnitude
  }

  private class SdMAssemblyException(val line: Int, message: String) : RuntimeException(message)
}

object SdMVirtualMachine {
  fun run(program: SdMProgram, maxSteps: Int = 100_000): SdMExecutionResult {
    require(maxSteps > 0) { "maxSteps must be positive." }
    val memory = IntArray(SDM_MEMORY_SIZE)
    program.words.forEachIndexed { address, word -> memory[address] = word }
    val changedMemory = linkedMapOf<Int, Int>()
    val registers = IntArray(8)
    registers[6] = SDM_STACK_START
    val output = mutableListOf<Int>()
    var pc = 0
    var steps = 0

    fun fail(atPc: Int, reason: String): Nothing {
      val line = program.sourceLines.getOrNull(atPc)
      val location = line?.let { " (dòng $it, ô $atPc)" } ?: " (ô $atPc)"
      throw SdMRuntimeException("$reason$location")
    }

    fun readMemory(address: Long, atPc: Int): Int {
      if (address !in 0 until SDM_MEMORY_SIZE.toLong()) {
        fail(atPc, "Địa chỉ bộ nhớ ngoài phạm vi 0..65535: $address")
      }
      return memory[address.toInt()]
    }

    fun writeMemory(address: Long, value: Int, atPc: Int) {
      if (address !in 0 until SDM_MEMORY_SIZE.toLong()) {
        fail(atPc, "Địa chỉ bộ nhớ ngoài phạm vi 0..65535: $address")
      }
      memory[address.toInt()] = value
      changedMemory[address.toInt()] = value
    }

    fun writeRegister(index: Int, value: Int) {
      if (index != 0) registers[index] = value
      registers[0] = 0
    }

    while (true) {
      if (steps >= maxSteps) fail(pc, "Máy dừng vì vượt quá giới hạn $maxSteps lệnh.")
      if (pc !in memory.indices) fail(pc, "PC ra ngoài bộ nhớ.")
      val instructionPc = pc
      val word = memory[pc]
      pc++
      steps++

      val opcode = (word ushr 24) and 0xFF
      val a = (word ushr 20) and 0xF
      val b = (word ushr 16) and 0xF
      val immediate = word and 0xFFFF
      val signedImmediate = (immediate shl 16) shr 16
      when (opcode) {
        0x00 -> Unit
        0x01 -> writeRegister(a, signedImmediate)
        0x02 -> writeRegister(a, registers[b])
        0x03 -> writeRegister(a, registers[a] + registers[b])
        0x04 -> writeRegister(a, registers[a] - registers[b])
        0x05 -> writeRegister(a, registers[a] * registers[b])
        0x06 -> {
          if (registers[b] == 0) fail(instructionPc, "Chia cho 0.")
          writeRegister(a, registers[a] / registers[b])
        }
        0x07 -> writeRegister(a, registers[a] and registers[b])
        0x08 -> writeRegister(a, registers[a] or registers[b])
        0x09 -> writeRegister(a, registers[a] xor registers[b])
        0x0A -> writeRegister(a, registers[a].inv())
        0x0B -> writeRegister(a, registers[a] shl immediate)
        0x0C -> writeRegister(a, registers[a] ushr immediate)
        0x0D -> writeRegister(a, registers[a] + signedImmediate)
        0x10 -> {
          val address = registers[b].toLong() + signedImmediate
          writeRegister(a, readMemory(address, instructionPc))
        }
        0x11 -> {
          val address = registers[b].toLong() + signedImmediate
          writeMemory(address, registers[a], instructionPc)
        }
        0x20 -> pc = immediate
        0x21 -> if (registers[a] == 0) pc = immediate
        0x22 -> if (registers[a] != 0) pc = immediate
        0x23 -> {
          writeRegister(7, pc)
          pc = immediate
        }
        0x24 -> pc = registers[7]
        0x25 -> if (registers[a] < 0) pc = immediate
        0x30 -> {
          val address = registers[6].toLong() - 1
          writeMemory(address, registers[a], instructionPc)
          writeRegister(6, address.toInt())
        }
        0x31 -> {
          val value = readMemory(registers[6].toLong(), instructionPc)
          writeRegister(a, value)
          writeRegister(6, registers[6] + 1)
        }
        0x32 -> output += registers[a]
        0x3F -> return SdMExecutionResult(
          output = output.toList(),
          registers = registers.toList(),
          changedMemory = changedMemory.toMap(),
          steps = steps,
          pc = pc,
        )
        else -> fail(instructionPc, "Mã lệnh không hợp lệ: 0x${opcode.toString(16).uppercase()}.")
      }
    }
  }
}
