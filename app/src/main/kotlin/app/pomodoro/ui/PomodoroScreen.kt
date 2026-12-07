package app.pomodoro.ui

import android.content.res.Configuration
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pomodoro.ClipState
import app.pomodoro.TimerUi
import app.pomodoro.core.Phase
import app.pomodoro.core.TimerConfig
import kotlinx.coroutines.delay

@Composable
private fun fixedSp(size: Float): TextUnit = fixedSpOf(size)

/** How long a running timer can go untouched before the ambient screen takes over. */
private const val AMBIENT_IDLE_MS = 30_000L

private fun TimerUi.phaseLabel(): String = when (phase) {
    Phase.FOCUS -> "FOCUS"
    Phase.SHORT_BREAK -> "SHORT BREAK"
    Phase.LONG_BREAK -> "LONG BREAK"
}

private fun TimerUi.clock(): String = "%02d:%02d".format(remainingSeconds / 60, remainingSeconds % 60)

@Composable
fun PomodoroScreen(
    ui: TimerUi,
    clips: ClipState,
    clipActions: ClipActions,
    onToggle: () -> Unit,
    onSkip: () -> Unit,
    onReset: () -> Unit,
    onConfigChange: (TimerConfig) -> Unit,
    onAutoAmbientChange: (Boolean) -> Unit,
) {
    val focus = ui.phase == Phase.FOCUS
    val accent by animateColorAsState(if (focus) Palette.FocusAccent else Palette.BreakAccent, tween(600), label = "accent")
    val base by animateColorAsState(if (focus) Palette.FocusBase else Palette.BreakBase, tween(600), label = "base")
    val glow by animateColorAsState(if (focus) Palette.FocusGlow else Palette.BreakGlow, tween(600), label = "glow")
    val progress by animateFloatAsState(ui.progress, tween(300, easing = LinearEasing), label = "progress")

    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    var showSettings by remember { mutableStateOf(false) }
    var ambient by rememberSaveable { mutableStateOf(false) }
    val openAmbient = { ambient = true }

    // A touch restarts the idle wait. Counting touches (not moves) keeps this cheap.
    var touches by remember { mutableIntStateOf(0) }
    LaunchedEffect(ui.running, ui.autoAmbient, ambient, touches) {
        if (ui.running && ui.autoAmbient && !ambient) {
            delay(AMBIENT_IDLE_MS)
            ambient = true
        }
    }
    // Settings can only change while a fresh phase waits to start; offer them only then.
    val openSettings: (() -> Unit)? = if (ui.canEditSettings) ({ showSettings = true }) else null
    if (showSettings && ui.canEditSettings) {
        SettingsDialog(
            config = ui.config,
            accent = accent,
            clips = clips,
            clipActions = clipActions,
            autoAmbient = ui.autoAmbient,
            onAutoAmbientChange = onAutoAmbientChange,
            onChange = onConfigChange,
            onDismiss = { showSettings = false },
        )
    }

    if (ambient) {
        AmbientScreen(ui, accent, onExit = { ambient = false })
        return
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.changes.any { it.pressed != it.previousPressed }) touches++
                    }
                }
            }
            .drawBehind {
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(glow, base),
                        center = Offset(size.width * 0.5f, size.height * 0.4f),
                        radius = size.maxDimension * 0.65f,
                    ),
                )
            }
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        AnimatedContent(
            targetState = landscape,
            transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(250)) },
            label = "orientation",
        ) { isLandscape ->
            if (isLandscape) {
                LandscapeContent(ui, accent, progress, onToggle, onSkip, onReset, openSettings, openAmbient)
            } else {
                PortraitContent(ui, accent, progress, onToggle, onSkip, onReset, openSettings, openAmbient)
            }
        }
    }
}

