package com.tanquecerto.app.ui.expenses

import androidx.core.os.bundleOf
import androidx.fragment.app.FragmentManager
import com.tanquecerto.app.R
import com.tanquecerto.app.data.history.HistoryRepository
import com.tanquecerto.app.data.history.HistoryResult
import com.tanquecerto.app.domain.history.Refuel
import com.tanquecerto.app.ui.common.DeleteSheet

/** Confirma e faz a exclusão de um abastecimento. */
class RefuelDeleteSheet : DeleteSheet() {

    override val resultKey = RESULT_DELETED

    override fun sheetTitle(): CharSequence = getString(R.string.refuel_delete_title)

    override fun message(): CharSequence = getString(R.string.refuel_delete_text)

    override fun delete(onResult: (Int?) -> Unit) {
        val id = requireNotNull(requireArguments().getString(KEY_ID))
        HistoryRepository.from(requireContext()).deleteRefuel(id) { result ->
            onResult(
                when (result) {
                    is HistoryResult.Success -> null
                    is HistoryResult.Failure -> R.string.delete_failed
                }
            )
        }
    }

    companion object {
        const val RESULT_DELETED = "refuel_deleted"
        private const val KEY_ID = "id"
        private const val TAG = "refuel_delete"

        fun show(manager: FragmentManager, refuel: Refuel) {
            if (manager.findFragmentByTag(TAG) != null) return
            RefuelDeleteSheet().apply { arguments = bundleOf(KEY_ID to refuel.id) }.show(manager, TAG)
        }
    }
}
