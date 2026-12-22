package com.tanquecerto.app.ui.settings

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.FragmentManager
import com.tanquecerto.app.AccessibilityAccess
import com.tanquecerto.app.FuelCalculatorAccessibilityService
import com.tanquecerto.app.R
import com.tanquecerto.app.WidgetStatus
import com.tanquecerto.app.databinding.SheetWidgetOffBinding
import com.tanquecerto.app.ui.common.AppSheetFragment

/** Explica o que custa desligar antes de desligar. */
class WidgetOffSheet : AppSheetFragment() {

    override fun sheetTitle(): CharSequence = getString(R.string.widget_off_title)

    override fun createContent(inflater: LayoutInflater, parent: ViewGroup, state: Bundle?): View {
        val binding = SheetWidgetOffBinding.inflate(inflater, parent, false)
        binding.widgetOffConfirm.setOnClickListener {
            // Sem a instância do serviço, só as configurações do Android desligam.
            if (!FuelCalculatorAccessibilityService.disable()) {
                AccessibilityAccess.openSystemSettings(requireContext())
            }
            dismiss()
        }
        binding.widgetOffKeep.setOnClickListener { dismiss() }
        return binding.root
    }

    override fun onResume() {
        super.onResume()
        // Desligado por fora enquanto a gaveta estava aberta: não há mais o que perguntar.
        if (AccessibilityAccess.status(requireContext()) != WidgetStatus.ON) dismiss()
    }

    companion object {
        private const val TAG = "widget_off"

        fun show(manager: FragmentManager) {
            if (manager.findFragmentByTag(TAG) == null) WidgetOffSheet().show(manager, TAG)
        }
    }
}
