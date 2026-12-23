package com.tanquecerto.app.ui.garage

import androidx.core.os.bundleOf
import androidx.fragment.app.FragmentManager
import com.tanquecerto.app.R
import com.tanquecerto.app.data.VehicleStore
import com.tanquecerto.app.data.history.HistoryRepository
import com.tanquecerto.app.data.history.HistoryResult
import com.tanquecerto.app.ui.common.DeleteSheet

/** Confirma e faz a exclusão do carro, que apaga a foto e os abastecimentos dele e não tem volta. */
class GarageDeleteSheet : DeleteSheet() {

    private val id: String by lazy { requireNotNull(requireArguments().getString(KEY_ID)) }
    private val store by lazy { VehicleStore.from(requireContext()) }
    private val car by lazy { store.getVehicles().firstOrNull { it.id == id } }

    override val resultKey = RESULT_DELETED

    override fun sheetTitle(): CharSequence = getString(R.string.garage_delete_title, car?.name.orEmpty())

    override fun message(): CharSequence {
        val substitute = substituteAfterDelete(store.getVehicles(), store.getSelectedVehicle()?.id, id)
        return listOfNotNull(
            whatIsLost(),
            substitute?.let { getString(R.string.garage_delete_substitute, it.name) }
        ).joinToString(" ")
    }

    private fun whatIsLost(): String {
        if (!requireArguments().containsKey(KEY_REFUELS)) return getString(R.string.garage_delete_text_unknown)
        val refuels = requireArguments().getInt(KEY_REFUELS)
        return if (refuels == 0) {
            getString(R.string.garage_delete_text)
        } else {
            resources.getQuantityString(R.plurals.garage_delete_text_refuels, refuels, refuels)
        }
    }

    override fun delete(onResult: (Int?) -> Unit) {
        // Lido aqui: a exclusão roda no fundo, quando a gaveta já pode ter saído da tela.
        val vehicles = store
        val vehicleId = id
        HistoryRepository.from(requireContext())
            .deleteVehicleWithRefuels(vehicleId, { vehicles.delete(vehicleId) }) { result ->
                onResult(
                    when (result) {
                        is HistoryResult.Success -> null
                        is HistoryResult.Failure ->
                            if (vehicles.getVehicles().any { it.id == vehicleId }) {
                                R.string.delete_failed
                            } else {
                                R.string.garage_delete_refuels_kept
                            }
                    }
                )
            }
    }

    override fun onResume() {
        super.onResume()
        // Excluído enquanto a gaveta estava fechada em segundo plano ou era recriada.
        if (car == null) dismiss()
    }

    companion object {
        const val RESULT_DELETED = "garage_deleted"
        private const val KEY_ID = "id"
        private const val KEY_REFUELS = "refuels"
        private const val TAG = "garage_delete"

        /** [refuels] é quantos abastecimentos somem junto; nulo quando não deu para contar. */
        fun show(manager: FragmentManager, id: String, refuels: Int?) {
            if (manager.findFragmentByTag(TAG) != null) return
            GarageDeleteSheet().apply {
                arguments = bundleOf(KEY_ID to id).also { if (refuels != null) it.putInt(KEY_REFUELS, refuels) }
            }.show(manager, TAG)
        }
    }
}
