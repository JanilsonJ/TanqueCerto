package com.tanquecerto.app

import android.app.Application
import com.tanquecerto.app.data.SettingsStore
import com.tanquecerto.app.data.backup.BackupImporter
import com.tanquecerto.app.launcherwidget.LauncherWidgetUpdater
import com.tanquecerto.app.ui.common.applyTheme

class TanqueCertoApp : Application() {
    private val launcherWidget by lazy { LauncherWidgetUpdater(this) }

    override fun onCreate() {
        super.onCreate()
        // O modo noturno não é guardado pelo AppCompat: precisa ser aplicado a cada processo.
        applyTheme(SettingsStore.from(this).theme)
        BackupImporter.resumeInterrupted(this)
        launcherWidget.start()
    }
}
