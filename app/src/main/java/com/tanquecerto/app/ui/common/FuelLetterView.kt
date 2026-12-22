package com.tanquecerto.app.ui.common

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import android.view.Gravity
import androidx.appcompat.widget.AppCompatTextView
import androidx.core.content.ContextCompat
import androidx.core.content.withStyledAttributes
import androidx.core.widget.TextViewCompat
import com.tanquecerto.app.R
import com.tanquecerto.app.domain.Fuel

/**
 * Quadrado com a letra e a cor do combustível. Lido como o nome completo; ao lado do nome, marcar
 * como `importantForAccessibility="no"`. Atributo: `app:fuel`. Cresce com a fonte.
 */
class FuelLetterView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : AppCompatTextView(context, attrs) {

    private val shape = GradientDrawable()

    var fuel: Fuel = Fuel.ETHANOL
        set(value) {
            field = value
            render()
        }

    init {
        gravity = Gravity.CENTER
        includeFontPadding = false
        TextViewCompat.setTextAppearance(this, R.style.TextAppearance_TanqueCerto_FuelLetter)
        val size = resources.getDimensionPixelSize(R.dimen.ds_fuel_letter_size)
        minWidth = size
        minHeight = size
        val padding = resources.getDimensionPixelSize(R.dimen.ds_fuel_letter_padding)
        setPadding(padding, padding, padding, padding)
        background = shape
        context.withStyledAttributes(attrs, R.styleable.FuelLetterView) {
            fuel = Fuel.entries[getInt(R.styleable.FuelLetterView_fuel, fuel.ordinal)]
        }
        render()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        val side = maxOf(measuredWidth, measuredHeight)
        // Medir de novo, e não só esticar: é nesta passagem que o texto é centralizado.
        val exact = MeasureSpec.makeMeasureSpec(side, MeasureSpec.EXACTLY)
        super.onMeasure(exact, exact)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        shape.cornerRadius = h * CORNER_FRACTION
    }

    private fun render() {
        val (letter, name, color) = when (fuel) {
            Fuel.ETHANOL -> Triple(R.string.ds_fuel_letter_ethanol, R.string.fuel_ethanol, R.color.fuel_ethanol)
            Fuel.REGULAR -> Triple(R.string.ds_fuel_letter_regular, R.string.fuel_regular, R.color.fuel_regular)
            Fuel.PREMIUM -> Triple(R.string.ds_fuel_letter_premium, R.string.fuel_premium, R.color.fuel_premium)
        }
        setText(letter)
        contentDescription = context.getString(name)
        // Cor fixa nos dois temas, por isso vem do recurso e não de um atributo.
        shape.setColor(ContextCompat.getColor(context, color))
    }

    private companion object {
        const val CORNER_FRACTION = 0.28f
    }
}
