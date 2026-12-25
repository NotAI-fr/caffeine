package fr.notai.caffeine

import android.content.Context

/** The few values the app remembers. */
class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("caffeine", Context.MODE_PRIVATE)

    /** What a normal tap on the tile does, in minutes. */
    var tapMinutes: Int
        get() = prefs.getInt("tapMinutes", NO_LIMIT)
        set(value) = prefs.edit().putInt("tapMinutes", value).apply()

    /** The last custom time, so the wheels start where the user left them. */
    var customMinutes: Int
        get() = prefs.getInt("customMinutes", 45)
        set(value) = prefs.edit().putInt("customMinutes", value).apply()

    var tileAdded: Boolean
        get() = prefs.getBoolean("tileAdded", false)
        set(value) = prefs.edit().putBoolean("tileAdded", value).apply()
}
