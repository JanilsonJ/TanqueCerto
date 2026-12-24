package com.tanquecerto.app.ui.main

import android.content.Intent
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import com.tanquecerto.app.ui.apps.AppsActivity
import com.tanquecerto.app.ui.backup.BackupExport
import com.tanquecerto.app.ui.settings.SettingsActivity
import com.tanquecerto.app.ui.settings.WidgetBlockedSheet
import com.tanquecerto.app.ui.settings.WidgetOffSheet
import com.tanquecerto.app.ui.settings.isWidgetBlocked
import com.tanquecerto.app.ui.settings.openOnboarding

/**
 * O que o [HeaderMenu] precisa da tela das abas: abrir o que foi escolhido, com o menu já fora da
 * vista, e exportar o backup, com o aviso acima da barra. Basta criar um no `onCreate` da tela, que o
 * mantém vivo: antes de ela começar, para o seletor de arquivo sobreviver à recriação.
 */
class HeaderMenuHost(private val activity: AppCompatActivity, tabBar: () -> View) {
    private val export = BackupExport(activity, activity, { activity }, tabBar)

    init {
        activity.supportFragmentManager.setFragmentResultListener(HeaderMenu.RESULT, activity) { _, result ->
            open(HeaderMenu.action(result))
        }
    }

    private fun open(action: HeaderMenuAction) {
        when (action) {
            HeaderMenuAction.TURN_WIDGET_ON -> if (isWidgetBlocked(activity)) {
                WidgetBlockedSheet.show(activity.supportFragmentManager)
            } else {
                activity.openOnboarding()
            }
            HeaderMenuAction.TURN_WIDGET_OFF -> WidgetOffSheet.show(activity.supportFragmentManager)
            HeaderMenuAction.CHOOSE_APPS -> activity.startActivity(Intent(activity, AppsActivity::class.java))
            HeaderMenuAction.EXPORT_BACKUP -> export.start()
            HeaderMenuAction.OPEN_SETTINGS -> activity.startActivity(Intent(activity, SettingsActivity::class.java))
        }
    }
}
