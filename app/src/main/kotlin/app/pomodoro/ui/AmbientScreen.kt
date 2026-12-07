package app.pomodoro.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowInsets as PlatformInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pomodoro.TimerUi
import app.pomodoro.core.Phase
import app.pomodoro.core.driftForMinute
import kotlinx.coroutines.delay

/** Brightness while ambient: dim enough for a bedside desk, bright enough to read from arm's length. */
private const val AMBIENT_BRIGHTNESS = 0.05f

private const val MINUTE_MS = 60_000L

// Dimmed copies of the main palette. On an OLED panel dark pixels are off, and
// dim ones age slower, so ambient keeps the lit area small and the light low.
private val DimText = Color(0xFFF4F1F5).copy(alpha = 0.55f)
private val DimMuted = Color(0xFFA39BAD).copy(alpha = 0.45f)
private val DimTrack = Color(0xFF1C1A20)

/**
 * Pure black, a thin ring and dim digits for a phone left on a desk. The layout
 * drifts a few dp each minute to avoid burn-in. Tap anywhere, or press Back, to leave.
 */
@Composable
fun AmbientScreen(ui: TimerUi, accent: Color, onExit: () -> Unit) {
    AmbientWindowEffect()
    BackHandler(onBack = onExit)

    val minute by produceState(System.currentTimeMillis() / MINUTE_MS) {
        while (true) {
            delay(MINUTE_MS - System.currentTimeMillis() % MINUTE_MS)
            value = System.currentTimeMillis() / MINUTE_MS
        }
    }
    val drift = driftForMinute(minute)
    val dim = accent.copy(alpha = 0.6f)

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onExit,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.offset(drift.dx.dp, drift.dy.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            BasicText(
                ui.ambientLabel(),
                style = TextStyle(color = dim, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 2.sp),
            )
            Box(
                Modifier
                    .widthIn(max = 260.dp)
                    .fillMaxWidth(0.8f)
                    .aspectRatio(1f),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val stroke = 2.dp.toPx()
                    val diameter = size.minDimension - stroke
                    val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                    val arc = Size(diameter, diameter)
                    drawArc(DimTrack, 0f, 360f, false, topLeft, arc, style = Stroke(stroke))
                    drawArc(dim, -90f, 360f * ui.progress, false, topLeft, arc, style = Stroke(stroke, cap = StrokeCap.Round))
                }
                BasicText(
                    "%02d:%02d".format(ui.remainingSeconds / 60, ui.remainingSeconds % 60),
                    maxLines = 1,
                    softWrap = false,
                    style = TextStyle(
                        color = DimText,
                        fontSize = fixedSpOf(56f),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Light,
                    ),
                )
            }
            BasicText(
                "Session ${ui.session} of ${ui.sessions}",
                style = TextStyle(color = DimMuted, fontSize = 13.sp),
            )
            BasicText("Tap to wake", style = TextStyle(color = DimMuted, fontSize = 12.sp))
        }
    }
}

private fun TimerUi.ambientLabel(): String {
    val name = when (phase) {
        Phase.FOCUS -> "FOCUS"
        Phase.SHORT_BREAK -> "SHORT BREAK"
        Phase.LONG_BREAK -> "LONG BREAK"
    }
    return when {
        running -> name
        progress <= 0f -> "$name  READY"
        else -> "$name  PAUSED"
    }
}

/** Keeps the screen on, turns it down and hides the system bars while ambient is showing. */
@Composable
private fun AmbientWindowEffect() {
    val view = LocalView.current
    DisposableEffect(view) {
        val window = view.context.findActivity()?.window
        if (window == null) {
            onDispose { }
        } else {
            val before = window.attributes.screenBrightness
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            window.attributes = window.attributes.apply { screenBrightness = AMBIENT_BRIGHTNESS }
            window.insetsController?.let {
                it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                it.hide(PlatformInsets.Type.systemBars())
            }
            onDispose {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                window.attributes = window.attributes.apply { screenBrightness = before }
                window.insetsController?.show(PlatformInsets.Type.systemBars())
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
