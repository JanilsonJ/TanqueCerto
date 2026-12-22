package com.tanquecerto.app.ui.onboarding

import com.tanquecerto.app.AccessibilityAccess
import android.app.Activity
import android.os.Bundle
import android.view.View
import androidx.core.view.WindowCompat
import com.tanquecerto.app.data.SettingsStore
import com.tanquecerto.app.databinding.ActivityOnboardingBinding
import com.tanquecerto.app.ui.common.applySystemInsets

/**
 * Divulgação do uso de acessibilidade, consentimento e ativação em uma única tela.
 * A política do Google Play exige que a divulgação venha antes de abrir as configurações.
 */
class OnboardingActivity : Activity() {
    private lateinit var binding: ActivityOnboardingBinding
    private val settingsStore by lazy { SettingsStore.from(this) }
    private var wentToSettings = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ActivityOnboardingBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.applySystemInsets()
        wentToSettings = savedInstanceState?.getBoolean(KEY_WENT_TO_SETTINGS) == true

        binding.activateButton.setOnClickListener {
            wentToSettings = true
            settingsStore.activationRequestedAt = System.currentTimeMillis()
            AccessibilityAccess.openSystemSettings(this)
        }
        binding.laterButton.setOnClickListener {
            settingsStore.activationRequestedAt = 0L
            finish()
        }
        binding.restrictedHelpToggle.setOnClickListener {
            binding.restrictedHelp.visibility =
                if (binding.restrictedHelp.visibility == View.VISIBLE) View.GONE else View.VISIBLE
        }
        binding.appDetailsButton.setOnClickListener { AccessibilityAccess.openAppDetails(this) }
    }

    override fun onResume() {
        super.onResume()
        if (AccessibilityAccess.isEnabled(this)) {
            finish()
            return
        }
        // Voltou das configurações sem ativar: em APK, a causa provável é a restrição do Android.
        if (wentToSettings) binding.restrictedHelp.visibility = View.VISIBLE
        binding.stalledWarning.visibility =
            if (AccessibilityAccess.isStalled(this)) View.VISIBLE else View.GONE
        binding.advancedProtectionWarning.visibility =
            if (AccessibilityAccess.isAdvancedProtectionOn(this)) View.VISIBLE else View.GONE
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean(KEY_WENT_TO_SETTINGS, wentToSettings)
        super.onSaveInstanceState(outState)
    }

    private companion object {
        const val KEY_WENT_TO_SETTINGS = "went_to_settings"
    }
}
