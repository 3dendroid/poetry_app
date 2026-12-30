package app.naizust

import android.app.Application

class NaizustApplication : Application() {
    val container by lazy { appContainer(this) }

    override fun onCreate() {
        super.onCreate()
        updateReminder(this)
    }
}
