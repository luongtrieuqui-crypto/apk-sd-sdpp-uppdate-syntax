package com.example

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.example.sdide.ui.SdCompletionProvider
import com.example.sdide.ui.applyEditorTypingAssist
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SdCompletionProviderTest {

  @Test
  fun completesTheIdentifierAtTheCursorAndPreservesFollowingText() {
    val source = "sta(ma){}"
    val value = TextFieldValue(source, selection = TextRange(6))
    val match = SdCompletionProvider.match(value.text, value.selection)

    assertEquals("ma", match?.prefix)
    assertTrue("main" in (match?.suggestions ?: emptyList()))
    assertEquals("sta(main){}", SdCompletionProvider.apply(value, "main").text)
  }

  @Test
  fun doesNotOfferCompletionsInsideStringsOrComments() {
    val stringText = "\"ma\""
    val commentText = "\\\\ ma \\\\"

    assertNull(SdCompletionProvider.match(stringText, TextRange(3)))
    assertNull(SdCompletionProvider.match(commentText, TextRange(5)))
  }

  @Test
  fun rejectsSuggestionsThatWereNotOffered() {
    val value = TextFieldValue("sta(ma)", selection = TextRange(6))

    assertEquals(value, SdCompletionProvider.apply(value, "alloc"))
  }

  @Test
  fun indentsNewLinesAndAddsAnIndentAfterAnOpeningBrace() {
    val previous = TextFieldValue("sta(main){", selection = TextRange(10))
    val next = TextFieldValue("sta(main){\n", selection = TextRange(11))

    val assisted = applyEditorTypingAssist(previous, next)

    assertEquals("sta(main){\n    ", assisted.text)
    assertEquals(15, assisted.selection.start)
  }

  @Test
  fun preservesIndentationOnNewLinesWithoutChangingPastedText() {
    val previous = TextFieldValue("    println()", selection = TextRange(13))
    val next = TextFieldValue("    println()\n", selection = TextRange(14))

    assertEquals("    println()\n    ", applyEditorTypingAssist(previous, next).text)
    assertEquals("a\nb", applyEditorTypingAssist(TextFieldValue("a"), TextFieldValue("a\nb")).text)
  }
}
