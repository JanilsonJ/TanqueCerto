package com.tanquecerto.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.view.WindowCompat
import com.tanquecerto.app.data.ButtonPosition
import com.tanquecerto.app.data.ButtonSide
import com.tanquecerto.app.data.SettingsStore
import com.tanquecerto.app.databinding.ActivitySettingsBinding
import com.tanquecerto.app.ui.common.Formatters
import java.util.Locale

class SettingsActivity : Activity() {
    private lateinit var binding: ActivitySettingsBinding
    private lateinit var store: SettingsStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        store = SettingsStore.from(this)
        applyInsets()

        binding.backButton.setOnClickListener { finish() }
        binding.accessibilityRow.setOnClickListener {
            if (AccessibilityAccess.isEnabled(this)) AccessibilityAccess.openSystemSettings(this)
            else startActivity(Intent(this, OnboardingActivity::class.java))
        }
        binding.toleranceRow.setOnClickListener { editTolerance() }
        binding.positionRow.setOnClickListener { choosePosition() }
        binding.autoCollapseSwitch.isChecked = store.autoCollapse
        binding.autoCollapseSwitch.setOnCheckedChangeListener { _, checked -> store.autoCollapse = checked }
        binding.diagnosticsSwitch.isChecked = store.detailedLogging
        binding.diagnosticsSwitch.setOnCheckedChangeListener { _, checked -> store.detailedLogging = checked }
        binding.appVersion.text = "TanqueCerto • versão ${packageManager.getPackageInfo(packageName, 0).versionName ?: "1.0"}"
        renderValues()
    }

    override fun onResume() {
        super.onResume()
        if (::binding.isInitialized) updatePermissionBadges()
    }

    private fun applyInsets() {
        val root = binding.root
        val initialLeft = root.paddingLeft
        val initialRight = root.paddingRight
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            view.setPadding(initialLeft + bars.left, bars.top, initialRight + bars.right, bars.bottom)
            insets
        }
        androidx.core.view.ViewCompat.requestApplyInsets(root)
    }

    private fun updatePermissionBadges() {
        renderBadge(binding.accessibilityBadge, AccessibilityAccess.isEnabled(this))
    }

    private fun renderBadge(badge: TextView, active: Boolean) {
        badge.text = if (active) "Ativo" else "Inativo"
        badge.setTextColor(getColor(if (active) R.color.legacy_primary else R.color.legacy_error))
        badge.setBackgroundResource(if (active) R.drawable.bg_status_pill_active else R.drawable.bg_status_pill_warning)
    }

    private fun renderValues() {
        binding.toleranceValue.text =
            getString(R.string.settings_premium_value, Formatters.money(store.premiumGasolineTolerance))
        binding.positionValue.setText(labelOf(store.buttonPosition.side))
    }

    private fun labelOf(side: ButtonSide): Int = when (side) {
        ButtonSide.LEFT -> R.string.settings_side_left
        ButtonSide.RIGHT -> R.string.settings_side_right
    }

    private fun editTolerance() {
        val input = EditText(this).apply {
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
            setText(String.format(Locale.US, "%.2f", store.premiumGasolineTolerance))
            setSelection(text.length)
            hint = "0,15"
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.settings_premium_dialog_title)
            .setView(input)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Salvar") { _, _ ->
                val parsed = input.text.toString().trim().replace(',', '.').toDoubleOrNull()
                if (parsed != null && parsed in 0.0..5.0) {
                    store.premiumGasolineTolerance = parsed
                    renderValues()
                } else {
                    android.widget.Toast.makeText(this, "Informe um valor entre 0 e 5 R$/L.", android.widget.Toast.LENGTH_SHORT).show()
                }
            }.show()
    }

    private fun choosePosition() {
        val sides = listOf(ButtonSide.RIGHT, ButtonSide.LEFT)
        val labels = sides.map { getString(labelOf(it)) }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle(R.string.settings_side_dialog_title)
            .setSingleChoiceItems(labels, sides.indexOf(store.buttonPosition.side)) { dialog, which ->
                // Escolher o lado descarta a altura: o botão volta ao ponto de partida daquele lado.
                store.buttonPosition = ButtonPosition(sides[which])
                renderValues()
                dialog.dismiss()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }
}
