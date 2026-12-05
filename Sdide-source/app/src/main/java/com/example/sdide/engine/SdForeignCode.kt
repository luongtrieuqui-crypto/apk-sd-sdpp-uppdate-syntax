package com.example.sdide.engine

import java.util.Locale

enum class SdForeignLanguage(val tag: String, val fileName: String) {
  C("C", "SdForeignC.c"),
  JAVA("Java", "SdForeignJava.java"),
}

data class SdForeignParameter(
  val name: String,
  val typeName: String,
)

data class SdForeignExport(
  val language: SdForeignLanguage,
  val name: String,
  val parameters: List<SdForeignParameter>,
  val returnType: String,
  val pos: SourcePos,
)

data class SdForeignCodeBlock(
  val language: SdForeignLanguage,
  val source: String,
  val exports: List<SdForeignExport>,
  val pos: SourcePos,
)

data class SdForeignExtraction(
  val sourceForLexer: String,
  val blocks: List<SdForeignCodeBlock>,
)

data class SdPreparedSource(
  val lexResult: LexResult,
  val foreignBlocks: List<SdForeignCodeBlock>,
)

object SdForeignCodeExtractor {
  private val startTags = SdForeignLanguage.entries.associateBy { "%${it.tag}" }
  private val languageDirective = Regex("""%language\s+([A-Za-z][A-Za-z0-9_]*)""")
  private val exportPattern = Regex(
    """//\s*sd\s+export:\s*(int|float|str|bool|void)\s+([A-Za-z_][A-Za-z0-9_]*)\s*\((.*)\)\s*""",
  )

  fun extract(source: String, fileName: String?): SdForeignExtraction {
    val chars = source.toCharArray()
    val blocks = mutableListOf<SdForeignCodeBlock>()
    var activeLanguage: SdForeignLanguage? = null
    var expectedEnd: String? = null
    var blockStartLine = 0
    var blockStartCol = 0
    var blockSource = StringBuilder()
    var exports = mutableListOf<SdForeignExport>()
    var lineNumber = 1
    var lineStart = 0
    val commentTracker = SdDirectiveCommentTracker()

    while (lineStart <= source.length) {
      val newline = source.indexOf('\n', lineStart).takeIf { it >= 0 } ?: source.length
      val lineEnd = if (newline > lineStart && source[newline - 1] == '\r') newline - 1 else newline
      val line = source.substring(lineStart, lineEnd)
      val trimmed = line.trim()
      val leadingSpaces = line.indexOfFirst { !it.isWhitespace() }.takeIf { it >= 0 } ?: line.length
      var openedBlock = false

      if (activeLanguage == null) {
        if (!commentTracker.isInsideComment()) {
          val genericLanguage = languageDirective.matchEntire(trimmed)?.groupValues?.get(1)
          val language = genericLanguage?.let { tag -> SdForeignLanguage.entries.firstOrNull { it.tag == tag } }
            ?: startTags[trimmed]
          if (language != null) {
            activeLanguage = language
            expectedEnd = if (genericLanguage != null) "%endlanguage" else "%end${language.tag}"
            blockStartLine = lineNumber
            blockStartCol = leadingSpaces + 1
            blockSource = StringBuilder()
            exports = mutableListOf()
            eraseLine(chars, lineStart, newline)
            openedBlock = true
          } else if (genericLanguage != null || trimmed.matches(Regex("""%[A-Za-z][A-Za-z0-9_]*"""))) {
            val tag = genericLanguage ?: trimmed.drop(1)
            throw extractionError(
              fileName,
              lineNumber,
              leadingSpaces + 1,
              "không hỗ trợ khối ngôn ngữ '$tag'; hiện chỉ có backend cho C và Java",
            )
          }
        }
      } else {
        val endDirective = expectedEnd ?: "%end${activeLanguage.tag}"
        if (trimmed == endDirective) {
          eraseLine(chars, lineStart, newline)
          blocks += SdForeignCodeBlock(
            language = activeLanguage,
            source = blockSource.toString(),
            exports = exports.toList(),
            pos = SourcePos(blockStartLine, blockStartCol, fileName),
          )
          activeLanguage = null
          expectedEnd = null
        } else if (trimmed == "%endC" || trimmed == "%endJava" || trimmed == "%endlanguage") {
          throw extractionError(
            fileName,
            lineNumber,
            leadingSpaces + 1,
            "đóng sai ngôn ngữ: đang ở %${activeLanguage.tag}, phải dùng $endDirective",
          )
        } else if (trimmed in startTags || languageDirective.matches(trimmed)) {
          throw extractionError(
            fileName,
            lineNumber,
            leadingSpaces + 1,
            "không cho phép lồng khối ngôn ngữ; hãy đóng khối hiện tại bằng $endDirective trước",
          )
        } else {
          val exportMatch = exportPattern.matchEntire(trimmed)
          if (trimmed.startsWith("// sd export:")) {
            val match = exportMatch ?: throw extractionError(
              fileName,
              lineNumber,
              leadingSpaces + 1,
              "khai báo export sai dạng; dùng // sd export: int ten(int tham_so)",
            )
            exports += parseExport(match, activeLanguage, fileName, lineNumber, leadingSpaces + 1)
          }
          appendOriginalLine(blockSource, source, lineStart, newline)
        }
        eraseLine(chars, lineStart, newline)
      }
      if (activeLanguage == null && !openedBlock) commentTracker.advance(line)

      if (newline == source.length) break
      lineStart = newline + 1
      lineNumber++
    }

    if (activeLanguage != null) {
      throw extractionError(
        fileName,
        blockStartLine,
        blockStartCol,
        "khối %${activeLanguage.tag} chưa đóng bằng ${expectedEnd ?: "%end${activeLanguage.tag}"}",
      )
    }

    return SdForeignExtraction(String(chars), blocks)
  }

