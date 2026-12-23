package com.tanquecerto.app.launcherwidget

import android.app.Activity
import android.os.Bundle
import com.tanquecerto.app.ui.main.leaveForCompare

/**
 * O toque no widget da tela inicial, sem tela própria. O widget é desenhado muito antes do toque, e só
 * na hora dá para saber o que está aberto no app e se pode ser fechado.
 */
class LauncherWidgetTapActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        leaveForCompare()
    }
}
