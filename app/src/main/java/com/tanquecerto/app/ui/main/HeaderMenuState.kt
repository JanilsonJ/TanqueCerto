package com.tanquecerto.app.ui.main

import com.tanquecerto.app.WidgetStatus
import com.tanquecerto.app.data.backup.ExportState
import com.tanquecerto.app.domain.AppTheme
import kotlin.math.min

/** O que se escolhe no menu e leva a outro lugar. O tema muda ali mesmo. */
enum class HeaderMenuAction { TURN_WIDGET_ON, TURN_WIDGET_OFF, CHOOSE_APPS, EXPORT_BACKUP, OPEN_SETTINGS }

/** @param exporting já há uma exportação em curso, e outra não pode começar. */
data class HeaderMenuState(val widget: WidgetStatus, val theme: AppTheme, val exporting: Boolean)

fun headerMenuState(widget: WidgetStatus, theme: AppTheme, export: ExportState) = HeaderMenuState(
    widget = widget,
    theme = theme,
    exporting = when (export) {
        ExportState.Running -> true
        // O arquivo já foi gravado ou falhou; falta só a tela contar.
        ExportState.Idle, is ExportState.Finished -> false
    }
)

/** Onde o menu fica, em px, a partir do canto da área livre das barras do sistema. */
internal data class MenuPlacement(val left: Int, val top: Int, val width: Int)

/**
 * Logo abaixo do botão e alinhado à direita dele, sem passar das margens. Em tela estreita o menu
 * encolhe; o que não couber na altura rola.
 */
internal fun menuPlacement(
    areaWidth: Int,
    anchorRight: Int,
    anchorBottom: Int,
    menuWidth: Int,
    margin: Int,
    gap: Int
): MenuPlacement {
    val width = min(menuWidth, areaWidth - 2 * margin).coerceAtLeast(0)
    return MenuPlacement(
        left = (anchorRight - width).coerceAtMost(areaWidth - margin - width).coerceAtLeast(margin),
        top = (anchorBottom + gap).coerceAtLeast(margin),
        width = width
    )
}
