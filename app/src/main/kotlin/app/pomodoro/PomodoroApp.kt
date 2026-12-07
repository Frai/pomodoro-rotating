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
    private val alarm: PhaseAlarm by lazy { PhaseAlarm(this, repository) }

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        // Whatever changes the timer (screen, notification buttons, alarms), the
        // lock-screen countdown and the end-of-phase alarm follow.
        appScope.launch {
            repository.state.collect { state ->
                notifier.update(state)
                alarm.sync(state)
            }
        }
        appScope.launch {
            repository.completions.collect { completed ->
                notifier.postPhaseEnd(completed, repository.state.value)
            }
        }
        // Both listeners are running now, so a phase that ended while the process
        // was gone can be announced.
        repository.announceCompletionFoundOnLoad()
    }
}
