package com.tanquecerto.app.ui.garage

/** A largura que algo quer e a menor que aceita. */
data class ColumnNeed(val preferred: Int, val minimum: Int)

/**
 * As larguras das colunas de valores e o vão entre as colunas; o combustível fica com o resto.
 * [measured] é zero sem a coluna.
 */
data class ConsumptionColumns(val registered: Int, val measured: Int, val gap: Int)

/**
 * Cede primeiro o vão, para o título continuar em uma linha; depois o título; por último os valores
 * quebram entre palavras. Nulo quando não cabem lado a lado, e cada valor desce para a própria linha.
 */
fun consumptionColumns(
    available: Int,
    main: ColumnNeed,
    registered: ColumnNeed,
    measured: ColumnNeed?,
    gap: ColumnNeed
): ConsumptionColumns? {
    val count = if (measured == null) 1 else 2
    fun fitting(mainWidth: Int, registeredWidth: Int, measuredWidth: Int, gapWidth: Int): ConsumptionColumns? =
        ConsumptionColumns(registeredWidth, measuredWidth, gapWidth)
            .takeIf { mainWidth + registeredWidth + measuredWidth + count * gapWidth <= available }
    val values = registered.preferred
    val measuredValues = measured?.preferred ?: 0
    return fitting(main.preferred, values, measuredValues, gap.preferred)
        ?: fitting(main.preferred, values, measuredValues, gap.minimum)
        ?: fitting(main.minimum, values, measuredValues, gap.preferred)
        ?: fitting(main.minimum, registered.minimum, measured?.minimum ?: 0, gap.minimum)
}
