package app.pomodoro

import android.app.Application

class PomodoroApp : Application() {
    /** Created on first use, then shared by the screen, notifications and alarms. */
    val repository: TimerRepository by lazy { TimerRepository(this) }
}
