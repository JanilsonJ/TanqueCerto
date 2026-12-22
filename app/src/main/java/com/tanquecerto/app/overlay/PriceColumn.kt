package com.tanquecerto.app.overlay

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.widget.LinearLayout
import com.tanquecerto.app.R
import com.tanquecerto.app.databinding.WidgetPriceColumnBinding
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.ui.common.RequiredWidth
import com.tanquecerto.app.ui.common.fullName
import com.tanquecerto.app.ui.common.shortName

/** Letra e nome curto em cima do campo, para os três preços da correção caberem lado a lado. */
class PriceColumn @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : LinearLayout(context, attrs), RequiredWidth {

    private val binding: WidgetPriceColumnBinding

    val field get() = binding.widgetColumnField

    init {
        orientation = VERTICAL
        LayoutInflater.from(context).inflate(R.layout.widget_price_column, this)
        binding = WidgetPriceColumnBinding.bind(this)
    }

    fun setFuel(fuel: Fuel) {
        binding.widgetColumnLetter.fuel = fuel
        binding.widgetColumnLetter.compact()
        binding.widgetColumnName.setText(fuel.shortName)
        // O rótulo visível é curto; o leitor de tela diz o nome inteiro e o que o campo pede.
        binding.widgetColumnName.contentDescription =
            context.getString(R.string.widget_price_of, context.getString(fuel.fullName))
        binding.widgetColumnName.labelFor = field.editText.id
    }

    override fun requiredWidth(): Int {
        val unspecified = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        val header = getChildAt(0)
        header.measure(unspecified, unspecified)
        return maxOf(header.measuredWidth, field.requiredWidth())
    }
}
