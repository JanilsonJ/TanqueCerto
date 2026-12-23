package com.tanquecerto.app.ui.main

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import com.tanquecerto.app.ui.backup.ImportActivity
import com.tanquecerto.app.ui.expenses.RefuelActivity
import com.tanquecerto.app.ui.history.PriceHistoryActivity
import com.tanquecerto.app.ui.result.ResultActivity
import com.tanquecerto.app.ui.screenshot.ScreenshotActivity
import com.tanquecerto.app.ui.trip.TripActivity
import com.tanquecerto.app.ui.vehicle.VehicleFormActivity

/** O que está aberto na tarefa do app: a tela da frente e se ela é nossa. */
internal data class OpenScreens(val top: String, val topIsOurs: Boolean)

/** Telas com algo que a pessoa pode ter começado e se perde ao fechar. */
private val unfinishedWork = setOf(
    VehicleFormActivity::class.java.name,
    RefuelActivity::class.java.name,
    ScreenshotActivity::class.java.name,
    ImportActivity::class.java.name,
    TripActivity::class.java.name,
    // Podem estar com os campos de preço abertos, e daqui não dá para saber. O Resultado também é
    // aberto por cima de outra desta lista.
    ResultActivity::class.java.name,
    PriceHistoryActivity::class.java.name
)

/**
 * Se voltar ao Início, fechando o que está por cima dele, jogaria fora algo que a pessoa começou.
 * [screens] nulo é o app fechado.
 */
internal fun hasUnfinishedWork(screens: OpenScreens?): Boolean = when {
    screens == null -> false
    // A galeria, a câmera ou o seletor de arquivos, chamados por uma das nossas.
    !screens.topIsOurs -> true
    else -> screens.top in unfinishedWork
}

/**
 * Fecha esta tela, que não é da tarefa do app, e abre os campos de preço: no Início já aberto ou, com
 * trabalho pela metade, por cima dele, sem fechá-lo.
 */
internal fun Activity.leaveForCompare() {
    finish()
    startActivity(
        if (hasUnfinishedWork(openScreens())) {
            ResultActivity.compareIntent(this).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            MainActivity.compareIntent(this)
        }
    )
}

/**
 * Fecha esta tela, que pode estar na tarefa de outro app, e mostra o resultado na nossa. Voltar leva
 * ao Início ou, se havia trabalho pela metade, a ele.
 */
internal fun Activity.leaveForResult() {
    finish()
    val result = ResultActivity.intent(this).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (hasUnfinishedWork(openScreens())) {
        startActivity(result)
    } else {
        startActivities(arrayOf(MainActivity.homeIntent(this), result))
    }
}

/** As telas que já estão se encerrando não contam. */
private fun Context.openScreens(): OpenScreens? =
    getSystemService(ActivityManager::class.java).appTasks.mapNotNull { it.taskInfo }
        // O abastecimento aberto sobre o app do posto tem uma tarefa só dele, sem o Início.
        .filter { it.baseIntent.flags and Intent.FLAG_ACTIVITY_NEW_DOCUMENT == 0 }
        .firstNotNullOfOrNull { task ->
            task.topActivity?.let { OpenScreens(it.className, it.packageName == packageName) }
        }
