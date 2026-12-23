package com.tanquecerto.app.ui.expenses

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.BundleCompat
import androidx.core.os.bundleOf
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import androidx.fragment.app.FragmentManager
import com.tanquecerto.app.data.VehicleStore
import com.tanquecerto.app.databinding.ItemHomeCarBinding
import com.tanquecerto.app.databinding.SheetHomeSwitchCarBinding
import com.tanquecerto.app.ui.common.AppSheetFragment
import java.io.Serializable

/** Uma escolha da gaveta; [id] nulo é "todos os carros". */
data class CarOption(val id: String?, val name: String) : Serializable

/** Escolhe um carro sem trocar o que está em uso. A resposta chega na chave dada em [show]. */
class CarChoiceSheet : AppSheetFragment() {

    override fun sheetTitle(): CharSequence = requireArguments().getString(KEY_TITLE).orEmpty()

    override fun createContent(inflater: LayoutInflater, parent: ViewGroup, state: Bundle?): View {
        val binding = SheetHomeSwitchCarBinding.inflate(inflater, parent, false)
        val cars = VehicleStore.from(requireContext()).getVehicles().associateBy { it.id }
        val selected = requireArguments().getString(KEY_SELECTED)
        binding.carAdd.isVisible = false
        options().forEach { option ->
            val row = ItemHomeCarBinding.inflate(inflater, binding.carOptions, false)
            val car = cars[option.id]
            row.optionThumb.isVisible = car != null
            car?.let(row.optionThumb::show)
            row.optionName.text = option.name
            row.optionSupport.isVisible = false
            row.root.isSelected = option.id == selected
            row.optionCheck.isInvisible = option.id != selected
            row.root.setOnClickListener {
                parentFragmentManager.setFragmentResult(requireNotNull(tag), bundleOf(KEY_CHOSEN to option.id))
                dismiss()
            }
            binding.carOptions.addView(row.root)
        }
        return binding.root
    }

    private fun options(): List<CarOption> =
        BundleCompat.getSerializable(requireArguments(), KEY_OPTIONS, ArrayList::class.java)
            .orEmpty().filterIsInstance<CarOption>()

    companion object {
        private const val KEY_TITLE = "title"
        private const val KEY_OPTIONS = "options"
        private const val KEY_SELECTED = "selected"
        private const val KEY_CHOSEN = "chosen"

        fun show(
            manager: FragmentManager,
            requestKey: String,
            title: String,
            options: List<CarOption>,
            selectedId: String?
        ) {
            if (manager.findFragmentByTag(requestKey) != null) return
            CarChoiceSheet().apply {
                arguments = bundleOf(
                    KEY_TITLE to title,
                    KEY_OPTIONS to ArrayList(options),
                    KEY_SELECTED to selectedId
                )
            }.show(manager, requestKey)
        }

        fun chosenId(result: Bundle): String? = result.getString(KEY_CHOSEN)
    }
}
