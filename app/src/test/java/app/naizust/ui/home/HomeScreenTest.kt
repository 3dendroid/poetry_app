package app.naizust.ui.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.naizust.poems.PoemCollection
import app.naizust.poems.PoemSummary
import java.time.Instant
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "+w393dp-h780dp")
class HomeScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val now = Instant.parse("2026-12-27T09:00:00Z")
    private var message by mutableStateOf<HomeMessage?>(null)
    private val events = mutableListOf<String>()

    private fun show(vararg poems: PoemSummary, collections: List<PoemCollection> = emptyList()) = compose.setContent {
        HomeScreen(
            poems = poems.toList(),
            collections = collections,
            now = now,
            zone = ZoneOffset.UTC,
            onOpen = { events += "open $it" },
            onAddFromLibrary = { events += "library" },
            onAddOwn = { events += "own" },
            onCollection = { events += "collection $it" },
            onCreateCollection = { events += "create $it" },
            onSave = { events += "save" },
            onLoad = { events += "load" },
            onSettings = { events += "settings" },
            onAbout = { events += "about" },
            message = message,
            onMessageShown = { message = null },
        )
    }

    private fun poem(id: Long, title: String, clean: Int, total: Int, days: Long?) =
        PoemSummary(id, title, "Александр Пушкин", clean, total, days?.let { now.minus(it, ChronoUnit.DAYS) })

    @Test
    fun `poems to be repeated come first under their own heading`() {
        val today = now.atZone(ZoneOffset.UTC).toLocalDate()
        show(
            poem(1, "Пророк", 3, 12, 1),
            poem(2, "Парус", 12, 12, 9).copy(nextReview = today),
            poem(3, "Зимнее утро", 20, 20, 1).copy(nextReview = today.plusDays(1)),
        )
        fun top(text: String) = compose.onNodeWithText(text).fetchSemanticsNode().positionInRoot.y
        val order = listOf("Пора повторить", "Парус", "Учу", "Пророк", "Зимнее утро")
        assertEquals(order, order.sortedBy(::top))
    }

    @Test
    fun `shows progress and time since the last line`() {
        show(poem(1, "Зимнее утро", 14, 20, 6), poem(2, "Парус", 12, 12, 21), poem(3, "Пророк", 0, 12, null))
        compose.onNodeWithText("учу · 14 из 20 строк · 6 дней назад").assertIsDisplayed()
        compose.onNodeWithText("выучено · 3 недели назад").assertIsDisplayed()
        compose.onNodeWithText("учу · 0 из 12 строк").assertIsDisplayed()
        compose.onNodeWithText("Парус").performClick()
        assertEquals(listOf("open 2"), events)
    }

    @Test
    fun `empty list explains itself and offers both ways to add`() {
        show()
        compose.onNodeWithText("Здесь появятся стихи, которые вы учите").assertIsDisplayed()
        compose.onNodeWithText("Из библиотеки").performClick()
        compose.onNodeWithText("Свой текст").performClick()
        assertEquals(listOf("library", "own"), events)
    }

    @Test
    fun `add button offers both ways`() {
        show(poem(1, "Парус", 0, 12, null))
        compose.onNodeWithText("Добавить").performClick()
        compose.onNodeWithText("Из библиотеки").performClick()
        compose.onNodeWithText("Добавить").performClick()
        compose.onNodeWithText("Свой текст").performClick()
        compose.onNodeWithText("Библиотека").performClick()
        assertEquals(listOf("library", "own", "library"), events)
    }

    @Test
    fun `collections are above the poems`() {
        show(
            poem(1, "Парус", 0, 12, null),
            collections = listOf("О зиме", "О любви", "О море", "О дружбе").mapIndexed { i, name -> PoemCollection(i + 1L, name, 5, 2) },
        )
        compose.onNodeWithText("Парус").assertIsDisplayed()
        compose.onNodeWithText("О зиме").assertIsDisplayed()
        compose.onNodeWithText("О дружбе").performScrollTo().performClick()
        assertEquals(listOf("collection 4"), events)
    }

    @Test
    fun `menu saves and loads even when the list is empty`() {
        show()
        for (item in listOf("Сохранить в файл", "Загрузить из файла", "О библиотеке")) {
            compose.onNodeWithContentDescription("Меню").performClick()
            compose.onNodeWithText(item).performClick()
        }
        assertEquals(listOf("save", "load", "about"), events)
    }

    @Test
    fun `result of loading is shown`() {
        show()
        message = HomeMessage.Loaded(2)
        compose.onNodeWithText("Добавлено стихов: 2").assertIsDisplayed()
    }
}
