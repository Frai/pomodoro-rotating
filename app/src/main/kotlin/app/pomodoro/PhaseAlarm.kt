package app.pomodoro

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import app.pomodoro.core.TimerState

/**
 * Keeps one exact alarm pointed at the end of the running phase, so the phase
 * end is noticed even when the app process has been killed. Alarms are cleared
 * at reboot, so the alarm is re-created whenever the process starts (including
 * from the boot receiver).
 */
class PhaseAlarm(
    private val context: Context,
    private val repository: TimerRepository,
) {
    private val alarms = context.getSystemService(AlarmManager::class.java)

    fun sync(state: TimerState) {
        val nowMs = repository.nowMs()
        val remainingMs = repository.timer.remainingMs(state, nowMs)

        // Nothing to wait for: paused, idle, or already due (the caller handles that).
        if (!state.running || remainingMs <= 0) {
            alarms.cancel(pendingIntent())
            return
        }

        val triggerAtMs = nowMs + remainingMs
        if (alarms.canScheduleExactAlarms()) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAtMs, pendingIntent())
        } else {
            // Exact alarms are not allowed: fall back to a late but still wake-capable alarm.
            alarms.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAtMs, pendingIntent())
        }
    }

    private fun pendingIntent(): PendingIntent {
        val intent = Intent(context, TimerActionReceiver::class.java).setAction(TimerActionReceiver.ACTION_PHASE_END)
        return PendingIntent.getBroadcast(
            context,
            REQUEST_PHASE_END,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private companion object {
        const val REQUEST_PHASE_END = 2
    }
}
