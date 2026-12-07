package app.pomodoro

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Handles the alarm at the end of a phase and the Start button on the phase-end
 * notification. Not exported: only this app's own pending intents can reach it.
 * Unknown actions are ignored.
 */
class TimerActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val repository = (context.applicationContext as PomodoroApp).repository
        when (intent.action) {
            ACTION_PHASE_END -> repository.refresh()
            ACTION_START -> repository.start()
        }
    }

    companion object {
        const val ACTION_PHASE_END = "app.pomodoro.action.PHASE_END"
        const val ACTION_START = "app.pomodoro.action.START"
    }
}
