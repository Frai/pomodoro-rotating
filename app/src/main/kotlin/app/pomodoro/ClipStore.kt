package app.pomodoro

import android.content.Context
import app.pomodoro.core.AlertSlot
import java.io.File

/**
 * Where the user's own recordings live: the app's private storage, never shared
 * and never uploaded. Removed with the app.
 */
class ClipStore(context: Context) {
    private val dir = File(context.filesDir, "clips")

    fun file(slot: AlertSlot): File = File(dir, "${slot.name.lowercase()}.m4a")

    /** Recording goes here first, so a failed take never replaces a good clip. */
    fun tempFile(slot: AlertSlot): File = File(dir, "${slot.name.lowercase()}.tmp")

    fun has(slot: AlertSlot): Boolean = file(slot).let { it.isFile && it.length() > 0 }

    fun prepareDir() {
        dir.mkdirs()
    }

    fun delete(slot: AlertSlot) {
        file(slot).delete()
        tempFile(slot).delete()
    }

    /** Replaces the clip for [slot] with the finished take. Returns false if the move failed. */
    fun commit(slot: AlertSlot): Boolean {
        val take = tempFile(slot)
        val target = file(slot)
        target.delete()
        val moved = take.renameTo(target)
        if (!moved) take.delete()
        return moved
    }
}
