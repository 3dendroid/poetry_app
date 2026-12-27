package app.naizust

import android.content.Context
import androidx.room.Room
import app.naizust.library.LibraryRepository
import app.naizust.library.openLibrary
import app.naizust.poems.PoemsDatabase
import app.naizust.poems.PoemsRepository
import java.time.Clock

class AppContainer(val poems: PoemsRepository, val library: LibraryRepository, val clock: Clock)

fun appContainer(context: Context): AppContainer {
    val clock = Clock.systemDefaultZone()
    val db = Room.databaseBuilder(context, PoemsDatabase::class.java, "naizust.db").build()
    return AppContainer(PoemsRepository(db, clock), LibraryRepository { openLibrary(context) }, clock)
}
