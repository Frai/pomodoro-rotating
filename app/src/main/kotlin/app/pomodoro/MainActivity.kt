package app.pomodoro

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pomodoro.core.AlertSlot
import app.pomodoro.ui.ClipActions
import app.pomodoro.ui.PomodoroScreen

class MainActivity : ComponentActivity() {
    private val viewModel: TimerViewModel by viewModels()

    // The timer works with or without the permission; granting it only adds the
    // lock-screen countdown, which is posted as soon as the answer comes in.
    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
            (application as PomodoroApp).notifier.refresh()
        }

    private val clips get() = (application as PomodoroApp).clips

    // Asked the first time the user taps Record; the tap that asked carries on once granted.
    private var slotWaitingForMicrophone: AlertSlot? = null
    private val microphonePermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            val slot = slotWaitingForMicrophone
            slotWaitingForMicrophone = null
            if (granted && slot != null) clips.startRecording(slot) else clips.microphoneDenied()
        }

    private val clipActions = ClipActions(
        onRecord = ::onRecord,
        onStopRecording = { clips.stopRecording() },
        onPlay = { clips.play(it) },
        onStopPlayback = { clips.stopPlayback() },
        onDelete = { clips.delete(it) },
        onEnabledChange = { slot, enabled -> clips.setEnabled(slot, enabled) },
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            val ui by viewModel.ui.collectAsStateWithLifecycle()
            val clipState by clips.state.collectAsStateWithLifecycle()
            PomodoroScreen(
                ui = ui,
                clips = clipState,
                clipActions = clipActions,
                onToggle = ::onToggle,
                onSkip = viewModel::onSkip,
                onReset = viewModel::onReset,
                onConfigChange = viewModel::onConfigChange,
                onAutoAmbientChange = viewModel::onAutoAmbientChange,
            )
        }
    }

    override fun onStop() {
        // A take left running behind the user's back is the one thing worth stopping here.
        clips.stopRecording()
        super.onStop()
    }

    private fun onRecord(slot: AlertSlot) {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            clips.startRecording(slot)
        } else {
            slotWaitingForMicrophone = slot
            microphonePermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun onToggle() {
        // Ask the first time the user starts the timer, not at launch.
        if (!viewModel.ui.value.running) askForNotificationPermission()
        viewModel.onToggle()
    }

    private fun askForNotificationPermission() {
        val granted = checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (!granted) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}
