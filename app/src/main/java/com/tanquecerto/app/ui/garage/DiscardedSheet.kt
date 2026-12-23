package com.tanquecerto.app.ui.garage

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.fragment.app.FragmentManager
import com.tanquecerto.app.R
import com.tanquecerto.app.databinding.SheetConsumptionDiscardedBinding
import com.tanquecerto.app.ui.common.AppSheetFragment
import com.tanquecerto.app.ui.common.ListRowView

/** Por que cada trecho ficou fora do consumo real. Recebe os textos prontos, para voltar igual ao girar. */
class DiscardedSheet : AppSheetFragment() {

    override fun sheetTitle(): CharSequence = getString(R.string.consumption_discarded_title)

    override fun createContent(inflater: LayoutInflater, parent: ViewGroup, state: Bundle?): View {
        val views = SheetConsumptionDiscardedBinding.inflate(inflater, parent, false)
        val titles = requireArguments().getStringArrayList(KEY_TITLES).orEmpty()
        val reasons = requireArguments().getStringArrayList(KEY_REASONS).orEmpty()
        titles.zip(reasons).forEach { (title, reason) ->
            val row = ListRowView(requireContext())
            row.title = title
            row.subtitle = reason
            views.discardedRows.addView(row)
        }
        return views.root
    }

    companion object {
        private const val KEY_TITLES = "titles"
        private const val KEY_REASONS = "reasons"
        private const val TAG = "discarded_stretches"

        /** [stretches] são pares de datas e motivo. */
        fun show(manager: FragmentManager, stretches: List<Pair<String, String>>) {
            if (manager.findFragmentByTag(TAG) != null) return
            DiscardedSheet().apply {
                arguments = bundleOf(
                    KEY_TITLES to ArrayList(stretches.map { it.first }),
                    KEY_REASONS to ArrayList(stretches.map { it.second })
                )
            }.show(manager, TAG)
        }
    }
}
