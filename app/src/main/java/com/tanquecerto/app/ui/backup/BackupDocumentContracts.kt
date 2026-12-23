package com.tanquecerto.app.ui.backup

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import com.tanquecerto.app.R
import com.tanquecerto.app.ui.common.AppSnackbar
import java.time.LocalDate

internal const val BACKUP_MIME_TYPE = "application/json"

/** Escolher o arquivo a restaurar. */
internal class OpenBackup : ActivityResultContract<Unit, Uri?>() {
    private val document = ActivityResultContracts.OpenDocument()

    /**
     * Cada gerenciador dá um tipo ao `.json`, e o que não bate com o pedido aparece apagado: por isso
     * qualquer arquivo pode ser escolhido, e quem decide se serve é o conteúdo.
     */
    override fun createIntent(context: Context, input: Unit): Intent =
        document.createIntent(context, arrayOf(BACKUP_MIME_TYPE, "*/*"))

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? = document.parseResult(resultCode, intent)
}

internal fun ActivityResultLauncher<Unit>.launchPicker(host: View, above: View? = null) =
    launchOrExplain(host, above) { launch(Unit) }

internal fun ActivityResultLauncher<String>.launchCreator(host: View, above: View? = null) =
    launchOrExplain(host, above) { launch(backupFileName(LocalDate.now())) }

private fun launchOrExplain(host: View, above: View?, launch: () -> Unit) = try {
    launch()
} catch (_: ActivityNotFoundException) {
    // Há celular sem o seletor de arquivos do Android, retirado pelo fabricante ou pela pessoa.
    AppSnackbar.show(host, host.context.getString(R.string.backup_no_file_picker), above)
    Unit
}
