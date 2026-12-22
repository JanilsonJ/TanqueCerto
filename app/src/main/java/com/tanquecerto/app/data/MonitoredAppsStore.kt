package com.tanquecerto.app.data

import android.content.Context
import android.content.SharedPreferences

/** Apps escolhidos pela pessoa para mostrar o widget. Dividem o arquivo com os carros. */
class MonitoredAppsStore(private val preferences: SharedPreferences) {
    private val observers = PreferenceObservers(preferences, setOf(KEY_PACKAGES))

    /** Inclui os que foram desinstalados. */
    fun selected(): Set<String> = preferences.getStringSet(KEY_PACKAGES, emptySet()).orEmpty().toSet()

    /** Muda só este app: os demais escolhidos ficam, mesmo os que não estão instalados agora. */
    fun setMonitored(packageName: String, monitored: Boolean) {
        val current = selected()
        change(if (monitored) current + packageName else current - packageName).apply()
    }

    /** Grava de forma síncrona; `false` quando a gravação em disco falha. */
    fun replaceAll(packages: Set<String>): Boolean = change(packages).commit()

    /** O ouvinte roda na thread principal. */
    fun observe(listener: () -> Unit): Subscription = observers.add(listener)

    private fun change(packages: Set<String>): SharedPreferences.Editor =
        preferences.edit().putStringSet(KEY_PACKAGES, packages).remove(KEY_LEGACY_PACKAGE)

    companion object {
        private const val KEY_PACKAGES = "target_package_names"

        /** De quando o app só monitorava um. */
        private const val KEY_LEGACY_PACKAGE = "target_package_name"

        fun from(context: Context) = MonitoredAppsStore(
            context.applicationContext.getSharedPreferences(VehicleStore.PREFERENCES, Context.MODE_PRIVATE)
        )
    }
}
