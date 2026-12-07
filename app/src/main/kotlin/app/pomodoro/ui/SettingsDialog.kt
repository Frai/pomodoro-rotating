package app.pomodoro.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.pomodoro.ClipState
import app.pomodoro.core.AlertSlot
import app.pomodoro.core.ConfigLimits
import app.pomodoro.core.Presets
import app.pomodoro.core.TimerConfig
import app.pomodoro.core.focusMinutes
import app.pomodoro.core.longBreakMinutes
import app.pomodoro.core.nextMinutes
import app.pomodoro.core.shortBreakMinutes
import app.pomodoro.core.timerConfigOfMinutes

private val SheetFill = Color(0xFF1E1B22)

/** What the settings dialog can do with the user's own recordings. */
class ClipActions(
    val onRecord: (AlertSlot) -> Unit,
    val onStopRecording: () -> Unit,
    val onPlay: (AlertSlot) -> Unit,
    val onStopPlayback: () -> Unit,
    val onDelete: (AlertSlot) -> Unit,
    val onEnabledChange: (AlertSlot, Boolean) -> Unit,
)

/**
 * Timer lengths. Every tap applies at once; the repository only accepts changes
 * while a fresh phase waits to start, and the screen closes this dialog if that
 * stops being true.
 */
@Composable
fun SettingsDialog(
    config: TimerConfig,
    accent: Color,
    clips: ClipState,
    clipActions: ClipActions,
    autoAmbient: Boolean,
    onAutoAmbientChange: (Boolean) -> Unit,
    onChange: (TimerConfig) -> Unit,
    onDismiss: () -> Unit,
) {
    val focus = config.focusMinutes
    val shortBreak = config.shortBreakMinutes
    val longBreak = config.longBreakMinutes
    val sessions = config.sessionsPerCycle

    fun change(f: Int = focus, s: Int = shortBreak, l: Int = longBreak, n: Int = sessions) {
        timerConfigOfMinutes(f, s, l, n)?.let(onChange)
    }

    val maxHeight = (LocalConfiguration.current.screenHeightDp - 48).dp

    fun close() {
        clipActions.onStopRecording()
        clipActions.onStopPlayback()
        onDismiss()
    }

    Dialog(onDismissRequest = ::close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .padding(horizontal = 16.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .heightIn(max = maxHeight)
                .clip(RoundedCornerShape(28.dp))
                .background(SheetFill)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            BasicText("Timers", style = TextStyle(color = Palette.Text, fontSize = 20.sp, fontWeight = FontWeight.SemiBold))

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PresetChip("Classic 25 / 5", config == Presets.classic, accent) { onChange(Presets.classic) }
                PresetChip("Deep work 50 / 10", config == Presets.deepWork, accent) { onChange(Presets.deepWork) }
            }

            StepperRow(
                label = "Focus",
                value = "$focus min",
                canDecrease = nextMinutes(focus, false, ConfigLimits.focusMinutes, true) != focus,
                canIncrease = nextMinutes(focus, true, ConfigLimits.focusMinutes, true) != focus,
                onDecrease = { change(f = nextMinutes(focus, false, ConfigLimits.focusMinutes, true)) },
                onIncrease = { change(f = nextMinutes(focus, true, ConfigLimits.focusMinutes, true)) },
            )
            StepperRow(
                label = "Short break",
                value = "$shortBreak min",
                canDecrease = nextMinutes(shortBreak, false, ConfigLimits.shortBreakMinutes, false) != shortBreak,
                canIncrease = nextMinutes(shortBreak, true, ConfigLimits.shortBreakMinutes, false) != shortBreak,
                onDecrease = { change(s = nextMinutes(shortBreak, false, ConfigLimits.shortBreakMinutes, false)) },
                onIncrease = { change(s = nextMinutes(shortBreak, true, ConfigLimits.shortBreakMinutes, false)) },
            )
            StepperRow(
                label = "Long break",
                value = "$longBreak min",
                canDecrease = nextMinutes(longBreak, false, ConfigLimits.longBreakMinutes, true) != longBreak,
                canIncrease = nextMinutes(longBreak, true, ConfigLimits.longBreakMinutes, true) != longBreak,
                onDecrease = { change(l = nextMinutes(longBreak, false, ConfigLimits.longBreakMinutes, true)) },
                onIncrease = { change(l = nextMinutes(longBreak, true, ConfigLimits.longBreakMinutes, true)) },
            )
            StepperRow(
                label = "Sessions before long break",
                value = "$sessions",
                canDecrease = nextMinutes(sessions, false, ConfigLimits.sessions, false) != sessions,
                canIncrease = nextMinutes(sessions, true, ConfigLimits.sessions, false) != sessions,
                onDecrease = { change(n = nextMinutes(sessions, false, ConfigLimits.sessions, false)) },
                onIncrease = { change(n = nextMinutes(sessions, true, ConfigLimits.sessions, false)) },
            )

            BasicText(
                "Changing the number of sessions starts a fresh cycle.",
                style = TextStyle(color = Palette.Muted, fontSize = 12.sp),
            )

            ToggleRow(
                label = "Ambient screen when idle",
                hint = "Dim black screen after 30 s without a touch while running.",
                checked = autoAmbient,
                accent = accent,
                onChange = onAutoAmbientChange,
            )

            BasicText("Alert voice", style = TextStyle(color = Palette.Text, fontSize = 20.sp, fontWeight = FontWeight.SemiBold))
            ClipRow("When focus ends", AlertSlot.FOCUS_END, clips, clipActions, accent)
            ClipRow("When a break ends", AlertSlot.BREAK_END, clips, clipActions, accent)
            BasicText(
                clips.problem ?: "Without a recording, the phone speaks a random line each time. Recordings are up to 8 seconds and stay on this phone. Plays through Bluetooth when connected, else the phone speaker.",
                style = TextStyle(color = Palette.Muted, fontSize = 12.sp),
            )

            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(accent)
                    .clickable(role = Role.Button, onClick = ::close),
                contentAlignment = Alignment.Center,
            ) {
                BasicText("Done", style = TextStyle(color = Palette.OnAccent, fontSize = 16.sp, fontWeight = FontWeight.SemiBold))
            }
        }
    }
}

