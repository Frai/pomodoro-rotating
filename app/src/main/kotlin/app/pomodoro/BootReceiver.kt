package app.pomodoro

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Alarms do not survive a reboot. Starting the app process is enough to bring a
 * running timer's alarm back: PomodoroApp re-creates it when the timer state is
 * loaded. Only the system's boot broadcast is handled.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            (context.applicationContext as PomodoroApp).repository.refresh()
        }
    }
}
