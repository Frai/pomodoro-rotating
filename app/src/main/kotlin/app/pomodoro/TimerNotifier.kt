package app.pomodoro

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import app.pomodoro.core.Phase
import app.pomodoro.core.TimerState
import app.pomodoro.core.ongoingNotice

/**
 * Keeps the ongoing lock-screen notification in step with the timer. While the
 * timer runs, the system itself counts the time down, so the notification stays
 * correct even when this process is killed.
 */
class TimerNotifier(
    private val context: Context,
    private val repository: TimerRepository,
) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    init {
        val channel = NotificationChannel(
            CHANNEL_TIMER,
            context.getString(R.string.channel_timer_name),
            NotificationManager.IMPORTANCE_LOW, // silent: it is a status display, not an alert
        ).apply {
            description = context.getString(R.string.channel_timer_description)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    /** Re-posts from the current state, e.g. right after notification permission is granted. */
    fun refresh() = update(repository.state.value)

    fun update(state: TimerState) {
        val notice = repository.timer.ongoingNotice(state, repository.nowMs())
        if (notice == null) {
            manager.cancel(ID_ONGOING)
            return
        }

        val builder = Notification.Builder(context, CHANNEL_TIMER)
            .setSmallIcon(R.drawable.ic_stat_timer)
            .setColor(if (state.phase == Phase.FOCUS) COLOR_FOCUS else COLOR_BREAK)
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
        const val ID_ONGOING = 1
        const val REQUEST_OPEN_APP = 1
        const val COLOR_FOCUS = 0xFFFF6B4A.toInt()
        const val COLOR_BREAK = 0xFF36D1B5.toInt()
    }
}
