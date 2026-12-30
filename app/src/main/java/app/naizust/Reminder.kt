package app.naizust

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.time.LocalTime
import java.time.ZonedDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private const val CHANNEL = "review"
private val TIME = LocalTime.of(18, 0)

/** Opens "My poems" instead of the library. */
const val OPEN_HOME = "home"

/** Turns the daily check on or off as the settings say. Alarms do not survive a restart of the phone, so this is repeated then. */
fun updateReminder(context: Context) {
    val alarms = context.getSystemService(AlarmManager::class.java)
    val check = PendingIntent.getBroadcast(context, 0, Intent(context, ReminderReceiver::class.java), PendingIntent.FLAG_IMMUTABLE)
    if (!Settings(context).reminder) return alarms.cancel(check)
    val now = ZonedDateTime.now()
    val next = now.with(TIME).let { if (it > now) it else it.plusDays(1) }
    alarms.setInexactRepeating(AlarmManager.RTC, next.toInstant().toEpochMilli(), AlarmManager.INTERVAL_DAY, check)
}

/** Gets the daily alarm, and the restart of the phone or an update of the app. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != null) return updateReminder(context)
        val result = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                remind(context)
            } finally {
                result.finish()
            }
        }
    }
}

/** Shows a notification if there is something to repeat. */
suspend fun remind(context: Context) {
    val poems = (context.applicationContext as NaizustApplication).container.poems.due()
    if (poems.isEmpty()) return
    // The language of the app may differ from that of the phone
    val words = context.createConfigurationContext(Settings(context).configuration()).resources
    val manager = context.getSystemService(NotificationManager::class.java)
    manager.createNotificationChannel(
        NotificationChannel(CHANNEL, words.getString(R.string.home_due), NotificationManager.IMPORTANCE_DEFAULT),
    )
    val open = Intent(context, MainActivity::class.java).putExtra(OPEN_HOME, true)
        .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    manager.notify(
        0,
        Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_book)
            .setContentTitle(words.getString(R.string.home_due))
            .setContentText(poems.singleOrNull()?.title ?: words.getQuantityString(R.plurals.poems, poems.size, poems.size))
            .setContentIntent(PendingIntent.getActivity(context, 0, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
            .setAutoCancel(true)
            .build(),
    )
}