  fun prepare(source: String, fileName: String?): SdPreparedSource {
    val extraction = extract(source, fileName)
    val lexResult = SdLexer(extraction.sourceForLexer, fileName).tokenize()
    val tokens = (
      lexResult.tokens.dropLast(1) +
        extraction.blocks.mapIndexed { index, block ->
          SdToken(
            type = TokenType.FOREIGN_BLOCK,
            lexeme = index.toString(),
            line = block.pos.line,
            col = block.pos.col,
            precededByNewline = true,
          )
        }
      ).sortedWith(compareBy<SdToken> { it.line }.thenBy { it.col }) +
      lexResult.tokens.last()
    return SdPreparedSource(
      lexResult = lexResult.copy(tokens = tokens),
      foreignBlocks = extraction.blocks,
    )
  }

  private fun parseExport(
    match: MatchResult,
    language: SdForeignLanguage,
    fileName: String?,
    line: Int,
    col: Int,
  ): SdForeignExport {
    val returnType = match.groupValues[1]
    val name = match.groupValues[2]
    val rawParams = match.groupValues[3].trim()
    val params = if (rawParams.isEmpty()) {
      emptyList()
    } else {
      rawParams.split(',').map { rawParam ->
        val param = Regex("""\s*(int|float|str|bool)\s+([A-Za-z_][A-Za-z0-9_]*)\s*""")
          .matchEntire(rawParam)
          ?: throw extractionError(
            fileName,
            line,
            col,
            "tham số export phải có kiểu int, float, str hoặc bool kèm tên",
          )
        SdForeignParameter(param.groupValues[2], param.groupValues[1])
      }
    }
    if (params.map { it.name }.distinct().size != params.size) {
      throw extractionError(fileName, line, col, "tên tham số export không được trùng nhau")
    }
    if (returnType == "void" && name.isBlank()) {
      throw extractionError(fileName, line, col, "tên hàm export không hợp lệ")
    }
    return SdForeignExport(
      language = language,
      name = name,
      parameters = params,
      returnType = returnType,
      pos = SourcePos(line, col, fileName),
    )
  }

  private fun appendOriginalLine(target: StringBuilder, source: String, start: Int, newline: Int) {
    target.append(source, start, newline)
    if (newline < source.length) target.append('\n')
  }

