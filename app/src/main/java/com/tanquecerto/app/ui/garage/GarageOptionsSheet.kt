package com.tanquecerto.app.ui.garage

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.fragment.app.FragmentManager
import com.tanquecerto.app.R
import com.tanquecerto.app.data.VehicleStore
import com.tanquecerto.app.databinding.GarageOptionsSheetBinding
import com.tanquecerto.app.ui.common.AppSheetFragment
import com.tanquecerto.app.ui.common.choose

enum class GarageOption { USE, EDIT_CONSUMPTION, EDIT_APPEARANCE, SHARE, DELETE }

/** Ações de um veículo. A escolha volta em [RESULT], para a Garagem executar. */
class GarageOptionsSheet : AppSheetFragment() {

    private val id: String by lazy { requireNotNull(requireArguments().getString(KEY_ID)) }
    private val store by lazy { VehicleStore.from(requireContext()) }
    private val car by lazy { store.getVehicles().firstOrNull { it.id == id } }

    override fun sheetTitle(): CharSequence = car?.name.orEmpty()

    override fun createContent(inflater: LayoutInflater, parent: ViewGroup, state: Bundle?): View {
        val binding = GarageOptionsSheetBinding.inflate(inflater, parent, false)
        car?.let {
            binding.optionDelete.setText(
                it.body.kind.choose(R.string.garage_option_delete, R.string.garage_option_delete_motorcycle)
            )
        }
        binding.optionUse.isVisible = store.getSelectedVehicle()?.id != id
        mapOf(
            binding.optionUse to GarageOption.USE,
            binding.optionConsumption to GarageOption.EDIT_CONSUMPTION,
            binding.optionAppearance to GarageOption.EDIT_APPEARANCE,
            binding.optionShare to GarageOption.SHARE,
            binding.optionDelete to GarageOption.DELETE
        ).forEach { (button, option) ->
            button.setOnClickListener {
                parentFragmentManager.setFragmentResult(RESULT, bundleOf(KEY_ID to id, KEY_OPTION to option.name))
                dismiss()
            }
        }
        return binding.root
    }

    override fun onResume() {
        super.onResume()
        // O carro deixou de existir enquanto a gaveta estava fechada em segundo plano.
        if (car == null) dismiss()
    }

    companion object {
        const val RESULT = "garage_option"
        private const val KEY_ID = "id"
        private const val KEY_OPTION = "option"
        private const val TAG = "garage_options"

        fun option(result: Bundle): GarageOption = GarageOption.valueOf(requireNotNull(result.getString(KEY_OPTION)))

        fun carId(result: Bundle): String = requireNotNull(result.getString(KEY_ID))

        fun show(manager: FragmentManager, id: String) {
            if (manager.findFragmentByTag(TAG) != null) return
            GarageOptionsSheet().apply { arguments = bundleOf(KEY_ID to id) }.show(manager, TAG)
        }
    }
}
