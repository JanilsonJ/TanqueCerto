package com.tanquecerto.app.launcherwidget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Build
import android.os.Bundle

/**
 * O widget da tela inicial, para decidir olhando a placa do posto. O desenho fica com o sistema e
 * sobrevive ao processo; ao ligar o aparelho ou atualizar o app, o Android pede outro aqui.
 */
class LauncherWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, widgetIds: IntArray) =
        LauncherWidget.draw(context, manager, widgetIds)

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, widgetId: Int, options: Bundle) {
        // Do Android 12 em diante cada desenho já leva todos os tamanhos.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) LauncherWidget.draw(context, manager, intArrayOf(widgetId))
    }
}
