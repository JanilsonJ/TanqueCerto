package com.tanquecerto.app.ui.onboarding

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.FragmentManager
import com.tanquecerto.app.AccessibilityAccess
import com.tanquecerto.app.R
import com.tanquecerto.app.databinding.OnboardingRestrictedSheetBinding
import com.tanquecerto.app.ui.common.AppSheetFragment

/** Como liberar a permissão que o Android bloqueia em instalações por APK. */
class RestrictedSettingsSheet : AppSheetFragment() {

    override fun sheetTitle(): CharSequence = getString(R.string.onboarding_restricted_title)

    override fun createContent(inflater: LayoutInflater, parent: ViewGroup, state: Bundle?): View {
        val binding = OnboardingRestrictedSheetBinding.inflate(inflater, parent, false)
        binding.restrictedSteps.showSteps(resources.getTextArray(R.array.onboarding_restricted_steps))
        // A gaveta fica aberta: na volta, o último passo ainda está à vista.
        binding.appDetailsButton.setOnClickListener { AccessibilityAccess.openAppDetails(requireContext()) }
        binding.restrictedBack.setOnClickListener { dismiss() }
        return binding.root
    }

    companion object {
        private const val TAG = "restricted_settings"

        fun show(manager: FragmentManager) {
            if (manager.findFragmentByTag(TAG) == null) RestrictedSettingsSheet().show(manager, TAG)
        }
    }
}
