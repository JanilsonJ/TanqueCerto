package com.tanquecerto.app.ui.garage

import android.content.Context
import android.util.AttributeSet
import android.widget.LinearLayout
import androidx.core.view.children
import com.tanquecerto.app.R

/**
 * A tabela de consumo: os filhos são todos [ConsumptionRowLayout], o cabeçalho primeiro. As colunas
 * têm a mesma largura em todas as linhas, ou nenhuma linha as usa.
 */
class ConsumptionTableLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : LinearLayout(context, attrs) {

    private val gap = ColumnNeed(
        preferred = resources.getDimensionPixelSize(R.dimen.garage_column_gap),
        minimum = resources.getDimensionPixelSize(R.dimen.garage_column_gap_min)
    )

    init {
        orientation = VERTICAL
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val rows = children.filterIsInstance<ConsumptionRowLayout>().toList()
        val available = MeasureSpec.getSize(widthMeasureSpec) - paddingLeft - paddingRight
        val registered = rows.mapNotNull { it.registeredNeed() }.widest()
        val columns = registered?.let { need ->
            consumptionColumns(
                available = available,
                main = requireNotNull(rows.map { it.mainNeed() }.widest()) { "Tabela sem o cabeçalho" },
                registered = need,
                measured = rows.mapNotNull { it.measuredNeed() }.widest(),
                gap = gap
            )
        }
        rows.forEach { it.arrange(columns, columns?.gap ?: gap.preferred) }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    private fun List<ColumnNeed>.widest(): ColumnNeed? =
        if (isEmpty()) null else ColumnNeed(maxOf { it.preferred }, maxOf { it.minimum })
}
