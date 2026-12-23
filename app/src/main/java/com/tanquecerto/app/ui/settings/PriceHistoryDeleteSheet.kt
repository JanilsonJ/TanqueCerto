package com.tanquecerto.app.ui.settings

import androidx.fragment.app.FragmentManager
import com.tanquecerto.app.R
import com.tanquecerto.app.data.history.HistoryRepository
import com.tanquecerto.app.data.history.HistoryResult
import com.tanquecerto.app.domain.history.PriceHistory
import com.tanquecerto.app.ui.common.DeleteSheet

/** Apaga as leituras de preço e o histórico de comparações. A última comparação e os abastecimentos não são tocados. */
class PriceHistoryDeleteSheet : DeleteSheet() {

    override val resultKey = RESULT_DELETED

    override fun sheetTitle(): CharSequence = getString(R.string.price_history_delete_title)

    override fun message(): CharSequence {
        val days = PriceHistory.RETENTION.toDays().toInt()
        return resources.getQuantityString(R.plurals.price_history_delete_text, days, days)
    }

    override fun delete(onResult: (failure: Int?) -> Unit) {
        HistoryRepository.from(requireContext()).deletePriceReadings { result ->
            onResult(
                when (result) {
                    is HistoryResult.Success -> null
                    is HistoryResult.Failure -> R.string.delete_failed
                }
            )
        }
    }

    companion object {
        const val RESULT_DELETED = "price_history_deleted"
        private const val TAG = "price_history_delete"

        fun show(manager: FragmentManager) {
            if (manager.findFragmentByTag(TAG) == null) PriceHistoryDeleteSheet().show(manager, TAG)
        }
    }
}
