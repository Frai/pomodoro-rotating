package app.pomodoro

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import app.pomodoro.core.Phase
import app.pomodoro.core.alertSlotFor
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
    private val clips: ClipStore,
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
        // An early build used one shared alert channel; a channel's sound cannot be
        // changed after creation, so the alerts now have a channel each.
        manager.deleteNotificationChannel(LEGACY_CHANNEL_PHASE_END)
        manager.createNotificationChannel(
            alertChannel(
                id = CHANNEL_FOCUS_END,
                nameRes = R.string.channel_focus_end_name,
                descriptionRes = R.string.channel_focus_end_description,
                soundRes = R.raw.focus_done,
            ),
        )
        manager.createNotificationChannel(
            alertChannel(
                id = CHANNEL_BREAK_END,
                nameRes = R.string.channel_break_end_name,
                descriptionRes = R.string.channel_break_end_description,
                soundRes = R.raw.break_over,
            ),
        )
        // Used when the user recorded their own clip: the app plays it itself (a
        // channel cannot play a file from private storage), so the notification
        // only vibrates.
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_QUIET_END,
                context.getString(R.string.channel_quiet_end_name),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = context.getString(R.string.channel_quiet_end_description)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                enableVibration(true)
                setSound(null, null)
            },
        )
    }

    private fun alertChannel(id: String, nameRes: Int, descriptionRes: Int, soundRes: Int) =
        NotificationChannel(id, context.getString(nameRes), NotificationManager.IMPORTANCE_HIGH).apply {
            description = context.getString(descriptionRes)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            enableVibration(true)
            // Played as an alarm so that Do Not Disturb's "alarms" exception lets it
            // through: a focus session often runs with Do Not Disturb on.
            setSound(
                Uri.parse("android.resource://${context.packageName}/$soundRes"),
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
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
            // Pause or Resume depending on state, and Skip; no need to unlock or open the app.
            .addAction(
                if (state.running) action("Pause", TimerActionReceiver.ACTION_PAUSE, REQUEST_PAUSE)
                else action("Resume", TimerActionReceiver.ACTION_START, REQUEST_RESUME),
            )
            .addAction(action("Skip", TimerActionReceiver.ACTION_SKIP, REQUEST_SKIP))

        // Android 16 "Live updates": ask for the status-bar chip and lock-screen
        // placement. The chip shows the chronometer below as a live countdown.
        // This is only a request; the system decides, and the user can switch it off
        // per app. Older versions ignore it.
        if (Build.VERSION.SDK_INT_FULL >= Build.VERSION_CODES_FULL.BAKLAVA_1) {
            builder.setRequestPromotedOngoing(true)
            if (!state.running) {
                // Paused has no countdown to show, so the chip gets a word instead.
                builder.setShortCriticalText("Paused")
            }
        }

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

        val start = action(notice.actionLabel, TimerActionReceiver.ACTION_START, REQUEST_START)

        val channel = when {
            clips.has(alertSlotFor(completed)) -> CHANNEL_QUIET_END
            completed == Phase.FOCUS -> CHANNEL_FOCUS_END
            else -> CHANNEL_BREAK_END
        }
        val alert = Notification.Builder(context, channel)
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

    /** A button that sends [action] to the app's own non-exported receiver. */
    private fun action(label: String, action: String, requestCode: Int): Notification.Action =
        Notification.Action.Builder(
            Icon.createWithResource(context, R.drawable.ic_stat_timer),
            label,
            PendingIntent.getBroadcast(
                context,
                requestCode,
                Intent(context, TimerActionReceiver::class.java).setAction(action),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            ),
        ).build()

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
        const val CHANNEL_FOCUS_END = "focus_end"
        const val CHANNEL_BREAK_END = "break_end"
        const val CHANNEL_QUIET_END = "quiet_end"
        const val LEGACY_CHANNEL_PHASE_END = "phase_end"
        const val ID_ONGOING = 1
        const val ID_PHASE_END = 2
        const val REQUEST_OPEN_APP = 1
        const val REQUEST_START = 3
        const val REQUEST_PAUSE = 4
        const val REQUEST_SKIP = 5
        const val REQUEST_RESUME = 6
        const val COLOR_FOCUS = 0xFFFF6B4A.toInt()
        const val COLOR_BREAK = 0xFF36D1B5.toInt()
    }
}
