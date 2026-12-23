package com.tanquecerto.app.launcherwidget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import com.tanquecerto.app.R
import com.tanquecerto.app.data.LastReadingStore
import com.tanquecerto.app.data.VehicleStore
import com.tanquecerto.app.ui.main.MainActivity
import com.tanquecerto.app.ui.vehicle.FormStep
import com.tanquecerto.app.ui.vehicle.VehicleFormActivity
import java.time.ZoneId

/**
 * Redesenha o widget da tela inicial quando o carro ou a última leitura mudam. Basta observar enquanto
 * o processo existe: só ele grava nas lojas. Quem cria guarda: sem as lojas, a observação morre.
 */
class LauncherWidgetUpdater(private val context: Context) {
    private val vehicles = VehicleStore.from(context)
    private val readings = LastReadingStore.from(context)

    fun start() {
        vehicles.observe(::drawAll)
        readings.observe(::drawAll)
    }

    private fun drawAll() {
        // Nulo no aparelho sem suporte a widgets.
        val manager = context.getSystemService(AppWidgetManager::class.java) ?: return
        val widgetIds = manager.getAppWidgetIds(ComponentName(context, LauncherWidgetProvider::class.java))
        LauncherWidget.draw(context, manager, widgetIds)
    }
}

/** Desenha o widget da tela inicial a partir das lojas. */
internal object LauncherWidget {

    fun draw(context: Context, manager: AppWidgetManager, widgetIds: IntArray) {
        if (widgetIds.isEmpty()) return
        val state = launcherWidgetState(
            VehicleStore.from(context).getSelectedVehicle(),
            LastReadingStore.from(context).get(),
            ZoneId.systemDefault()
        )
        val text = context.launcherWidgetText(state)
        val tap = tapAction(context, state)
        fun views(size: LauncherWidgetSize) = views(context, size, text, tap)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val bySize = LauncherWidgetSize.entries.associate { SizeF(it.minWidth, it.minHeight) to views(it) }
            manager.updateAppWidget(widgetIds, RemoteViews(bySize))
        } else {
            widgetIds.forEach { id ->
                val options = manager.getAppWidgetOptions(id)
                manager.updateAppWidget(id, RemoteViews(views(landscapeSize(options)), views(portraitSize(options))))
            }
        }
    }

    // O sistema informa as medidas das duas orientações juntas: em pé, a menor largura com a maior altura.
    private fun portraitSize(options: Bundle) = LauncherWidgetSize.fitting(
        options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH).toFloat(),
        options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).toFloat()
    )

    private fun landscapeSize(options: Bundle) = LauncherWidgetSize.fitting(
        options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH).toFloat(),
        options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT).toFloat()
    )

    private fun views(
        context: Context,
        size: LauncherWidgetSize,
        text: LauncherWidgetText,
        tap: PendingIntent
    ): RemoteViews = RemoteViews(context.packageName, size.layout).apply {
        setOnClickPendingIntent(android.R.id.background, tap)
        setContentDescription(android.R.id.background, text.spoken)
        showText(R.id.launcherWidgetLabel, text.label)
        showText(R.id.launcherWidgetMain, text.main)
        when (size) {
            LauncherWidgetSize.COMPACT -> {
                showText(R.id.launcherWidgetSupport, text.briefSupport)
                setViewVisibility(R.id.launcherWidgetMark, View.GONE)
            }
            LauncherWidgetSize.WIDE -> {
                showText(R.id.launcherWidgetSupport, text.datedSupport)
                setViewVisibility(R.id.launcherWidgetMark, View.VISIBLE)
            }
            LauncherWidgetSize.TALL, LauncherWidgetSize.LARGE -> {
                showText(R.id.launcherWidgetSupport, text.support)
                showText(R.id.launcherWidgetCar, text.car)
                // Na largura de duas células a origem seria cortada: fica a data.
                val origin = if (size == LauncherWidgetSize.LARGE) text.origin else text.origin?.let { text.briefSupport }
                showText(R.id.launcherWidgetOrigin, origin)
            }
        }
    }

    private fun RemoteViews.showText(id: Int, text: String?) {
        setViewVisibility(id, if (text == null) View.GONE else View.VISIBLE)
        setTextViewText(id, text)
    }

    /** Sem carro ou sem consumo, digitar preço não resolve: o toque leva ao que falta. */
    private fun tapAction(context: Context, state: LauncherWidgetState): PendingIntent {
        val intent = when (state) {
            LauncherWidgetState.NoVehicle -> VehicleFormActivity.intent(context)
            is LauncherWidgetState.MissingConsumption ->
                VehicleFormActivity.intent(context, state.vehicle.id, FormStep.CONSUMPTION)
            is LauncherWidgetState.MissingPrice,
            is LauncherWidgetState.EthanolLimit,
            is LauncherWidgetState.RunningCost -> MainActivity.compareIntent(context)
        }
        // SINGLE_TOP, e não CLEAR_TOP: um cadastro aberto por cima não pode ser fechado sem salvar.
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(
            context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
