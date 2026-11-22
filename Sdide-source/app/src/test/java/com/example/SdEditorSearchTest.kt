package com.example

import androidx.compose.ui.text.TextRange
import com.example.sdide.ui.SdEditorSearch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SdEditorSearchTest {
  @Test
  fun findsCaseInsensitiveMatchesAndWrapsFromTheEnd() {
    val source = "alpha\nBeta\nALPHA"

    assertEquals(TextRange(11, 16), SdEditorSearch.findNext(source, "alpha", 6, false))
    assertEquals(TextRange(0, 5), SdEditorSearch.findNext(source, "alpha", source.length, false))
    assertNull(SdEditorSearch.findNext(source, "missing", 0, false))
    assertNull(SdEditorSearch.findNext(source, "", 0, false))
  }

  @Test
  fun replaceAllUsesLiteralTextAndHonorsCaseSensitivity() {
    val source = "a.b A.B a.b"

    val insensitive = SdEditorSearch.replaceAll(source, "a.b", "x\$1", caseSensitive = false)
    assertEquals("x\$1 x\$1 x\$1", insensitive.text)
    assertEquals(3, insensitive.replacementCount)

    val sensitive = SdEditorSearch.replaceAll(source, "a.b", "x", caseSensitive = true)
    assertEquals("x A.B x", sensitive.text)
    assertEquals(2, sensitive.replacementCount)
  }
}
