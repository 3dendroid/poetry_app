package app.naizust.ui.about

import org.junit.Assert.assertEquals
import org.junit.Test

class UnwrappedTest {
    @Test
    fun `lines of a paragraph are joined and paragraphs stay`() =
        assertEquals("License\n\n1. Terms of use.\n\nEnd", unwrapped("   License\n\n   1. Terms\n   of use.\n \n   End\n"))
}
