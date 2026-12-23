package com.tanquecerto.app.ui.common

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import com.tanquecerto.app.databinding.SheetDeleteBinding

/**
 * Confirma e faz uma exclusão. Se não der certo, a gaveta continua aberta com o motivo; se der,
 * avisa por [resultKey] e fecha.
 *
 * Girar a tela no meio não interrompe a exclusão, mas a resposta se perde: a gaveta nova pede outra
 * vez, e [delete] precisa aceitar ser repetido.
 */
abstract class DeleteSheet : AppSheetFragment() {
    private var binding: SheetDeleteBinding? = null

    /** O motivo da última falha, já escrito. */
    private var failure: String? = null
    private var deleting = false

    protected abstract val resultKey: String

    protected abstract fun message(): CharSequence

    /** Responde na thread principal com o texto do motivo da falha, ou nulo se deu certo. */
    protected abstract fun delete(onResult: (failure: Int?) -> Unit)

    final override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        failure = savedInstanceState?.getString(KEY_FAILURE)
        deleting = savedInstanceState?.getBoolean(KEY_DELETING) == true
    }

    final override fun onSaveInstanceState(outState: Bundle) {
        outState.putString(KEY_FAILURE, failure)
        outState.putBoolean(KEY_DELETING, deleting)
        super.onSaveInstanceState(outState)
    }

    final override fun createContent(inflater: LayoutInflater, parent: ViewGroup, state: Bundle?): View {
        val views = SheetDeleteBinding.inflate(inflater, parent, false)
        binding = views
        views.deleteText.text = message()
        views.deleteKeep.setOnClickListener { dismiss() }
        views.deleteConfirm.setOnClickListener { start(views) }
        showFailure(failure)
        return views.root
    }

    final override fun onStart() {
        super.onStart()
        val views = binding ?: return
        if (deleting && !views.deleteConfirm.isBusy) start(views)
    }

    private fun start(views: SheetDeleteBinding) {
        deleting = true
        views.deleteConfirm.isBusy = true
        showFailure(null)
        delete(::onResult)
    }

    final override fun onDestroyView() {
        binding = null
        super.onDestroyView()
    }

    private fun onResult(reason: Int?) {
        if (!isAdded) return
        deleting = false
        binding?.deleteConfirm?.isBusy = false
        if (reason != null) {
            showFailure(getString(reason))
            return
        }
        parentFragmentManager.setFragmentResult(resultKey, Bundle.EMPTY)
        dismissAllowingStateLoss()
    }

    private fun showFailure(reason: String?) {
        failure = reason
        val views = binding ?: return
        views.deleteError.isVisible = reason != null
        views.deleteError.text = reason
    }

    private companion object {
        const val KEY_FAILURE = "failure"
        const val KEY_DELETING = "deleting"
    }
}
