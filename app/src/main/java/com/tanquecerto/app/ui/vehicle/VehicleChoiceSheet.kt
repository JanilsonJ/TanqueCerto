package com.tanquecerto.app.ui.vehicle

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.fragment.app.FragmentManager
import com.tanquecerto.app.databinding.VehicleSheetChoiceBinding
import com.tanquecerto.app.ui.common.AppSheetFragment

/** Pergunta do cadastro com duas saídas. Fechar sem escolher não faz nada. */
class VehicleChoiceSheet : AppSheetFragment() {

    override fun sheetTitle(): CharSequence = requireArguments().getString(ARG_TITLE).orEmpty()

    override fun createContent(inflater: LayoutInflater, parent: ViewGroup, state: Bundle?): View {
        val views = VehicleSheetChoiceBinding.inflate(inflater, parent, false)
        val arguments = requireArguments()
        views.choiceText.text = arguments.getString(ARG_MESSAGE)
        views.choicePrimary.text = arguments.getString(ARG_PRIMARY)
        views.choiceSecondary.text = arguments.getString(ARG_SECONDARY)
        views.choicePrimary.setOnClickListener { answer(first = true) }
        views.choiceSecondary.setOnClickListener { answer(first = false) }
        return views.root
    }

    private fun answer(first: Boolean) {
        parentFragmentManager.setFragmentResult(
            requireNotNull(tag),
            bundleOf(RESULT_FIRST to first, ARG_ARGUMENT to requireArguments().getString(ARG_ARGUMENT))
        )
        dismiss()
    }

    companion object {
        private const val ARG_TITLE = "title"
        private const val ARG_MESSAGE = "message"
        private const val ARG_PRIMARY = "primary"
        private const val ARG_SECONDARY = "secondary"
        private const val ARG_ARGUMENT = "argument"
        private const val RESULT_FIRST = "first"

        /** A resposta chega em um resultado de fragment com a chave [requestKey]. */
        fun show(
            manager: FragmentManager,
            requestKey: String,
            title: String,
            message: String,
            primary: String,
            secondary: String,
            argument: String? = null
        ) {
            if (manager.isStateSaved || manager.findFragmentByTag(requestKey) != null) return
            VehicleChoiceSheet().apply {
                arguments = bundleOf(
                    ARG_TITLE to title,
                    ARG_MESSAGE to message,
                    ARG_PRIMARY to primary,
                    ARG_SECONDARY to secondary,
                    ARG_ARGUMENT to argument
                )
            }.show(manager, requestKey)
        }

        fun choseFirst(result: Bundle): Boolean = result.getBoolean(RESULT_FIRST)

        fun argument(result: Bundle): String? = result.getString(ARG_ARGUMENT)
    }
}
