package com.tanquecerto.app.ui.settings

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Build
import com.tanquecerto.app.FuelCalculatorAccessibilityService
import com.tanquecerto.app.R
import com.tanquecerto.app.data.MonitoredAppsStore

/** Onde o widget aparece: os apps PostoAki instalados e os escolhidos pela pessoa. */
object MonitoredApps {

    /** Nomes dos apps, sem repetir, com o PostoAki primeiro. Lista os apps: fora da thread principal. */
    fun names(context: Context): List<String> {
        val packageManager = context.packageManager
        val postoAki = launcherActivities(packageManager)
            .map { it.activityInfo.packageName }
            .distinct()
            .filter(::isPostoAki)
        return orderNames(postoAki, MonitoredAppsStore.from(context).selected()) { label(context, it) }
    }

    fun isPostoAki(packageName: String): Boolean =
        packageName.startsWith(FuelCalculatorAccessibilityService.POSTOAKI_PACKAGE_PREFIX)

    internal fun orderNames(
        postoAki: List<String>,
        selected: Set<String>,
        labelOf: (String) -> String?
    ): List<String> {
        // Desinstalado sai da contagem: sem nome, não entra.
        fun labels(packages: Collection<String>) = packages.mapNotNull(labelOf).sorted()
        return (labels(postoAki) + labels(selected - postoAki.toSet())).distinct()
    }

    /** Nome do app, ou nulo se não está instalado. */
    fun label(context: Context, packageName: String): String? = try {
        val packageManager = context.packageManager
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0)).toString()
    } catch (_: PackageManager.NameNotFoundException) {
        null
    }

    /** "Aparece em Rede Avenida e mais 1". */
    fun summary(context: Context, names: List<String>): String {
        val first = names.firstOrNull() ?: return context.getString(R.string.widget_apps_none)
        val others = names.size - 1
        return if (others == 0) {
            context.getString(R.string.widget_apps_one, first)
        } else {
            context.resources.getQuantityString(R.plurals.widget_apps_more, others, first, others)
        }
    }

    /** Telas de abertura dos apps instalados. Consulta o sistema: fora da thread principal. */
    fun launcherActivities(packageManager: PackageManager): List<ResolveInfo> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return if (Build.VERSION.SDK_INT >= 33) {
            packageManager.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(intent, 0)
        }
    }
}
