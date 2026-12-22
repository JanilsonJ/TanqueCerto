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
import com.tanquecerto.app.databinding.GarageDeleteSheetBinding
import com.tanquecerto.app.ui.common.AppSheetFragment

/**
 * Confirma e faz a exclusão, que apaga a foto e não tem volta. Se não gravar, a gaveta continua
 * aberta com o motivo; se gravar, avisa por [RESULT_DELETED].
 */
class GarageDeleteSheet : AppSheetFragment() {

    private val id: String by lazy { requireNotNull(requireArguments().getString(KEY_ID)) }
    private val store by lazy { VehicleStore.from(requireContext()) }
    private val car by lazy { store.getVehicles().firstOrNull { it.id == id } }
    private var failed = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        failed = savedInstanceState?.getBoolean(KEY_FAILED) == true
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean(KEY_FAILED, failed)
        super.onSaveInstanceState(outState)
    }

    override fun sheetTitle(): CharSequence = getString(R.string.garage_delete_title, car?.name.orEmpty())

    override fun createContent(inflater: LayoutInflater, parent: ViewGroup, state: Bundle?): View {
        val binding = GarageDeleteSheetBinding.inflate(inflater, parent, false)
        val substitute = substituteAfterDelete(store.getVehicles(), store.getSelectedVehicle()?.id, id)
        binding.deleteText.text = listOfNotNull(
            getString(R.string.garage_delete_text),
            substitute?.let { getString(R.string.garage_delete_substitute, it.name) }
        ).joinToString(" ")
        binding.deleteError.isVisible = failed
        binding.deleteKeep.setOnClickListener { dismiss() }
        binding.deleteConfirm.setOnClickListener {
            failed = !store.delete(id)
            binding.deleteError.isVisible = failed
            if (!failed) {
                parentFragmentManager.setFragmentResult(RESULT_DELETED, Bundle.EMPTY)
                dismiss()
            }
        }
        return binding.root
    }

    override fun onResume() {
        super.onResume()
        if (car == null) dismiss()
    }

    companion object {
        const val RESULT_DELETED = "garage_deleted"
        private const val KEY_ID = "id"
        private const val KEY_FAILED = "failed"
        private const val TAG = "garage_delete"

        fun show(manager: FragmentManager, id: String) {
            if (manager.findFragmentByTag(TAG) != null) return
            GarageDeleteSheet().apply { arguments = bundleOf(KEY_ID to id) }.show(manager, TAG)
        }
    }
}
