package com.tanquecerto.app.ui.home

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.FragmentManager
import com.tanquecerto.app.R
import com.tanquecerto.app.databinding.SheetMessageBinding
import com.tanquecerto.app.ui.common.AppSheetFragment

/**
 * Diz o que falta para abrir um atalho. Com o toque no botão, quem abriu recebe [RESULT] com o que
 * resolver e o atalho pedido; fechar não avisa.
 */
class ShortcutNeedSheet : AppSheetFragment() {

    override fun sheetTitle(): CharSequence = getString(shortcut(requireArguments()).label)

    override fun createContent(inflater: LayoutInflater, parent: ViewGroup, state: Bundle?): View {
        val views = SheetMessageBinding.inflate(inflater, parent, false)
        val (text, action) = when (need(requireArguments())) {
            ShortcutNeed.VEHICLE -> R.string.home_need_vehicle to R.string.garage_empty_add
            ShortcutNeed.PRICES -> R.string.home_need_prices to R.string.result_type_prices
            ShortcutNeed.CONSUMPTION -> R.string.home_need_consumption to R.string.home_need_consumption_action
        }
        views.messageText.setText(text)
        views.messageAction.setText(action)
        views.messageAction.setOnClickListener {
            parentFragmentManager.setFragmentResult(RESULT, requireArguments())
            dismiss()
        }
        return views.root
    }

    companion object {
        const val RESULT = "shortcut_need"
        private const val TAG = "shortcut_need"
        private const val KEY_NEED = "need"

        fun need(result: Bundle): ShortcutNeed = ShortcutNeed.valueOf(requireNotNull(result.getString(KEY_NEED)))

        fun shortcut(result: Bundle): HomeShortcut = requireNotNull(HomeShortcut.from(result))

        fun show(manager: FragmentManager, shortcut: HomeShortcut, need: ShortcutNeed) {
            if (manager.findFragmentByTag(TAG) != null) return
            ShortcutNeedSheet().apply {
                arguments = shortcut.toBundle().apply { putString(KEY_NEED, need.name) }
            }.show(manager, TAG)
        }
    }
}
