package com.tanquecerto.app

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.security.advancedprotection.AdvancedProtectionManager
import android.util.Log
import android.view.accessibility.AccessibilityManager
import com.tanquecerto.app.data.Subscription

/**
 * O widget de fato: ligado, desligado, com a chave ligada e o serviço encerrado pelo Android, ou
 * bloqueado, quando esta versão foi montada sem declarar o serviço no manifesto.
 */
enum class WidgetStatus { ON, OFF, STALLED, BLOCKED }

/** Estado e atalhos da única permissão especial do app: o serviço de acessibilidade. */
object AccessibilityAccess {
    private const val LOG_TAG = "TanqueCerto"

    private val observers = mutableSetOf<Runnable>()

    fun status(context: Context): WidgetStatus =
        widgetStatus(isDeclared(context), isEnabled(context), isSwitchedOn(context))

    /**
     * A decisão, sem Android: chave ligada sem o serviço rodando é o estado "parado". Acontece, por
     * exemplo, após uma reinstalação; desligar e ligar resolve. Sem a declaração, nada mais importa: a
     * chave pode ter ficado ligada de uma versão que tinha o serviço.
     */
    internal fun widgetStatus(declared: Boolean, running: Boolean, switchedOn: Boolean): WidgetStatus = when {
        !declared -> WidgetStatus.BLOCKED
        running -> WidgetStatus.ON
        switchedOn -> WidgetStatus.STALLED
        else -> WidgetStatus.OFF
    }

    /**
     * Avisa na thread principal quando o estado pode ter mudado. O ouvinte do Android só fala do
     * estado geral da acessibilidade (não dispara se outro serviço estiver ligado), por isso o
     * próprio serviço também avisa, por [notifyServiceChanged]. Cancelar libera o ouvinte.
     */
    fun observe(context: Context, listener: () -> Unit): Subscription {
        val manager = context.applicationContext
            .getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        val observer = Runnable { listener() }
        val system = AccessibilityManager.AccessibilityStateChangeListener { observer.run() }
        observers += observer
        manager.addAccessibilityStateChangeListener(system)
        return Subscription {
            observers -= observer
            manager.removeAccessibilityStateChangeListener(system)
        }
    }

    /** Chamado pelo serviço, na thread principal, ao conectar e ao desconectar. */
    fun notifyServiceChanged() = observers.toList().forEach(Runnable::run)

    /** O manifesto é a única chave do bloqueio: declarar o serviço de novo devolve a função inteira. */
    private fun isDeclared(context: Context): Boolean = try {
        context.packageManager.getServiceInfo(component(context), 0)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    fun isEnabled(context: Context): Boolean {
        val manager = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        val target = component(context)
        return manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK).any {
            val info = it.resolveInfo.serviceInfo
            ComponentName(info.packageName, info.name) == target
        }
    }

    private fun isSwitchedOn(context: Context): Boolean {
        val target = component(context)
        return Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            .orEmpty()
            .split(':')
            .any { ComponentName.unflattenFromString(it) == target }
    }

    /** O Android 17 com Proteção Avançada barra serviços que não são ferramentas de acessibilidade. */
    fun isAdvancedProtectionOn(context: Context): Boolean =
        Build.VERSION.SDK_INT >= 36 && runCatching {
            context.getSystemService(AdvancedProtectionManager::class.java)?.isAdvancedProtectionEnabled == true
        }.onFailure { Log.w(LOG_TAG, "Falha ao consultar a Proteção Avançada", it) }.getOrDefault(false)

    fun openSystemSettings(context: Context) {
        // Extras não documentados do AOSP que destacam o serviço na lista; outros aparelhos os ignoram.
        val key = component(context).flattenToString()
        val highlight = ":settings:fragment_args_key"
        context.startActivity(
            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                .putExtra(highlight, key)
                .putExtra(":settings:show_fragment_args", Bundle().apply { putString(highlight, key) })
        )
    }

    /** Tela do app onde fica "Permitir configurações restritas" para instalações por APK. */
    fun openAppDetails(context: Context) {
        val details = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
        try {
            context.startActivity(details)
        } catch (error: ActivityNotFoundException) {
            context.startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }

    private fun component(context: Context) =
        ComponentName(context, FuelCalculatorAccessibilityService::class.java)
}