  private fun eraseLine(chars: CharArray, start: Int, newline: Int) {
    for (i in start until newline) {
      if (chars[i] != '\r') chars[i] = ' '
    }
  }

  private fun extractionError(fileName: String?, line: Int, col: Int, message: String): SdCompileException =
    SdCompileException(
      SdDiagnostic(
        code = "E223",
        phase = 1,
        line = line,
        col = col,
        fileName = fileName,
        message = message,
        hint = "dùng %C ... %endC, %Java ... %endJava, hoặc %language C|Java ... %endlanguage; mỗi dấu nằm trên một dòng riêng",
      )
    )

  private class SdDirectiveCommentTracker {
    private enum class Mode { CODE, SHORT_COMMENT, BLOCK_COMMENT, SHORT_IN_BLOCK }

    private var mode = Mode.CODE
    fun isInsideComment(): Boolean = mode == Mode.SHORT_COMMENT || mode == Mode.BLOCK_COMMENT || mode == Mode.SHORT_IN_BLOCK

    fun advance(line: String) {
      var i = 0
      while (i < line.length) {
        when (mode) {
          Mode.SHORT_COMMENT -> {
            if (line.startsWith("\\\\", i)) {
              mode = Mode.CODE
              i += 2
            } else {
              i++
            }
          }
          Mode.BLOCK_COMMENT -> {
            when {
              line.startsWith("*\\\\", i) -> {
                mode = Mode.CODE
                i += 3
              }
              line.startsWith("\\\\", i) && line.getOrNull(i + 2) != '*' -> {
                mode = Mode.SHORT_IN_BLOCK
                i += 2
              }
              else -> i++
            }
          }
          Mode.SHORT_IN_BLOCK -> {
            if (line.startsWith("\\\\", i)) {
              mode = Mode.BLOCK_COMMENT
              i += 2
            } else {
              i++
            }
          }
          Mode.CODE -> {
            when {
              line[i] == '"' -> {
                i++
                while (i < line.length) {
                  if (line[i] == '\\') {
                    i = (i + 2).coerceAtMost(line.length)
                  } else if (line[i++] == '"') {
                    break
                  }
                }
              }
              line.startsWith("\\\\*", i) -> {
                mode = Mode.BLOCK_COMMENT
                i += 3
              }
              line.startsWith("\\\\", i) -> {
                mode = Mode.SHORT_COMMENT
                i += 2
              }
              else -> i++
            }
          }
        }
      }
    }
  }
}

object SdForeignSourceGenerator {
  fun sources(blocks: List<SdForeignCodeBlock>): Map<String, String> {
    if (blocks.isEmpty()) return emptyMap()
    return buildMap {
      val cBlocks = blocks.filter { it.language == SdForeignLanguage.C }
      if (cBlocks.isNotEmpty()) {
        put(
          SdForeignLanguage.C.fileName,
          cBlocks.joinToString("\n") { it.source.trimEnd() } + "\n",
        )
      }
      val javaBlocks = blocks.filter { it.language == SdForeignLanguage.JAVA }
      if (javaBlocks.isNotEmpty()) {
        put(
          SdForeignLanguage.JAVA.fileName,
          buildString {
            appendLine("public final class SdForeignJava {")
            appendLine("  private SdForeignJava() {}")
            javaBlocks.forEach { block ->
              appendLine()
              block.source.lineSequence().forEach { line -> appendLine("  $line") }
            }
            appendLine("}")
          },
        )
      }
    }
  }

  fun exportedFunctions(blocks: List<SdForeignCodeBlock>): List<SdForeignExport> =
    blocks.flatMap { it.exports }
}

fun foreignTypeOrNull(typeName: String): SdType? = when (typeName.lowercase(Locale.ROOT)) {
  "int" -> SdType.IntType
  "float" -> SdType.FloatType
  "str" -> SdType.StrType
  "bool" -> SdType.BoolType
  "void" -> SdType.VoidType
  else -> null
}
