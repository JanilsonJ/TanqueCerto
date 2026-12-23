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
import com.tanquecerto.app.databinding.SheetConsumptionUseBinding
import com.tanquecerto.app.databinding.ViewValueLineBinding
import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.ui.common.AppSheetFragment
import com.tanquecerto.app.ui.common.Formatters
import com.tanquecerto.app.ui.common.fullName

/**
 * Confirma a troca do consumo do cadastro pelo medido, com o valor de hoje e o novo. Se gravar,
 * avisa por [RESULT_UPDATED]; se não, continua aberta com o motivo.
 */
class UseConsumptionSheet : AppSheetFragment() {
    private val store by lazy { VehicleStore.from(requireContext()) }
    private val type by lazy { FuelType.valueOf(requireNotNull(requireArguments().getString(KEY_TYPE))) }
    private var failed = false
    private val measured by lazy { requireArguments().getDouble(KEY_MEASURED) }

    override fun sheetTitle(): CharSequence = getString(R.string.consumption_use_title)

    override fun createContent(inflater: LayoutInflater, parent: ViewGroup, state: Bundle?): View {
        val views = SheetConsumptionUseBinding.inflate(inflater, parent, false)
        // Sem o carro, ou com o motor trocado, a gaveta fecha no onResume.
        val car = currentCar() ?: return views.root
        val change = consumptionChange(car, type, measured)
        val name = getString(type.fullName)
        views.useText.text = getString(R.string.consumption_use_text, car.name, name.lowercase())
        addValue(inflater, views, R.string.consumption_use_current, change.current)
        addValue(inflater, views, R.string.consumption_use_new, change.new)
        views.useBasis.text = basisText()
        views.useNote.text = noteOf(change)
        views.useNote.isVisible = views.useNote.text.isNotEmpty()
        failed = state?.getBoolean(KEY_FAILED) == true
        views.useError.isVisible = failed
        views.useConfirm.setOnClickListener { apply(views) }
        views.useKeep.setOnClickListener { dismiss() }
        return views.root
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean(KEY_FAILED, failed)
        super.onSaveInstanceState(outState)
    }

    override fun onResume() {
        super.onResume()
        if (currentCar() == null) dismiss()
    }

    private fun currentCar(): Vehicle? {
        val id = requireArguments().getString(KEY_CAR)
        return store.getVehicles().firstOrNull { it.id == id && type in it.engine.fuelTypes }
    }

    private fun addValue(inflater: LayoutInflater, views: SheetConsumptionUseBinding, label: Int, value: Double?) {
        val line = ViewValueLineBinding.inflate(inflater, views.useValues, true)
        line.lineLabel.setText(label)
        line.lineValue.text = value
            ?.let { getString(R.string.garage_km_per_liter, Formatters.consumption(it)) }
            ?: getString(R.string.garage_consumption_unknown)
    }

    /** "Média de 3 trechos entre tanques cheios, 1.240 km." */
    private fun basisText(): String {
        val stretches = requireArguments().getInt(KEY_STRETCHES)
        val km = Formatters.distance(requireArguments().getInt(KEY_KM).toDouble())
        return resources.getQuantityString(R.plurals.consumption_stretches, stretches, stretches, km)
    }

    /** O que mais muda no cadastro, para ninguém estranhar o valor do outro combustível depois. */
    private fun noteOf(change: ConsumptionChange): String {
        val table = getString(R.string.consumption_use_leaves_table).takeIf { change.leavesTable }
        val others = change.adjusted.map { (other, value) ->
            getString(R.string.consumption_use_adjusted, getString(other.fullName), Formatters.consumption(value))
        }
        return (listOfNotNull(table) + others).joinToString(" ")
    }

    private fun apply(views: SheetConsumptionUseBinding) {
        // Lido de novo: outra tela pode ter mudado o carro com a gaveta aberta.
        val car = currentCar()
        if (car == null) {
            dismiss()
            return
        }
        val saved = store.update(consumptionChange(car, type, measured).updated)
        failed = !saved
        views.useError.isVisible = failed
        if (failed) return
        parentFragmentManager.setFragmentResult(RESULT_UPDATED, bundleOf(KEY_NAME to car.name))
        dismiss()
    }

    companion object {
        const val RESULT_UPDATED = "consumption_updated"
        private const val KEY_CAR = "car"
        private const val KEY_TYPE = "type"
        private const val KEY_MEASURED = "measured"
        private const val KEY_STRETCHES = "stretches"
        private const val KEY_KM = "km"
        private const val KEY_FAILED = "failed"
        private const val KEY_NAME = "name"
        private const val TAG = "use_consumption"

        fun carName(result: Bundle): String = result.getString(KEY_NAME).orEmpty()

        fun show(manager: FragmentManager, car: Vehicle, use: UseButton) {
            if (manager.findFragmentByTag(TAG) != null) return
            UseConsumptionSheet().apply {
                arguments = bundleOf(
                    KEY_CAR to car.id,
                    KEY_TYPE to use.type.name,
                    KEY_MEASURED to use.kmPerLiter,
                    KEY_STRETCHES to use.basis.stretches,
                    KEY_KM to use.basis.km
                )
            }.show(manager, TAG)
        }
    }
}
