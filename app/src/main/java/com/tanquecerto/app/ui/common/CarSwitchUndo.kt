package com.tanquecerto.app.ui.common

import android.os.Bundle
import android.os.SystemClock
import android.view.View
import com.google.android.material.snackbar.Snackbar
import com.tanquecerto.app.R
import com.tanquecerto.app.data.VehicleStore

/**
 * Aviso da troca do carro em uso, com Desfazer. O pedido vai no estado salvo da tela, para o aviso
 * voltar depois de girar, só com o tempo que faltava.
 */
class CarSwitchUndo(savedState: Bundle?) {
    /** `until` é o relógio desde o boot. */
    private class Pending(val previous: String, val current: String, val until: Long)

    private var pending = savedState?.let(::read)
    private var restore = pending != null

    fun save(outState: Bundle) {
        val pending = pending ?: return
        outState.putString(KEY_PREVIOUS, pending.previous)
        outState.putString(KEY_CURRENT, pending.current)
        outState.putLong(KEY_UNTIL, pending.until)
    }

    /**
     * @param host view já na janela, onde o aviso se prende.
     * @param above view que o aviso não pode cobrir.
     */
    fun announce(host: View, above: View, store: VehicleStore, previous: String, current: String) {
        pending = Pending(previous, current, SystemClock.elapsedRealtime() + AppSnackbar.ACTION_MILLIS)
        show(host, above, store)
    }

    /** Depois de recriar a tela, mostra de novo o que ainda podia ser desfeito. Só uma vez. */
    fun restore(host: View, above: View, store: VehicleStore) {
        if (restore) show(host, above, store)
        restore = false
    }

    private fun show(host: View, above: View, store: VehicleStore) {
        val shown = pending ?: return
        val left = (shown.until - SystemClock.elapsedRealtime()).toInt()
        val name = store.getVehicles().firstOrNull { it.id == shown.current }?.name
        if (left <= 0 || name == null) {
            pending = null
            return
        }
        val context = host.context
        AppSnackbar.show(
            host,
            context.getString(R.string.switch_car_done, name),
            context.getString(R.string.action_undo),
            above,
            left
        ) { store.select(shown.previous) }.addCallback(object : Snackbar.Callback() {
            override fun onDismissed(bar: Snackbar?, event: Int) {
                // Trocar de novo substitui o aviso: o antigo não pode apagar o pedido novo.
                if (pending === shown) pending = null
            }
        })
    }

    private fun read(state: Bundle): Pending? {
        val previous = state.getString(KEY_PREVIOUS) ?: return null
        val current = state.getString(KEY_CURRENT) ?: return null
        return Pending(previous, current, state.getLong(KEY_UNTIL))
    }

    private companion object {
        const val KEY_PREVIOUS = "undoPrevious"
        const val KEY_CURRENT = "undoCurrent"
        const val KEY_UNTIL = "undoUntil"
    }
}
