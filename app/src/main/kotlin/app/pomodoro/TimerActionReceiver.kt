package app.pomodoro

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield

/**
 * Handles the alarm at the end of a phase and the buttons on the notifications
 * (Start, Pause, Skip). Not exported: only this app's own pending intents can reach it.
 * Unknown actions are ignored.
 */
class TimerActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as PomodoroApp
        when (intent.action) {
            ACTION_PHASE_END -> {
                // Keep the process alive while the user's recording plays out; without
                // this the system may stop the process as soon as we return.
                val pending = goAsync()
                app.repository.refresh()
                CoroutineScope(Dispatchers.Main.immediate).launch {
                    try {
                        yield() // let the app's completion listener start the clip
                        app.clips.awaitIdle(HOLD_FOR_CLIP_MS)
                    } finally {
                        pending.finish()
                    }
                }
            }
            ACTION_START -> app.repository.start()
            ACTION_PAUSE -> app.repository.pause()
            ACTION_SKIP -> app.repository.skip()
        }
    }

    companion object {
        const val ACTION_PHASE_END = "app.pomodoro.action.PHASE_END"
        const val ACTION_START = "app.pomodoro.action.START"
        const val ACTION_PAUSE = "app.pomodoro.action.PAUSE"
        const val ACTION_SKIP = "app.pomodoro.action.SKIP"

        /** A broadcast may run about ten seconds; a clip is at most eight. */
        private const val HOLD_FOR_CLIP_MS = 9_000L
    }
}
