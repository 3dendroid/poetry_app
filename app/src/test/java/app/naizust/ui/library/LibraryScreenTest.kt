package app.naizust.ui.library

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.naizust.library.LibraryAuthor
import app.naizust.library.LibraryItem
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LibraryScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<String>()

    private fun show(content: LibraryContent) = compose.setContent {
        LibraryScreen(
            query = "",
            content = content,
            favorites = emptySet(),
            onQuery = {},
            onRetry = { events += "retry" },
            onAuthor = { events += it },
            onPoem = { events += it },
            onAddOwn = { events += "own" },
            onHome = { events += "home" },
            onCollections = { events += "collections" },
        )
    }

    @Test
    fun `nothing found offers own text`() {
        show(LibraryContent.Found("ыыы", emptyList(), emptyList()))
        compose.onNodeWithText("Ничего не нашлось. Можно добавить свой текст").assertIsDisplayed()
        compose.onNodeWithText("Свой текст").performClick()
        assertEquals(listOf("own"), events)
    }

    @Test
    fun `author and poem can be opened`() {
        show(
            LibraryContent.Found(
                "п",
                listOf(LibraryAuthor("Александр Пушкин", 401, "1799–1837")),
                listOf(LibraryItem("id1", "Парус", "Михаил Лермонтов")),
            ),
        )
        compose.onNodeWithText("Александр Пушкин").performClick()
        compose.onNodeWithText("Парус").performClick()
        assertEquals(listOf("Александр Пушкин", "id1"), events)
    }

    @Test
    fun `authors are tiles with years`() {
        show(LibraryContent.Authors(listOf(LibraryAuthor("Александр Пушкин", 401, "1799–1837"))))
        compose.onNodeWithText("1799–1837").assertIsDisplayed()
        compose.onNodeWithText("Александр Пушкин").performClick()
        compose.onNodeWithText("Мои стихи").performClick()
        assertEquals(listOf("Александр Пушкин", "home"), events)
    }

    @Test
    fun `failure offers a retry`() {
        show(LibraryContent.Failed)
        compose.onNodeWithText("Повторить").performClick()
        assertEquals(listOf("retry"), events)
    }
}
