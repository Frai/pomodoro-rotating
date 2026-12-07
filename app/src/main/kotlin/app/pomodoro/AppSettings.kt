package app.pomodoro

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Preferences that are about the app, not the timer lengths. Stored on the phone only. */
class AppSettings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _autoAmbient = MutableStateFlow(prefs.getBoolean(KEY_AUTO_AMBIENT, true))

    /** Switch to the ambient screen after a while without touching a running timer. */
    val autoAmbient: StateFlow<Boolean> = _autoAmbient.asStateFlow()

    fun setAutoAmbient(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_AMBIENT, enabled).apply()
        _autoAmbient.value = enabled
    }

    private companion object {
        const val KEY_AUTO_AMBIENT = "auto_ambient"
    }
}