@Composable
private fun ToggleRow(label: String, hint: String, checked: Boolean, accent: Color, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            BasicText(label, style = TextStyle(color = Palette.Text, fontSize = 15.sp))
            BasicText(hint, style = TextStyle(color = Palette.Muted, fontSize = 12.sp))
        }
        SwitchPill(checked, accent)
    }
}

@Composable
private fun SwitchPill(checked: Boolean, accent: Color) {
    Box(
        Modifier
            .width(52.dp)
            .height(30.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(if (checked) accent else Palette.ButtonFill),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .padding(3.dp)
                .size(24.dp)
                .clip(CircleShape)
                .background(if (checked) Palette.OnAccent else Palette.Muted),
        )
    }
}

@Composable
private fun ClipRow(label: String, slot: AlertSlot, clips: ClipState, actions: ClipActions, accent: Color) {
    val enabled = slot !in clips.muted
    val recordingThis = clips.recording == slot
    val busyElsewhere = clips.recording != null && !recordingThis
    val saved = slot in clips.saved
    val status = when {
        !enabled -> "Off"
        recordingThis -> "Recording..."
        clips.playing == slot && clips.spoken != null -> "\"${clips.spoken}\""
        saved -> "Your recording"
        else -> "Phone voice, random lines"
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .toggleable(value = enabled, role = Role.Switch) { actions.onEnabledChange(slot, it) },
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                BasicText(label, style = TextStyle(color = Palette.Text, fontSize = 15.sp))
                BasicText(status, style = TextStyle(color = if (recordingThis) accent else Palette.Muted, fontSize = 13.sp))
            }
            SwitchPill(enabled, accent)
        }
        if (enabled) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (recordingThis) {
                    ActionPill("Stop", true, actions.onStopRecording)
                } else {
                    ActionPill("Record", !busyElsewhere) { actions.onRecord(slot) }
                    if (clips.playing == slot) {
                        ActionPill("Stop", true, actions.onStopPlayback)
                    } else {
                        ActionPill("Play", !busyElsewhere) { actions.onPlay(slot) }
                    }
                    if (saved) ActionPill("Use default", !busyElsewhere) { actions.onDelete(slot) }
                }
            }
        }
    }
}

@Composable
private fun ActionPill(label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Palette.ButtonFill)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            label,
            style = TextStyle(
                color = if (enabled) Palette.Text else Palette.Muted,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            ),
        )
    }
}

@Composable
private fun PresetChip(label: String, selected: Boolean, accent: Color, onClick: () -> Unit) {
    Box(
        Modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(if (selected) accent else Palette.ButtonFill)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            label,
            style = TextStyle(
                color = if (selected) Palette.OnAccent else Palette.Text,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            ),
        )
    }
}

@Composable
private fun StepperRow(
    label: String,
    value: String,
    canDecrease: Boolean,
    canIncrease: Boolean,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            label,
            modifier = Modifier.weight(1f),
            style = TextStyle(color = Palette.Text, fontSize = 15.sp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundButton(Glyph.Minus, "Decrease $label", 48.dp, Palette.ButtonFill, Palette.Text, 22.dp, onDecrease, canDecrease)
            BasicText(
                value,
                modifier = Modifier.width(64.dp),
                style = TextStyle(color = Palette.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center),
            )
            RoundButton(Glyph.Plus, "Increase $label", 48.dp, Palette.ButtonFill, Palette.Text, 22.dp, onIncrease, canIncrease)
        }
    }
}
