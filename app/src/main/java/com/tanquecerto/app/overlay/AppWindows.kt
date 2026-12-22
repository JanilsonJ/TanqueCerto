package com.tanquecerto.app.overlay

import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo

/**
 * Traduz as janelas do Android para [WindowSnapshot]. Nada aqui pede conteúdo de janela nenhuma,
 * exceto [rootOf], usado só depois de um toque.
 */
internal class AppWindows {
    private val packages = WindowPackages()

    /** Guarda de que app é a janela do evento. Devolve `true` se isso era novidade. */
    fun learn(event: AccessibilityEvent): Boolean = packages.learn(
        event.windowId,
        event.packageName?.toString(),
        authoritative = event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
    )

    fun snapshot(windows: List<AccessibilityWindowInfo>): List<WindowSnapshot> = windows.map { window ->
        if (window.type != AccessibilityWindowInfo.TYPE_APPLICATION) {
            WindowSnapshot(WindowKind.OTHER, packageName = null)
        } else {
            WindowSnapshot(
                kind = WindowKind.APPLICATION,
                packageName = packages[window.id],
                focused = window.isFocused,
                layer = window.layer,
                pictureInPicture = window.isInPictureInPictureMode
            )
        }
    }

    /** A raiz da janela de [appPackage], para a leitura depois de um toque. */
    fun rootOf(windows: List<AccessibilityWindowInfo>, appPackage: String): AccessibilityNodeInfo? =
        windows.asSequence()
            .filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION && packages[it.id] == appPackage }
            .mapNotNull { it.root }
            .firstOrNull { it.packageName?.toString() == appPackage }
}
