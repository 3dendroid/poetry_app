package app.naizust

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.naizust.poems.NewPoem
import app.naizust.poems.PoemsDatabase
import app.naizust.poems.PoemsRepository
import java.time.Clock
import java.time.Duration
import java.time.LocalTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class ReminderTest {
    private val app = ApplicationProvider.getApplicationContext<NaizustApplication>()
    private val alarms = shadowOf(app.getSystemService(AlarmManager::class.java))
    private val notifications = shadowOf(app.getSystemService(NotificationManager::class.java))

    /** Learned three days ago, so it was to be repeated the day before yesterday. */
    private suspend fun learn(title: String) {
        val db = androidx.room.Room.databaseBuilder(app, PoemsDatabase::class.java, "naizust.db").build()
        val poems = PoemsRepository(db, Clock.offset(Clock.systemDefaultZone(), Duration.ofDays(-3)))
        val id = poems.add(NewPoem(null, title, "Я", null, "Раз"))
        poems.startAttempt(id, 0..0)
        poems.acceptLine(id, 0)
        db.close()
    }

    @Test
    fun `daily alarm follows the setting and comes back after a restart of the phone`() {
        assertNull(alarms.peekNextScheduledAlarm())
        Settings(app).reminder = true
        ReminderReceiver().onReceive(app, Intent(Intent.ACTION_BOOT_COMPLETED))
        val alarm = alarms.peekNextScheduledAlarm()!!
        val time = java.time.Instant.ofEpochMilli(alarm.triggerAtMs).atZone(java.time.ZoneId.systemDefault()).toLocalTime()
        assertEquals(LocalTime.of(18, 0), time)
        assertEquals(AlarmManager.INTERVAL_DAY, alarm.intervalMs)
        Settings(app).reminder = false
        updateReminder(app)
        assertNull(alarms.peekNextScheduledAlarm())
    }

    @Test
    fun `reminds only when there is something to repeat`() = runTest {
        remind(app)
        assertEquals(0, notifications.size())
        learn("Парус")
        remind(app)
        val shown = notifications.allNotifications.single()
        assertEquals("Пора повторить", shown.extras.getString(Notification.EXTRA_TITLE))
        assertEquals("Парус", shown.extras.getString(Notification.EXTRA_TEXT))
        assertEquals(true, shadowOf(shown.contentIntent).savedIntent.getBooleanExtra(OPEN_HOME, false))
    }
}
