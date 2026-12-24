package com.tanquecerto.app.ui.backup

import android.view.View
import android.view.ViewTreeObserver
import androidx.activity.result.ActivityResultCaller
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.tanquecerto.app.R
import com.tanquecerto.app.data.Subscription
import com.tanquecerto.app.data.backup.BackupDocuments
import com.tanquecerto.app.data.backup.BackupExporter
import com.tanquecerto.app.data.backup.ExportState
import com.tanquecerto.app.ui.common.AppSnackbar
import com.tanquecerto.app.ui.common.launchOrExplain
import java.time.LocalDate

/**
 * Exportar backup a partir de uma tela: pergunta onde gravar, exporta e conta o resultado. O exportador
 * é um só, e o resultado aparece uma vez, na tela que estiver na frente e com o foco: a de trás está
 * pausada, e a coberta por um menu ou uma gaveta mostraria o aviso atrás deles. O que terminar sem
 * nenhuma livre espera a primeira que ficar.
 *
 * Precisa nascer com a tela, antes de ela começar: é o que entrega o arquivo escolhido se o Android a
 * recriar com o seletor aberto.
 *
 * @param caller quem recebe o arquivo escolhido.
 * @param owner a tela que precisa estar na frente para contar o resultado.
 * @param above a view que o aviso não pode cobrir, como a barra de abas.
 */
class BackupExport(
    caller: ActivityResultCaller,
    owner: LifecycleOwner,
    private val activity: () -> FragmentActivity,
    private val above: () -> View? = { null }
) {
    private val exporter by lazy { BackupExporter.from(activity()) }
    private val destination =
        caller.registerForActivityResult(ActivityResultContracts.CreateDocument(BACKUP_MIME_TYPE)) { uri ->
            if (uri != null) exporter.export(BackupDocuments(activity().contentResolver).destination(uri))
        }
    private var subscription: Subscription? = null
    private val onFocusChange = ViewTreeObserver.OnWindowFocusChangeListener { focused -> if (focused) showResult() }

    init {
        owner.lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onResume(owner: LifecycleOwner) {
                subscription = exporter.observe(::showResult)
                content().viewTreeObserver.addOnWindowFocusChangeListener(onFocusChange)
                showResult()
            }

            override fun onPause(owner: LifecycleOwner) {
                subscription?.cancel()
                subscription = null
                content().viewTreeObserver.removeOnWindowFocusChangeListener(onFocusChange)
            }
        })
    }

    /**
     * Pergunta onde gravar e devolve se a pergunta abriu. Com um resultado ainda por contar, ele aparece
     * primeiro: outra exportação o apagaria.
     */
    fun start(): Boolean = exporter.state == ExportState.Idle &&
        launchOrExplain(content(), above()) { destination.launch(backupFileName(LocalDate.now())) }

    private fun showResult() {
        val screen = activity()
        val finished = exporter.state as? ExportState.Finished
        if (finished == null || !screen.hasWindowFocus()) return
        exporter.acknowledge()
        if (!ExportNoticeSheet.show(screen, screen.supportFragmentManager, finished.result)) {
            AppSnackbar.show(content(), screen.getString(R.string.backup_exported), above())
        }
    }

    private fun content(): View = activity().findViewById(android.R.id.content)
}
