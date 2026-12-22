package com.tanquecerto.app.ui.garage

import android.app.Dialog
import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AlertDialog
import androidx.core.os.bundleOf
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentManager
import com.tanquecerto.app.R
import com.tanquecerto.app.VehicleFormActivity
import com.tanquecerto.app.data.VehicleStore

/** Ações de um carro. A falha ao excluir é devolvida em [RESULT_DELETE_FAILED]. */
class VehicleOptionsDialog : DialogFragment() {

    private enum class Action(val label: Int) {
        SELECT(R.string.vehicle_action_select),
        EDIT(R.string.vehicle_action_edit),
        DELETE(R.string.vehicle_action_delete)
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val id = requireNotNull(requireArguments().getString(KEY_ID))
        val store = VehicleStore.from(requireContext())
        val car = store.getVehicles().firstOrNull { it.id == id }
        val inUse = store.getSelectedVehicle()?.id == id
        val actions = Action.entries.filterNot { inUse && it == Action.SELECT }
        return AlertDialog.Builder(requireContext())
            .setTitle(car?.name)
            .setItems(actions.map { getString(it.label) }.toTypedArray()) { _, which ->
                when (actions[which]) {
                    Action.SELECT -> store.select(id)
                    Action.EDIT -> startActivity(
                        Intent(requireContext(), VehicleFormActivity::class.java)
                            .putExtra(VehicleFormActivity.EXTRA_ID, id)
                    )
                    Action.DELETE -> if (!store.delete(id)) {
                        parentFragmentManager.setFragmentResult(RESULT_DELETE_FAILED, Bundle.EMPTY)
                    }
                }
            }
            .create()
    }

    companion object {
        const val RESULT_DELETE_FAILED = "vehicle_delete_failed"
        private const val KEY_ID = "id"
        private const val TAG = "vehicle_options"

        fun show(manager: FragmentManager, id: String) {
            if (manager.findFragmentByTag(TAG) != null) return
            VehicleOptionsDialog().apply { arguments = bundleOf(KEY_ID to id) }.show(manager, TAG)
        }
    }
}
