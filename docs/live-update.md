# Live Update (Android 16)

The ongoing countdown notification asks Android to promote it: a status-bar
chip showing the countdown, and prominent placement on the lock screen. This is
a request. Android decides, and the user can turn it off per app.

## What the app does
- Requests promotion with `setRequestPromotedOngoing(true)` on Android 16.1 and
  later (guarded; earlier versions ignore it). Needs `POST_PROMOTED_NOTIFICATIONS`,
  granted automatically.
- Keeps the system-drawn chronometer countdown, so the chip and the lock screen
  stay correct even if the app process is killed.
- While paused, the chip reads "Paused" (`setShortCriticalText`).

## Why no progress bar
`Notification.ProgressStyle` draws a bar that only moves when the app re-posts
the notification. Re-posting every few seconds costs battery and stops when the
process dies, so the bar would freeze. The chronometer is drawn by the system
and never freezes.

## Check on the phone
1. Settings > Notifications > App notifications > Pomodoro: "Live notifications"
   (name varies by version) should be on.
2. Start a timer and leave the app: a chip with the countdown should appear in
   the status bar, and the countdown should show on the lock screen.
3. If no chip appears, the notification was not promoted. The timer and the
   normal ongoing notification still work.
