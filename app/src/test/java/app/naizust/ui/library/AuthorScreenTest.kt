package app.naizust.ui.library

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.naizust.library.LibraryAuthor
import app.naizust.library.LibraryItem
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AuthorScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<Any?>()
    private val arion = LibraryItem("id1", "Арион", "Александр Пушкин", "1827", known = true)

    private fun show(poems: AuthorPoems) = compose.setContent {
        AuthorScreen(
            name = "Александр Пушкин",
            author = LibraryAuthor("Александр Пушкин", 362, "1799–1837", "Родился в Москве."),
            query = "",
            poems = poems,
            favorite = false,
            onFavorite = {},
            onQuery = { events += it },
            onKnown = { events += it },
            onDecade = { events += it },
            onReset = { events += "reset" },
            onPoem = { events += it },
            onBack = {},
        )
    }

    @Test
    fun `poems are searched, filtered and opened`() {
        show(AuthorPoems(listOf(arion), listOf(1820, NO_DATE), hasKnown = true, decade = null, known = false))
        compose.onNodeWithText("1827").assertIsDisplayed()
        compose.onNodeWithText("Стихотворение или строка").performTextInput("ар")
        compose.onNodeWithText("Известные").performClick()
        compose.onNodeWithText("Годы").performClick()
        compose.onNodeWithText("Без даты").assertIsDisplayed()
        compose.onNodeWithText("1820-е").performClick()
        compose.onNodeWithText("Арион").performClick()
        assertEquals(listOf("ар", true, 1820, "id1"), events)
    }

    @Test
    fun `new results are shown from the beginning`() {
        val many = List(100) { arion.copy(id = "$it", title = "Стих $it") }
        show(AuthorPoems(many, listOf(1820, 1830), hasKnown = true, decade = null, known = false))
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(80)
        compose.onNodeWithText("Стих 0").assertDoesNotExist()
        compose.onNodeWithText("Известные").performClick()
        compose.onNodeWithText("Стих 0").assertIsDisplayed()
    }

    @Test
    fun `chosen years can be dropped`() {
        show(AuthorPoems(listOf(arion), listOf(1820, NO_DATE), hasKnown = true, decade = 1820, known = true))
        compose.onNodeWithText("Известные").assertIsSelected()
        compose.onNodeWithText("1820-е").assertIsSelected().performClick()
        compose.onNodeWithText("Все годы").performClick()
        assertEquals(listOf<Any?>(null), events)
    }

    @Test
    fun `filters that change nothing are not offered`() {
        show(AuthorPoems(listOf(arion), listOf(1820), hasKnown = false, decade = null, known = false))
        compose.onNodeWithText("Известные").assertDoesNotExist()
        compose.onNodeWithText("Годы").assertDoesNotExist()
    }

    @Test
    fun `biography is opened and closed`() {
        show(AuthorPoems(listOf(arion), listOf(1820), hasKnown = false, decade = null, known = false))
        compose.onNodeWithText("Родился в Москве.").assertIsDisplayed()
        compose.onNodeWithText("Подробнее").performClick()
        compose.onNodeWithText("Свернуть").performClick()
        compose.onNodeWithText("Подробнее").assertIsDisplayed()
    }

    @Test
    fun `nothing found offers a reset`() {
        show(AuthorPoems(emptyList(), listOf(1820, 1830), hasKnown = true, decade = 1830, known = true))
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Сбросить поиск и фильтры"))
        compose.onNodeWithText("Сбросить поиск и фильтры").performClick()
        assertEquals(listOf<Any?>("reset"), events)
    }
}
