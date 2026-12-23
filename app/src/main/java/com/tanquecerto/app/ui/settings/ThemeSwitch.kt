package com.tanquecerto.app.ui.settings

import com.tanquecerto.app.data.SettingsStore
import com.tanquecerto.app.domain.AppTheme
import com.tanquecerto.app.ui.common.SegmentedControl
import com.tanquecerto.app.ui.common.applyTheme

/** O seletor de tema: muda na hora, o que recria a tela. As opções seguem a ordem de [AppTheme]. */
fun SegmentedControl.bindTheme(store: SettingsStore) {
    onSelectionChange = { index ->
        val theme = AppTheme.entries[index]
        // O widget observa o mesmo ajuste.
        store.theme = theme
        applyTheme(theme)
    }
}
