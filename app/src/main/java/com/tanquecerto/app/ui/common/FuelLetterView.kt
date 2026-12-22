package com.tanquecerto.app.ui.common

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.text.SpannableString
import android.text.Spanned
import android.text.style.RelativeSizeSpan
import android.util.AttributeSet
import android.view.Gravity
import androidx.appcompat.widget.AppCompatTextView
import androidx.core.content.ContextCompat
import androidx.core.content.withStyledAttributes
import androidx.core.widget.TextViewCompat
import com.tanquecerto.app.R
import com.tanquecerto.app.domain.Fuel

/**
 * Quadrado com a letra (ou a marca curta, "S10") e a cor do combustível. Lido como o nome completo;
 * ao lado do nome, marcar como `importantForAccessibility="no"`. Atributo: `app:fuel`. Cresce com a
 * fonte.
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
        val (letter, color) = when (fuel) {
            Fuel.ETHANOL -> R.string.ds_fuel_letter_ethanol to R.color.fuel_ethanol
            Fuel.REGULAR -> R.string.ds_fuel_letter_regular to R.color.fuel_regular
            Fuel.PREMIUM -> R.string.ds_fuel_letter_premium to R.color.fuel_premium
            Fuel.DIESEL -> R.string.ds_fuel_letter_diesel to R.color.fuel_diesel
            Fuel.DIESEL_S10 -> R.string.ds_fuel_letter_diesel_s10 to R.color.fuel_diesel_s10
        }
        val mark = context.getString(letter)
        text = if (mark.length == 1) mark else SpannableString(mark).apply {
            // Três caracteres no tamanho de um fariam o quadrado crescer e sair do alinhamento.
            setSpan(RelativeSizeSpan(MARK_SCALE), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        contentDescription = context.getString(fuel.fullName)
        // Cor fixa nos dois temas, por isso vem do recurso e não de um atributo.
        shape.setColor(ContextCompat.getColor(context, color))
    }

    private companion object {
        const val CORNER_FRACTION = 0.28f
        const val MARK_SCALE = 0.65f
    }
}
