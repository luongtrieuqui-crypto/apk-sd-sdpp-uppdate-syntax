package com.example.sdide.ui

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

data class SdCompletionMatch(
  val start: Int,
  val end: Int,
  val prefix: String,
  val suggestions: List<String>,
)

object SdCompletionProvider {
  private val words = SdSyntaxHighlighter.completionWords

  fun match(text: String, selection: TextRange, limit: Int = 8): SdCompletionMatch? {
    if (selection.start != selection.end) return null
    val cursor = selection.start.coerceIn(0, text.length)
    if (!isCodePosition(text, cursor)) return null

    var start = cursor
    while (start > 0 && isIdentifierPart(text[start - 1])) start--
    if (start == cursor || !isIdentifierStart(text[start])) return null

    var end = cursor
    while (end < text.length && isIdentifierPart(text[end])) end++
    val prefix = text.substring(start, cursor)
    val suggestions = words
      .asSequence()
      .filter { it.startsWith(prefix, ignoreCase = true) && !it.equals(prefix, ignoreCase = true) }
      .distinct()
      .take(limit.coerceAtLeast(0))
      .toList()

    return suggestions.takeIf { it.isNotEmpty() }?.let {
      SdCompletionMatch(start, end, prefix, it)
    }
  }

  fun apply(value: TextFieldValue, suggestion: String): TextFieldValue {
    val match = match(value.text, value.selection) ?: return value
    if (suggestion !in match.suggestions) return value
    val text = value.text.replaceRange(match.start, match.end, suggestion)
    val cursor = match.start + suggestion.length
    return TextFieldValue(text = text, selection = TextRange(cursor))
  }

  private fun isIdentifierStart(char: Char): Boolean = char.isLetter() || char == '_'

  private fun isIdentifierPart(char: Char): Boolean = char.isLetterOrDigit() || char == '_'

  private fun isCodePosition(text: String, cursor: Int): Boolean {
    var index = 0
    while (index < cursor) {
      when {
        text[index] == '"' -> {
          index++
          while (index < cursor && text[index] != '"') index++
          if (index >= cursor) return false
          index++
        }
        text.startsWith("\\\\*", index) -> {
          index += 3
          while (index < cursor && !text.startsWith("*\\\\", index)) index++
          if (index >= cursor) return false
          index += 3
        }
        text.startsWith("\\\\", index) -> {
          index += 2
          while (index < cursor && !text.startsWith("\\\\", index)) index++
          if (index >= cursor) return false
          index += 2
        }
        text.startsWith("*/", index) -> {
          val newline = text.indexOf('\n', index)
          if (newline == -1 || newline >= cursor) return false
          index = newline + 1
        }
        else -> index++
      }
    }
    return true
  }
}
