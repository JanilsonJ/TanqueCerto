package com.tanquecerto.app.ui.backup

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.fragment.app.FragmentManager
import com.tanquecerto.app.R
import com.tanquecerto.app.data.backup.ExportResult
import com.tanquecerto.app.databinding.SheetMessageBinding
import com.tanquecerto.app.domain.backup.BackupProblem
import com.tanquecerto.app.ui.common.AppSheetFragment

/** O que não saiu como esperado na exportação. É importante demais para um aviso que some sozinho. */
class ExportNoticeSheet : AppSheetFragment() {

    override fun sheetTitle(): CharSequence = requireNotNull(requireArguments().getString(KEY_TITLE))

    override fun createContent(inflater: LayoutInflater, parent: ViewGroup, state: Bundle?): View {
        val views = SheetMessageBinding.inflate(inflater, parent, false)
        views.messageText.text = requireArguments().getString(KEY_TEXT)
        views.messageAction.setText(R.string.backup_understood)
        views.messageAction.setOnClickListener { dismiss() }
        return views.root
    }

    companion object {
        private const val TAG = "export_notice"
        private const val KEY_TITLE = "title"
        private const val KEY_TEXT = "text"

        /** Devolve `false` quando deu tudo certo e não há o que explicar. */
        fun show(context: Context, manager: FragmentManager, result: ExportResult): Boolean {
            val text = context.explanation(result) ?: return false
            val title = context.getString(
                if (result is ExportResult.Success) R.string.backup_partial_title else R.string.backup_failed_title
            )
            ExportNoticeSheet().apply { arguments = bundleOf(KEY_TITLE to title, KEY_TEXT to text) }.show(manager, TAG)
            return true
        }

        private fun Context.explanation(result: ExportResult): String? = when (result) {
            is ExportResult.Success -> result.leftOut.takeUnless { it.isEmpty }?.let(::leftOutText)
            ExportResult.HistoryUnavailable -> getString(R.string.backup_failed_history)
            is ExportResult.NotRestorable -> when (val problem = result.problem) {
                is BackupProblem.InvalidValue ->
                    getString(R.string.backup_failed_invalid, placeText(problem.place))
                BackupProblem.TooLarge -> getString(R.string.backup_failed_too_large)
                BackupProblem.NotABackup, BackupProblem.NewerVersion, BackupProblem.Damaged ->
                    getString(R.string.backup_failed_check)
            }
            ExportResult.NotOpened -> getString(R.string.backup_failed_open)
            is ExportResult.NotWritten -> getString(
                if (result.overOldFile) R.string.backup_failed_overwrite else R.string.backup_failed_write
            )
        }
    }
}
