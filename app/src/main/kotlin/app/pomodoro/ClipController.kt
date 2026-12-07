package app.pomodoro

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import app.pomodoro.core.AlertSlot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

data class ClipState(
    val saved: Set<AlertSlot> = emptySet(),
    /** Alerts the user switched off. */
    val muted: Set<AlertSlot> = emptySet(),
    val recording: AlertSlot? = null,
    val playing: AlertSlot? = null,
    /** One-line reason the last record or play attempt failed; cleared by the next attempt. */
    val problem: String? = null,
)

/**
 * Records and plays the user's own alert clips. Main thread only.
 *
 * Playback uses the alarm stream, like the bundled alerts, so Do Not Disturb's
 * alarm exception applies and the alarm volume is what the user hears.
 */
class ClipController(
    private val context: Context,
    private val store: ClipStore,
    private val settings: AppSettings,
) {
    private val _state = MutableStateFlow(ClipState())
    val state: StateFlow<ClipState> = _state.asStateFlow()

    private var recorder: MediaRecorder? = null
    private var player: MediaPlayer? = null
    private var focusRequest: AudioFocusRequest? = null

    init {
        store.prepareDir()
        _state.value = ClipState(
            saved = AlertSlot.entries.filter(store::has).toSet(),
            muted = AlertSlot.entries.filterNot(settings::isAlertEnabled).toSet(),
        )
    }

    fun has(slot: AlertSlot): Boolean = slot in _state.value.saved

    fun setEnabled(slot: AlertSlot, enabled: Boolean) {
        settings.setAlertEnabled(slot, enabled)
        if (!enabled) {
            if (_state.value.playing == slot) stopPlayback()
            if (_state.value.recording == slot) stopRecording()
        }
        _state.value = _state.value.copy(muted = if (enabled) _state.value.muted - slot else _state.value.muted + slot)
    }

    fun microphoneDenied() {
        _state.value = _state.value.copy(problem = "Allow the microphone to record your own clip.")
    }

    fun startRecording(slot: AlertSlot) {
        if (_state.value.recording != null) return
        stopPlayback()
        val take = store.tempFile(slot)
        take.delete()
        val newRecorder = MediaRecorder(context)
        try {
            newRecorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            newRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            newRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            newRecorder.setAudioSamplingRate(44_100)
            newRecorder.setAudioEncodingBitRate(96_000)
            newRecorder.setAudioChannels(1)
            newRecorder.setMaxDuration(MAX_CLIP_MS)
            newRecorder.setOnInfoListener { _, what, _ ->
                if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) stopRecording()
            }
            newRecorder.setOutputFile(take.path)
            newRecorder.prepare()
            newRecorder.start()
        } catch (e: Exception) {
            // Covers a microphone that another app holds, and IOException from prepare().
            newRecorder.release()
            take.delete()
            _state.value = _state.value.copy(problem = "Could not use the microphone.")
            return
        }
        recorder = newRecorder
        _state.value = _state.value.copy(recording = slot, problem = null)
    }

    /** Ends the take and keeps it. A take too short to contain audio is thrown away. */
    fun stopRecording() {
        val active = recorder ?: return
        val slot = _state.value.recording ?: return
        recorder = null
        val kept = try {
            active.stop()
            true
        } catch (e: RuntimeException) {
            // MediaRecorder.stop() throws if no audio was captured, e.g. stopped at once.
            false
        } finally {
            active.release()
        }
        val saved = kept && store.commit(slot)
        if (!saved) store.tempFile(slot).delete()
        _state.value = _state.value.copy(
            saved = if (saved) _state.value.saved + slot else _state.value.saved,
            recording = null,
            problem = if (saved) null else "That take was too short. Try again.",
        )
    }

    fun delete(slot: AlertSlot) {
        if (_state.value.playing == slot) stopPlayback()
        store.delete(slot)
        _state.value = _state.value.copy(saved = _state.value.saved - slot)
    }

    /**
     * Plays the alert for [slot]: the user's recording if there is one, else the
     * bundled spoken clip. Does nothing while a recording is in progress.
     */
    fun play(slot: AlertSlot) {
        if (_state.value.recording != null) return
        stopPlayback()
        val attributes = attributesForCurrentOutput()
        val next = MediaPlayer()
        try {
            next.setAudioAttributes(attributes)
            if (has(slot)) {
                next.setDataSource(store.file(slot).path)
            } else {
                context.resources.openRawResourceFd(bundledClip(slot)).use {
                    next.setDataSource(it.fileDescriptor, it.startOffset, it.length)
                }
            }
            bluetoothOutput()?.let { next.setPreferredDevice(it) }
            next.setOnCompletionListener { stopPlayback() }
            next.setOnErrorListener { _, _, _ ->
                stopPlayback()
                true
            }
            next.setOnPreparedListener { it.start() }
            requestFocus(attributes)
            next.prepareAsync()
        } catch (e: Exception) {
            next.release()
            abandonFocus()
            _state.value = _state.value.copy(problem = "Could not play that clip.")
            return
        }
        player = next
        _state.value = _state.value.copy(playing = slot, problem = null)
    }

    private fun bundledClip(slot: AlertSlot): Int = when (slot) {
        AlertSlot.FOCUS_END -> R.raw.focus_done
        AlertSlot.BREAK_END -> R.raw.break_over
    }

    /**
     * A connected Bluetooth speaker or headset, if any. The alarm stream is kept
     * on the phone's own speaker by Android, so with Bluetooth connected the alert
     * plays as media instead, which follows the user's audio to Bluetooth.
     */
    private fun bluetoothOutput(): AudioDeviceInfo? =
        context.getSystemService(AudioManager::class.java)
            .getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            .firstOrNull { it.type in BLUETOOTH_TYPES }

    private fun attributesForCurrentOutput(): AudioAttributes =
        if (bluetoothOutput() != null) MediaAttributes else AlertAttributes

    fun stopPlayback() {
        player?.let {
            try {
                it.release()
            } catch (_: RuntimeException) {
                // Already released.
            }
        }
        player = null
        abandonFocus()
        if (_state.value.playing != null) _state.value = _state.value.copy(playing = null)
    }

    /** Releases a recording left running, e.g. when the screen goes away. */
    fun stopEverything() {
        stopRecording()
        stopPlayback()
    }

    /**
     * Suspends until no clip is playing, or [timeoutMs] passes. Lets an alarm broadcast
     * keep the process alive until the spoken alert has finished.
     */
    suspend fun awaitIdle(timeoutMs: Long) {
        withTimeoutOrNull(timeoutMs) { _state.first { it.playing == null } }
    }

    private fun requestFocus(attributes: AudioAttributes) {
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(attributes)
            .build()
        context.getSystemService(AudioManager::class.java).requestAudioFocus(request)
        focusRequest = request
    }

    private fun abandonFocus() {
        focusRequest?.let { context.getSystemService(AudioManager::class.java).abandonAudioFocusRequest(it) }
        focusRequest = null
    }

    companion object {
        /** Long enough for a sentence; short enough that a forgotten recording stops itself. */
        const val MAX_CLIP_MS = 8_000
        private val BLUETOOTH_TYPES = setOf(
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_BLE_HEADSET,
            AudioDeviceInfo.TYPE_BLE_SPEAKER,
            AudioDeviceInfo.TYPE_HEARING_AID,
        )

        /** Over Bluetooth: ordinary media, so it follows the music to the speaker. */
        private val MediaAttributes: AudioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()

        /** Phone speaker: as an alarm, so Do Not Disturb's alarm exception lets it through. */
        private val AlertAttributes: AudioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
    }
}