@Composable
internal fun PortraitContent(
    ui: TimerUi,
    accent: Color,
    progress: Float,
    onToggle: () -> Unit,
    onSkip: () -> Unit,
    onReset: () -> Unit,
    onOpenSettings: (() -> Unit)?,
    onOpenAmbient: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // Fixed height, so the ring does not shift when the settings button comes and goes.
        Box(Modifier.fillMaxWidth().height(48.dp), contentAlignment = Alignment.Center) {
            BasicText(
                ui.phaseLabel(),
                style = TextStyle(color = accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 2.sp),
            )
            Box(Modifier.align(Alignment.CenterStart)) {
                RoundButton(Glyph.Moon, "Ambient mode", 48.dp, Palette.ButtonFill, Palette.Text, 22.dp, onOpenAmbient)
            }
            if (onOpenSettings != null) {
                Box(Modifier.align(Alignment.CenterEnd)) {
                    RoundButton(Glyph.Sliders, "Timer settings", 48.dp, Palette.ButtonFill, Palette.Text, 22.dp, onOpenSettings)
                }
            }
        }

        Box(
            Modifier
                .widthIn(max = 320.dp)
                .fillMaxWidth()
                .aspectRatio(1f),
            contentAlignment = Alignment.Center,
        ) {
            ProgressRing(progress, accent, Modifier.fillMaxSize())
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                BasicText(
                    ui.clock(),
                    maxLines = 1,
                    softWrap = false,
                    style = TextStyle(
                        color = Palette.Text,
                        fontSize = fixedSp(72f),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Light,
                        letterSpacing = (-1).sp,
                    ),
                )
                BasicText(
                    ui.totalMinutesLabel(),
                    style = TextStyle(color = Palette.Muted, fontSize = 13.sp),
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SessionDots(ui.session, ui.sessions, ui.phase != Phase.FOCUS, accent)
            BasicText("Session ${ui.session} of ${ui.sessions}", style = TextStyle(color = Palette.Muted, fontSize = 13.sp))
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(28.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundButton(Glyph.Reset, "Reset this phase", 56.dp, Palette.ButtonFill, Palette.Text, 24.dp, onReset)
                RoundButton(
                    glyph = if (ui.running) Glyph.Pause else Glyph.Play,
                    description = if (ui.running) "Pause timer" else "Start timer",
                    size = 88.dp,
                    fill = accent,
                    tint = Palette.OnAccent,
                    iconSize = 32.dp,
                    onClick = onToggle,
                )
                RoundButton(Glyph.Skip, "Skip to next phase", 56.dp, Palette.ButtonFill, Palette.Text, 24.dp, onSkip)
            }
            BasicText("Turn sideways for big digits", style = TextStyle(color = Palette.Muted, fontSize = 12.sp))
        }
    }
}

@Composable
internal fun LandscapeContent(
    ui: TimerUi,
    accent: Color,
    progress: Float,
    onToggle: () -> Unit,
    onSkip: () -> Unit,
    onReset: () -> Unit,
    onOpenSettings: (() -> Unit)?,
    onOpenAmbient: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp, vertical = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(40.dp),
    ) {
        Column(
            Modifier
                .weight(1f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
        ) {
            BasicText(
                ui.phaseLabel(),
                style = TextStyle(color = accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 2.sp),
            )
            BasicText(
                ui.clock(),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                style = TextStyle(
                    color = Palette.Text,
                    fontSize = fixedSp(150f),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Light,
                    letterSpacing = (-4).sp,
                    textAlign = TextAlign.Start,
                ),
            )
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Palette.Track),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(progress)
                        .fillMaxHeight()
                        .background(accent),
                )
            }
        }

        Column(
            Modifier
                .width(200.dp)
                .fillMaxHeight(),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Fixed size, so the dots do not shift when the settings button comes and goes.
                Row(Modifier.height(48.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    RoundButton(Glyph.Moon, "Ambient mode", 48.dp, Palette.ButtonFill, Palette.Text, 22.dp, onOpenAmbient)
                    Box(Modifier.size(48.dp)) {
                        if (onOpenSettings != null) {
                            RoundButton(Glyph.Sliders, "Timer settings", 48.dp, Palette.ButtonFill, Palette.Text, 22.dp, onOpenSettings)
                        }
                    }
                }
                SessionDots(ui.session, ui.sessions, ui.phase != Phase.FOCUS, accent)
                BasicText("Session ${ui.session} of ${ui.sessions}", style = TextStyle(color = Palette.Muted, fontSize = 13.sp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundButton(Glyph.Reset, "Reset this phase", 48.dp, Palette.ButtonFill, Palette.Text, 22.dp, onReset)
                RoundButton(
                    glyph = if (ui.running) Glyph.Pause else Glyph.Play,
                    description = if (ui.running) "Pause timer" else "Start timer",
                    size = 72.dp,
                    fill = accent,
                    tint = Palette.OnAccent,
                    iconSize = 28.dp,
                    onClick = onToggle,
                )
                RoundButton(Glyph.Skip, "Skip to next phase", 48.dp, Palette.ButtonFill, Palette.Text, 22.dp, onSkip)
            }
        }
    }
}

private fun TimerUi.totalMinutesLabel(): String =
    if (phase == Phase.FOCUS) "$totalMinutes min focus" else "$totalMinutes min break"

private val previewUi = TimerUi(
    phase = Phase.FOCUS,
    session = 1,
    sessions = 4,
    remainingSeconds = 15 * 60 + 12,
    totalMinutes = 25,
    progress = 0.39f,
    running = false,
    config = TimerConfig(),
    canEditSettings = true,
    autoAmbient = true,
)

@Preview(name = "Portrait", widthDp = 411, heightDp = 923, showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun PortraitPreview() {
    Box(Modifier.background(Palette.FocusBase)) {
        PortraitContent(previewUi, Palette.FocusAccent, previewUi.progress, {}, {}, {}, {}, {})
    }
}

@Preview(name = "Landscape", widthDp = 923, heightDp = 411, showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun LandscapePreview() {
    Box(Modifier.background(Palette.FocusBase)) {
        LandscapeContent(previewUi, Palette.FocusAccent, previewUi.progress, {}, {}, {}, {}, {})
    }
}
