package app.pomodoro

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class PomodoroApp : Application() {
    /** Created on first use, then shared by the screen, notifications and alarms. */
    val repository: TimerRepository by lazy { TimerRepository(this) }
    val notifier: TimerNotifier by lazy { TimerNotifier(this, repository) }

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        // Whatever changes the timer (screen, later buttons and alarms), the notification follows.
        appScope.launch { repository.state.collect { notifier.update(it) } }
    }
}
