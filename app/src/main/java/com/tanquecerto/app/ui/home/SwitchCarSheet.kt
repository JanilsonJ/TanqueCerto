package com.tanquecerto.app.ui.home

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.core.view.isInvisible
import androidx.fragment.app.FragmentManager
import com.tanquecerto.app.R
import com.tanquecerto.app.VehicleFormActivity
import com.tanquecerto.app.data.VehicleStore
import com.tanquecerto.app.databinding.ItemHomeCarBinding
import com.tanquecerto.app.databinding.SheetHomeSwitchCarBinding
import com.tanquecerto.app.domain.UsageProfile
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.ui.common.AppSheetFragment

/** "Qual carro vai abastecer?": tocar troca e fecha. Quem abriu recebe [RESULT] para oferecer desfazer. */
class SwitchCarSheet : AppSheetFragment() {

    override fun sheetTitle(): CharSequence = getString(R.string.switch_car_title)

    override fun createContent(inflater: LayoutInflater, parent: ViewGroup, state: Bundle?): View {
        val binding = SheetHomeSwitchCarBinding.inflate(inflater, parent, false)
        val store = VehicleStore.from(requireContext())
        val selected = store.getSelectedVehicle()?.id
        store.getVehicles().forEach { car ->
            val row = ItemHomeCarBinding.inflate(inflater, binding.carOptions, false)
            row.optionThumb.show(car)
            row.optionName.text = car.name
            row.optionSupport.text = support(car)
            row.root.isSelected = car.id == selected
            row.optionCheck.isInvisible = car.id != selected
            row.root.setOnClickListener {
                if (car.id != selected && selected != null) {
                    store.select(car.id)
                    parentFragmentManager.setFragmentResult(
                        RESULT,
                        bundleOf(KEY_PREVIOUS to selected, KEY_CURRENT to car.id)
                    )
                }
                dismiss()
            }
            binding.carOptions.addView(row.root)
        }
        binding.carAdd.setOnClickListener {
            startActivity(Intent(requireContext(), VehicleFormActivity::class.java))
            dismiss()
        }
        return binding.root
    }

    private fun support(car: Vehicle): String {
        val usage = getString(
            when (car.usage) {
                UsageProfile.CITY -> R.string.switch_car_city
                UsageProfile.MIXED -> R.string.switch_car_mixed
                UsageProfile.ROAD -> R.string.switch_car_road
                null -> R.string.home_usage_manual
            }
        )
        // Tanque não informado não vira "50 L": isso só vale dentro da conta.
        return car.tankLiters?.let { getString(R.string.switch_car_tank, usage, it) } ?: usage
    }

    companion object {
        const val RESULT = "switch_car"
        const val KEY_PREVIOUS = "previous"
        const val KEY_CURRENT = "current"
        private const val TAG = "switch_car"

        fun show(manager: FragmentManager) {
            if (manager.findFragmentByTag(TAG) == null) SwitchCarSheet().show(manager, TAG)
        }
    }
}
