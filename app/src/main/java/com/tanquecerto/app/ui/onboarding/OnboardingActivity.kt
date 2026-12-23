package com.tanquecerto.app.ui.onboarding

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.isVisible
import com.tanquecerto.app.AccessibilityAccess
import com.tanquecerto.app.R
import com.tanquecerto.app.data.SettingsStore
import com.tanquecerto.app.data.Subscription
import com.tanquecerto.app.databinding.ActivityOnboardingBinding
import com.tanquecerto.app.ui.common.applySystemInsets
import com.tanquecerto.app.ui.main.MainActivity

/**
 * Divulgação do uso de acessibilidade, consentimento e ativação em uma única tela.
 * A política do Google Play exige que a divulgação venha antes de abrir as configurações.
 */
class OnboardingActivity : AppCompatActivity() {
    private lateinit var binding: ActivityOnboardingBinding
    private val settingsStore by lazy { SettingsStore.from(this) }
    private var wentToSettings = false
    private var subscription: Subscription? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ActivityOnboardingBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setTitle(R.string.onboarding_title)
        binding.onboardingRoot.applySystemInsets(bottom = false, drawUnderBars = false)
        binding.onboardingScroll.applySystemInsets(top = false, horizontal = false)
        wentToSettings = savedInstanceState?.getBoolean(KEY_WENT_TO_SETTINGS) == true

        ViewCompat.setAccessibilityHeading(binding.nextTitle, true)
        binding.nextSteps.showSteps(resources.getTextArray(R.array.onboarding_next_steps))
        binding.onboardingHeader.setOnBackClickListener { finish() }
        binding.agreeButton.setOnClickListener { openAccessibilitySettings() }
        binding.laterButton.setOnClickListener {
            settingsStore.activationRequestedAt = 0L
            finish()
        }
        binding.restrictedHelp.setOnClickListener { RestrictedSettingsSheet.show(supportFragmentManager) }
    }

    override fun onStart() {
        super.onStart()
        subscription = AccessibilityAccess.observe(this) { render(returnedFromSettings = false) }
    }

    override fun onResume() {
        super.onResume()
        val returned = wentToSettings
        wentToSettings = false
        render(returned)
    }

    override fun onStop() {
        subscription?.cancel()
        subscription = null
        super.onStop()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean(KEY_WENT_TO_SETTINGS, wentToSettings)
        super.onSaveInstanceState(outState)
    }

    private fun render(returnedFromSettings: Boolean) {
        if (isFinishing) return
        val state = onboardingState(
            status = AccessibilityAccess.status(this),
            advancedProtection = AccessibilityAccess.isAdvancedProtectionOn(this),
            returnedFromSettings = returnedFromSettings,
            sdk = Build.VERSION.SDK_INT
        )
        when (state) {
            OnboardingState.Done -> leave()
            is OnboardingState.Asking -> show(state)
        }
    }

    /**
     * Volta para a tela de onde a ativação foi aberta. O serviço também abre esta tela quando o app já
     * foi fechado: sem nada embaixo, a volta é para as abas.
     */
    private fun leave() {
        if (isTaskRoot) startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    private fun show(state: OnboardingState.Asking) {
        if (state.advancedProtection) {
            binding.protectionNotice.show(
                getString(R.string.onboarding_protection_title),
                getString(R.string.onboarding_protection_text),
                getString(R.string.onboarding_protection_action),
                ::openSecuritySettings
            )
        } else {
            binding.protectionNotice.isVisible = false
        }
        // Parado, o botão de consentimento passa para dentro do aviso: continua um só, depois da divulgação.
        binding.agreeButton.isVisible = !state.stalled
        if (state.stalled) {
            binding.stalledNotice.show(
                getString(R.string.onboarding_stalled_title),
                getString(R.string.onboarding_stalled_text),
                getString(R.string.onboarding_stalled_action),
                ::openAccessibilitySettings
            )
        } else {
            binding.stalledNotice.isVisible = false
        }
        if (state.offerRestrictedHelp) RestrictedSettingsSheet.show(supportFragmentManager)
    }

    /** O horário faz o serviço trazer a pessoa de volta ao conectar. */
    private fun openAccessibilitySettings() {
        wentToSettings = true
        settingsStore.activationRequestedAt = System.currentTimeMillis()
        AccessibilityAccess.openSystemSettings(this)
    }

    private fun openSecuritySettings() {
        try {
            startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS))
        } catch (error: ActivityNotFoundException) {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }

    private companion object {
        const val KEY_WENT_TO_SETTINGS = "went_to_settings"
    }
}
