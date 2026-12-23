package com.tanquecerto.app.ui.settings

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import com.tanquecerto.app.R
import com.tanquecerto.app.databinding.ActivitySettingsBinding
import com.tanquecerto.app.ui.common.applySystemInsets

/** Todas as configurações: o cabeçalho e o [SettingsFragment]. */
class SettingsActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setTitle(R.string.settings_title)
        binding.root.applySystemInsets(bottom = false, drawUnderBars = false)
        binding.settingsHeader.setOnBackClickListener { finish() }
    }
}
