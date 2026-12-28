package app.naizust

import android.content.Context
import android.content.res.Configuration
import androidx.core.content.edit
import java.util.Locale

enum class Theme(val night: Int) {
    System(Configuration.UI_MODE_NIGHT_UNDEFINED),
    Light(Configuration.UI_MODE_NIGHT_NO),
    Dark(Configuration.UI_MODE_NIGHT_YES),
}

/** Russian comes first as the default even on a phone in another language: the poems are Russian. */
enum class Language(val tag: String) { Russian("ru"), English("en") }

class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var theme: Theme
        get() = Theme.entries.find { it.name == prefs.getString("theme", null) } ?: Theme.System
        set(value) = prefs.edit { putString("theme", value.name) }

    var language: Language
        get() = Language.entries.find { it.name == prefs.getString("language", null) } ?: Language.Russian
        set(value) = prefs.edit { putString("language", value.name) }

    /** For [android.app.Activity.applyOverrideConfiguration]: only what the settings change. */
    fun configuration() = Configuration().apply {
        fontScale = 0f // not set: the phone's text size stays
        uiMode = theme.night
        setLocale(Locale.forLanguageTag(language.tag))
    }
}
