package com.example.sdide.ui

import androidx.compose.ui.text.TextRange

data class ReplaceAllResult(
  val text: String,
  val replacementCount: Int,
)

object SdEditorSearch {
  fun findNext(
    text: String,
    query: String,
    fromIndex: Int,
    caseSensitive: Boolean,
  ): TextRange? {
    if (query.isEmpty() || text.isEmpty()) return null
    val start = fromIndex.coerceIn(0, text.length)
    val match = text.indexOf(query, startIndex = start, ignoreCase = !caseSensitive)
    if (match >= 0) return TextRange(match, match + query.length)

    val wrapped = text.indexOf(query, startIndex = 0, ignoreCase = !caseSensitive)
    return if (wrapped >= 0 && wrapped < start) TextRange(wrapped, wrapped + query.length) else null
  }

  fun replaceAll(
    text: String,
    query: String,
    replacement: String,
    caseSensitive: Boolean,
  ): ReplaceAllResult {
    if (query.isEmpty()) return ReplaceAllResult(text, 0)
    val output = StringBuilder(text.length)
    var cursor = 0
    var count = 0
    while (cursor < text.length) {
      val match = text.indexOf(query, startIndex = cursor, ignoreCase = !caseSensitive)
      if (match < 0) break
      output.append(text, cursor, match)
      output.append(replacement)
      cursor = match + query.length
      count++
    }
    if (count == 0) return ReplaceAllResult(text, 0)
    output.append(text, cursor, text.length)
    return ReplaceAllResult(output.toString(), count)
  }
}
