package com.tanquecerto.app.ui.common

import android.os.Bundle
import android.os.SystemClock
import android.view.View
import androidx.core.os.BundleCompat
import com.google.android.material.snackbar.Snackbar
import com.tanquecerto.app.R
import java.io.Serializable

/**
 * Aviso com Desfazer. O pedido vai no estado salvo da tela, para o aviso voltar depois de girar, só
 * com o tempo que faltava.
 *
 * @param key distingue os pedidos de uma mesma tela no estado salvo.
 */
class UndoNotice<T : Serializable>(savedState: Bundle?, private val key: String, type: Class<T>) {
    /** `until` é o relógio desde o boot. */
    private class Pending<T>(val value: T, val until: Long)

    private var pending = savedState?.let { state ->
        BundleCompat.getSerializable(state, key, type)?.let { Pending(it, state.getLong(key + UNTIL)) }
    }
    private var restore = pending != null

    fun save(outState: Bundle) {
        val pending = pending ?: return
        outState.putSerializable(key, pending.value)
        outState.putLong(key + UNTIL, pending.until)
    }

    /**
     * @param host view já na janela, onde o aviso se prende.
     * @param above view que o aviso não pode cobrir.
     * @param message nulo quando já não há o que desfazer: nada é mostrado.
     */
    fun announce(host: View, above: View, value: T, message: (T) -> String?, onUndo: (T) -> Unit) {
        pending = Pending(value, SystemClock.elapsedRealtime() + AppSnackbar.ACTION_MILLIS)
        show(host, above, message, onUndo)
    }

    /** Depois de recriar a tela, mostra de novo o que ainda podia ser desfeito. Só uma vez. */
    fun restore(host: View, above: View, message: (T) -> String?, onUndo: (T) -> Unit) {
        if (restore) show(host, above, message, onUndo)
        restore = false
    }

    private fun show(host: View, above: View, message: (T) -> String?, onUndo: (T) -> Unit) {
        val shown = pending ?: return
        val left = (shown.until - SystemClock.elapsedRealtime()).toInt()
        val text = message(shown.value)
        if (left <= 0 || text == null) {
            pending = null
            return
        }
        AppSnackbar.show(host, text, host.context.getString(R.string.action_undo), above, left) {
            onUndo(shown.value)
        }.addCallback(object : Snackbar.Callback() {
            override fun onDismissed(bar: Snackbar?, event: Int) {
                // Um pedido novo substitui o aviso: o antigo não pode apagá-lo.
                if (pending === shown) pending = null
            }
        })
    }

    private companion object {
        const val UNTIL = "Until"
    }
}
