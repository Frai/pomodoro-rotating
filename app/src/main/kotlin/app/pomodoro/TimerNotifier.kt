package app.pomodoro

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.media.AudioAttributes
import android.provider.Settings
import app.pomodoro.core.Phase
import app.pomodoro.core.TimerState
import app.pomodoro.core.ongoingNotice
import app.pomodoro.core.phaseEndNotice

/**
 * Owns both notifications:
 *  - the silent ongoing countdown while a phase is in progress (the system draws
 *    and updates the time itself, so it stays right even if this process dies);
 *  - the alert when a phase ends, with a Start button for the next one.
 */
class TimerNotifier(
    private val context: Context,
    private val repository: TimerRepository,
) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    init {
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_TIMER,
                context.getString(R.string.channel_timer_name),
                NotificationManager.IMPORTANCE_LOW, // silent: a status display, not an alert
            ).apply {
                description = context.getString(R.string.channel_timer_description)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setShowBadge(false)
            },
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_PHASE_END,
                context.getString(R.string.channel_phase_end_name),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = context.getString(R.string.channel_phase_end_description)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                enableVibration(true)
                // Played as an alarm so that Do Not Disturb's "alarms" exception lets it
                // through: a focus session often runs with Do Not Disturb on.
                setSound(
                    Settings.System.DEFAULT_NOTIFICATION_URI,
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
            },
        )
    }

    /** Re-posts from the current state, e.g. right after notification permission is granted. */
    fun refresh() = update(repository.state.value)

    fun update(state: TimerState) {
        // Starting the next phase answers the alert, so clear it.
        if (state.running) manager.cancel(ID_PHASE_END)

        val notice = repository.timer.ongoingNotice(state, repository.nowMs())
        if (notice == null) {
            manager.cancel(ID_ONGOING)
            return
        }

        val builder = Notification.Builder(context, CHANNEL_TIMER)
            .setSmallIcon(R.drawable.ic_stat_timer)
            .setColor(accent(state.phase))
            .setContentTitle(notice.title)
            .setContentText(notice.text)
            .setCategory(Notification.CATEGORY_STOPWATCH)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openAppIntent())

        val countdownMs = notice.countdownMs
        if (countdownMs != null) {
            builder
                .setShowWhen(true)
                .setWhen(System.currentTimeMillis() + countdownMs)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
        } else {
            builder.setShowWhen(false)
        }

        // Without notification permission this is silently dropped; the timer still works.
        manager.notify(ID_ONGOING, builder.build())
    }

    /** [completed] is the phase that just ran out; [state] is where the timer waits now. */
    fun postPhaseEnd(completed: Phase, state: TimerState) {
        val notice = repository.timer.phaseEndNotice(completed, state)

        val start = Notification.Action.Builder(
            Icon.createWithResource(context, R.drawable.ic_stat_timer),
            notice.actionLabel,
            PendingIntent.getBroadcast(
                context,
                REQUEST_START,
                Intent(context, TimerActionReceiver::class.java).setAction(TimerActionReceiver.ACTION_START),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            ),
        ).build()

        val alert = Notification.Builder(context, CHANNEL_PHASE_END)
            .setSmallIcon(R.drawable.ic_stat_timer)
            .setColor(accent(state.phase))
            .setContentTitle(notice.title)
            .setContentText(notice.text)
            .setCategory(Notification.CATEGORY_ALARM)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent())
            .addAction(start)
            .build()

        manager.notify(ID_PHASE_END, alert)
    }

    private fun accent(phase: Phase): Int = if (phase == Phase.FOCUS) COLOR_FOCUS else COLOR_BREAK

    private fun openAppIntent(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(
            context,
            REQUEST_OPEN_APP,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private companion object {
        const val CHANNEL_TIMER = "timer"
        const val CHANNEL_PHASE_END = "phase_end"
        const val ID_ONGOING = 1
        const val ID_PHASE_END = 2
        const val REQUEST_OPEN_APP = 1
        const val REQUEST_START = 3
        const val COLOR_FOCUS = 0xFFFF6B4A.toInt()
        const val COLOR_BREAK = 0xFF36D1B5.toInt()
    }
}
