package app.naizust.ui.home

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.naizust.poems.NewPoem
import app.naizust.poems.PoemsDatabase
import app.naizust.poems.PoemsRepository
import app.naizust.ui.MainDispatcherRule
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.time.Clock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HomeViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val db = Room.inMemoryDatabaseBuilder(
        ApplicationProvider.getApplicationContext<Context>(),
        PoemsDatabase::class.java,
    ).build()
    private val poems = PoemsRepository(db, Clock.systemUTC())
    private val vm by lazy { HomeViewModel(poems) }

    @After
    fun close() = db.close()

    private suspend fun message(): HomeMessage = vm.message.first { it != null }!!.also { vm.messageShown() }

    @Test
    fun `saves to a file and loads from it`() = runTest {
        val id = poems.add(NewPoem(null, "Ёлка", "Я", null, "Раз"))
        val file = ByteArrayOutputStream()
        vm.save { file }
        assertEquals(HomeMessage.Saved, message())
        poems.delete(id)
        vm.load { ByteArrayInputStream(file.toByteArray()) }
        assertEquals(HomeMessage.Loaded(1), message())
        assertEquals("Ёлка", poems.list().first().single().title)
    }

    @Test
    fun `failures are reported`() = runTest {
        vm.save { throw IOException("нет места") }
        assertEquals(HomeMessage.SaveFailed, message())
        vm.load { ByteArrayInputStream("фото".toByteArray()) }
        assertEquals(HomeMessage.BadFile, message())
        vm.load { null }
        assertEquals(HomeMessage.BadFile, message())
    }

    @Test
    fun `huge file is refused without reading it whole`() = runTest {
        val endless = object : InputStream() {
            override fun read() = 32
            override fun read(b: ByteArray, off: Int, len: Int) = len
        }
        vm.load { endless }
        assertEquals(HomeMessage.BadFile, message())
    }
}
