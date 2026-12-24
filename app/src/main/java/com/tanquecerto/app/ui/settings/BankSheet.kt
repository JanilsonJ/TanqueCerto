package com.tanquecerto.app.ui.settings

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.FragmentManager
import com.tanquecerto.app.AccessibilityAccess
import com.tanquecerto.app.R
import com.tanquecerto.app.WidgetStatus
import com.tanquecerto.app.data.Subscription
import com.tanquecerto.app.databinding.SettingsSheetBankBinding
import com.tanquecerto.app.ui.common.AppSheetFragment

/** Por que o banco pode não abrir, com o atalho para desligar. */
class BankSheet : AppSheetFragment() {
    private var binding: SettingsSheetBankBinding? = null
    private var subscription: Subscription? = null

    override fun sheetTitle(): CharSequence = getString(R.string.settings_bank_title)

    override fun createContent(inflater: LayoutInflater, parent: ViewGroup, state: Bundle?): View {
        val views = SettingsSheetBankBinding.inflate(inflater, parent, false)
        views.bankTurnOff.setOnClickListener { turnWidgetOff(requireContext()) }
        binding = views
        return views.root
    }

    override fun onStart() {
        super.onStart()
        subscription = AccessibilityAccess.observe(requireContext(), ::render)
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    override fun onStop() {
        subscription?.cancel()
        subscription = null
        super.onStop()
    }

    override fun onDestroyView() {
        binding = null
        super.onDestroyView()
    }

    private fun render() {
        val views = binding ?: return
        // Parado ainda conta como ligado: a chave do Android está marcada, e o banco a enxerga.
        val off = when (AccessibilityAccess.status(views.root.context)) {
            WidgetStatus.OFF, WidgetStatus.BLOCKED -> true
            WidgetStatus.ON, WidgetStatus.STALLED -> false
        }
        views.bankTurnOff.isVisible = !off
        views.bankAlreadyOff.isVisible = off
    }

    companion object {
        private const val TAG = "bank_help"

        fun show(manager: FragmentManager) {
            if (manager.findFragmentByTag(TAG) == null) BankSheet().show(manager, TAG)
        }
    }
}
