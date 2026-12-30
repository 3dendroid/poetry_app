package app.naizust.ui.library

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.naizust.library.LibraryAuthor
import app.naizust.library.LibraryItem
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
class AuthorScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val events = mutableListOf<Any?>()
    private val arion = LibraryItem("id1", "Арион", "Александр Пушкин", "1827", known = true)

    private var query by mutableStateOf("")
    private var poems by mutableStateOf<AuthorPoems?>(null)

    private fun show(first: AuthorPoems) {
        poems = first
        compose.setContent { Screen() }
    }

    @Composable
    private fun Screen() {
        AuthorScreen(
            name = "Александр Пушкин",
            author = LibraryAuthor("Александр Пушкин", 362, "1799–1837", "Родился в Москве.", "Born in Moscow."),
            query = query,
            poems = poems,
            favorite = false,
            onFavorite = {},
            onQuery = { events += it; query = it },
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

    private fun keyboard(open: Boolean) {
        val insets = WindowInsetsCompat.Builder()
            .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, if (open) 100 else 0))
            .setVisible(WindowInsetsCompat.Type.ime(), open)
            .build()
        compose.runOnUiThread { ViewCompat.dispatchApplyWindowInsets(compose.activity.window.decorView, insets) }
        compose.waitForIdle()
    }

    private fun searchTop() = compose.onNode(hasSetTextAction()).fetchSemanticsNode().boundsInRoot.top

    @Test
    fun `search field stays in place whatever is found`() {
        val many = AuthorPoems(List(100) { arion.copy(id = "$it", title = "Стих $it") }, listOf(1820), hasKnown = false, decade = null, known = false)
        show(many)
        compose.onNodeWithText("1799–1837").assertIsDisplayed()
        keyboard(open = true)
        compose.onNodeWithText("1799–1837").assertDoesNotExist()
        val top = searchTop()
        for (found in listOf(100, 5, 1, 0, 3, 100)) {
            compose.onNode(hasSetTextAction()).performTextReplacement("стих $found")
            poems = many.copy(items = many.items.take(found))
            compose.waitForIdle()
            assertEquals("$found found", top, searchTop(), 0f)
        }
        compose.onNode(hasSetTextAction()).performTextReplacement("")
        compose.waitForIdle()
        assertEquals("erased", top, searchTop(), 0f)

        compose.onNode(hasSetTextAction()).performTextReplacement("стих")
        keyboard(open = false)
        assertEquals("keyboard closed over the results", top, searchTop(), 0f)
        compose.onNode(hasSetTextAction()).performTextReplacement("")
        compose.onNodeWithText("1799–1837").assertIsDisplayed()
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
    @Config(qualifiers = "+en")
    fun `biography is in English in the English interface`() {
        show(AuthorPoems(listOf(arion), listOf(1820), hasKnown = false, decade = null, known = false))
        compose.onNodeWithText("Born in Moscow.").assertIsDisplayed()
        compose.onNodeWithText("Родился в Москве.").assertDoesNotExist()
    }

    @Test
    fun `nothing found offers a reset`() {
        show(AuthorPoems(emptyList(), listOf(1820, 1830), hasKnown = true, decade = 1830, known = true))
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Сбросить поиск и фильтры"))
        compose.onNodeWithText("Сбросить поиск и фильтры").performClick()
        assertEquals(listOf<Any?>("reset"), events)
    }
}
