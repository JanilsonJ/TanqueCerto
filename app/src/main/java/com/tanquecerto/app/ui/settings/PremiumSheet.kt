package com.tanquecerto.app.ui.settings

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.FragmentManager
import com.tanquecerto.app.R
import com.tanquecerto.app.data.SettingsStore
import com.tanquecerto.app.databinding.SettingsSheetPremiumBinding
import com.tanquecerto.app.ui.common.AppSheetFragment
import com.tanquecerto.app.ui.common.Formatters

/** Até quanto a mais por litro a aditivada ainda vale um aviso. Só grava em "Salvar" e "Não avisar". */
class PremiumSheet : AppSheetFragment() {
    private var cents = 0

    override fun sheetTitle(): CharSequence = getString(R.string.settings_premium_title)

    override fun createContent(inflater: LayoutInflater, parent: ViewGroup, state: Bundle?): View {
        val store = SettingsStore.from(requireContext())
        cents = state?.getInt(KEY_CENTS) ?: PremiumTolerance.cents(store.premiumGasolineTolerance)
        val views = SettingsSheetPremiumBinding.inflate(inflater, parent, false)
        val step = Formatters.money(PremiumTolerance.reais(PremiumTolerance.STEP_CENTS))
        views.premiumDecrease.contentDescription = getString(R.string.settings_premium_decrease, step)
        views.premiumIncrease.contentDescription = getString(R.string.settings_premium_increase, step)
        views.premiumDecrease.setOnClickListener { show(views, PremiumTolerance.decrease(cents)) }
        views.premiumIncrease.setOnClickListener { show(views, PremiumTolerance.increase(cents)) }
        views.premiumOff.setOnClickListener {
            store.premiumWarningEnabled = false
            dismiss()
        }
        views.premiumSave.setOnClickListener {
            store.premiumGasolineTolerance = PremiumTolerance.reais(cents)
            store.premiumWarningEnabled = true
            dismiss()
        }
        show(views, cents)
        return views.root
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt(KEY_CENTS, cents)
        super.onSaveInstanceState(outState)
    }

    private fun show(views: SettingsSheetPremiumBinding, value: Int) {
        cents = value
        views.premiumValue.text = Formatters.money(PremiumTolerance.reais(value))
        views.premiumDecrease.isEnabled = value > PremiumTolerance.MIN_CENTS
        views.premiumIncrease.isEnabled = value < PremiumTolerance.MAX_CENTS
    }

    companion object {
        private const val TAG = "premium_tolerance"
        private const val KEY_CENTS = "cents"

        fun show(manager: FragmentManager) {
            if (manager.findFragmentByTag(TAG) == null) PremiumSheet().show(manager, TAG)
        }
    }
}
