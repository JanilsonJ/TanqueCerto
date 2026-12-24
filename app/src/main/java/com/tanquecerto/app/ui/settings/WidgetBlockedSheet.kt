package com.tanquecerto.app.ui.settings

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.FragmentManager
import com.tanquecerto.app.R
import com.tanquecerto.app.databinding.SheetMessageBinding
import com.tanquecerto.app.ui.common.AppSheetFragment

/** Por que o widget não pode ser ligado nesta versão e o que usar no lugar. */
class WidgetBlockedSheet : AppSheetFragment() {

    override fun sheetTitle(): CharSequence = getString(R.string.widget_blocked_title)

    override fun createContent(inflater: LayoutInflater, parent: ViewGroup, state: Bundle?): View {
        val views = SheetMessageBinding.inflate(inflater, parent, false)
        views.messageText.setText(R.string.widget_blocked_text)
        views.messageAction.setText(R.string.widget_blocked_understood)
        views.messageAction.setOnClickListener { dismiss() }
        return views.root
    }

    companion object {
        private const val TAG = "widget_blocked"

        fun show(manager: FragmentManager) {
            if (manager.findFragmentByTag(TAG) == null) WidgetBlockedSheet().show(manager, TAG)
        }
    }
}
