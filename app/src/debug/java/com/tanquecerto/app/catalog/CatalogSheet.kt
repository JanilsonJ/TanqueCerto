package com.tanquecerto.app.catalog

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.tanquecerto.app.R
import com.tanquecerto.app.databinding.CatalogSheetBinding
import com.tanquecerto.app.ui.common.AppSheetFragment

/** Gaveta de exemplo do catálogo, com campos para conferir o teclado. */
class CatalogSheet : AppSheetFragment() {

    override fun sheetTitle(): CharSequence = getString(R.string.catalog_sheet_title)

    override fun createContent(inflater: LayoutInflater, parent: ViewGroup, state: Bundle?): View {
        val content = CatalogSheetBinding.inflate(inflater, parent, false)
        content.catalogSheetDone.setOnClickListener { dismiss() }
        return content.root
    }
}
