package app.naizust.ui.writing

import android.text.InputType
import org.junit.Assert.assertEquals
import org.junit.Test

class WithoutSuggestionsTest {
    /** Gboard ignores NO_SUGGESTIONS in a plain text field, but not in a visible password. */
    @Test
    fun `field looks like a visible password and keeps capital letters`() {
        val sentences = InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        assertEquals(
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD or
                InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS or sentences,
            withoutSuggestions(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or sentences),
        )
    }
}
