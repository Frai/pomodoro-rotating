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
import app.pomodoro.ui.PomodoroScreen

class MainActivity : ComponentActivity() {
    private val viewModel: TimerViewModel by viewModels()

    // The timer works with or without the permission; granting it only adds the
    // lock-screen countdown, which is posted as soon as the answer comes in.
    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
            (application as PomodoroApp).notifier.refresh()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            val ui by viewModel.ui.collectAsStateWithLifecycle()
            PomodoroScreen(
                ui = ui,
                onToggle = ::onToggle,
                onSkip = viewModel::onSkip,
                onReset = viewModel::onReset,
                onConfigChange = viewModel::onConfigChange,
            )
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
