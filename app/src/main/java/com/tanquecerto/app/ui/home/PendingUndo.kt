package com.tanquecerto.app.ui.home

import android.os.Bundle

/** A troca de carro que ainda pode ser desfeita; `until` é o relógio desde o boot. */
internal class PendingUndo(val previous: String, val current: String, val until: Long) {
    fun save(outState: Bundle) {
        outState.putString(KEY_PREVIOUS, previous)
        outState.putString(KEY_CURRENT, current)
        outState.putLong(KEY_UNTIL, until)
    }

    companion object {
        private const val KEY_PREVIOUS = "undoPrevious"
        private const val KEY_CURRENT = "undoCurrent"
        private const val KEY_UNTIL = "undoUntil"

        fun from(state: Bundle?): PendingUndo? {
            val previous = state?.getString(KEY_PREVIOUS) ?: return null
            val current = state.getString(KEY_CURRENT) ?: return null
            return PendingUndo(previous, current, state.getLong(KEY_UNTIL))
        }
    }
}
