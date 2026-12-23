package com.tanquecerto.app.ui.common

import android.content.ActivityNotFoundException
import android.view.View
import com.tanquecerto.app.R

/**
 * Abre um seletor do Android com [launch]. Há celular sem ele, retirado pelo fabricante ou pela
 * pessoa: aí explica em [host], e o retorno é `false`.
 */
internal fun launchOrExplain(host: View, above: View? = null, launch: () -> Unit): Boolean = try {
    launch()
    true
} catch (_: ActivityNotFoundException) {
    AppSnackbar.show(host, host.context.getString(R.string.no_file_picker), above)
    false
}
