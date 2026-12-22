package com.tanquecerto.app.ui.settings

import android.app.Dialog
import android.os.Bundle
import android.text.InputType
import android.text.method.DigitsKeyListener
import android.widget.EditText
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentManager
import com.tanquecerto.app.R
import com.tanquecerto.app.data.ButtonPosition
import com.tanquecerto.app.data.ButtonSide
import com.tanquecerto.app.data.SettingsStore
import java.util.Locale

// Os dois ajustes continuam em diálogo até a tela ser redesenhada; como fragments, sobrevivem à
// rotação com o que foi digitado.

class PremiumToleranceDialog : DialogFragment() {

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val store = SettingsStore.from(requireContext())
        val input = EditText(requireContext()).apply {
            // Com id, o Android guarda o texto digitado junto com o diálogo.
            id = R.id.premiumToleranceInput
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            keyListener = DigitsKeyListener.getInstance("0123456789,.")
            setRawInputType(InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL)
            setText(String.format(Locale.forLanguageTag("pt-BR"), "%.2f", store.premiumGasolineTolerance))
            setSelection(text.length)
        }
        val dialog = AlertDialog.Builder(requireContext())
            .setTitle(R.string.settings_premium_dialog_title)
            .setView(input)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.action_save, null)
            .create()
        // Ligado depois de mostrar para o diálogo não fechar com um valor inválido.
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val value = input.text.toString().trim().replace(',', '.').toDoubleOrNull()
                if (value != null && value in 0.0..MAX_TOLERANCE) {
                    store.premiumGasolineTolerance = value
                    dismiss()
                } else {
                    input.error = getString(R.string.settings_premium_invalid)
                }
            }
        }
        return dialog
    }

    companion object {
        private const val TAG = "premium_tolerance"
        private const val MAX_TOLERANCE = 5.0

        fun show(manager: FragmentManager) {
            if (manager.findFragmentByTag(TAG) == null) PremiumToleranceDialog().show(manager, TAG)
        }
    }
}

class ButtonSideDialog : DialogFragment() {

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val store = SettingsStore.from(requireContext())
        val sides = listOf(ButtonSide.RIGHT, ButtonSide.LEFT)
        val labels = sides.map { getString(labelOf(it)) }.toTypedArray()
        return AlertDialog.Builder(requireContext())
            .setTitle(R.string.settings_side_dialog_title)
            .setSingleChoiceItems(labels, sides.indexOf(store.buttonPosition.side)) { _, which ->
                // Escolher o lado descarta a altura: o botão volta ao ponto de partida daquele lado.
                store.buttonPosition = ButtonPosition(sides[which])
                dismiss()
            }
            .setNegativeButton(R.string.action_cancel, null)
            .create()
    }

    companion object {
        private const val TAG = "button_side"

        fun show(manager: FragmentManager) {
            if (manager.findFragmentByTag(TAG) == null) ButtonSideDialog().show(manager, TAG)
        }
    }
}
