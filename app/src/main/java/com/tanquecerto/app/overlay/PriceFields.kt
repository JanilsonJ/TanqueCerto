package com.tanquecerto.app.overlay

import android.view.HapticFeedbackConstants
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import androidx.core.widget.doAfterTextChanged
import com.tanquecerto.app.R
import com.tanquecerto.app.databinding.WidgetCardBinding
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.NumberInput
import com.tanquecerto.app.ui.common.FieldView
import com.tanquecerto.app.ui.common.Formatters

/**
 * Os campos da correção e o do preço que falta. O texto, o erro e o foco vêm do [PriceForm]; aqui
 * só se avisa o que a pessoa fez.
 */
internal class PriceFields(
    binding: WidgetCardBinding,
    /** Combustível do campo que falta; `null` fora desse estado. */
    private val missingFuel: () -> Fuel?,
    private val send: (CardEvent) -> Unit
) {
    private val container = binding.widgetCorrection
    private var columns: Map<Fuel, PriceColumn> = emptyMap()
    private val missing = binding.widgetMissingField

    init {
        watch(missing, missingFuel)
        submitOnDone(missing.editText)
    }

    fun showCorrection(fuels: List<Fuel>, form: PriceForm, previous: PriceForm?) {
        // Recriar a cada desenho tiraria o foco do campo: só quando os combustíveis são outros.
        if (columns.keys.toList() != fuels) createColumns(fuels)
        columns.forEach { (fuel, column) -> bind(column.field, fuel, form) }
        val target = columns[form.focus] ?: columns.values.first()
        focusIfNeeded(target.field, form, previous)
    }

    private fun createColumns(fuels: List<Fuel>) {
        container.removeAllViews()
        columns = fuels.associateWith { fuel ->
            PriceColumn(container.context).also {
                it.setFuel(fuel)
                watch(it.field) { fuel }
                it.field.editText.imeOptions = EditorInfo.IME_ACTION_NEXT or KEEP_CARD_VISIBLE
                container.addView(it, ViewGroup.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            }
        }
        submitOnDone(columns.values.last().field.editText)
    }

    fun showMissing(fuel: Fuel, form: PriceForm, previous: PriceForm?) {
        missing.fuel = fuel
        bind(missing, fuel, form)
        focusIfNeeded(missing, form, previous)
    }

    private fun watch(field: FieldView, fuel: () -> Fuel?) {
        val edit = field.editText
        edit.doAfterTextChanged { fuel()?.let { send(CardEvent.FieldChanged(it, field.text)) } }
        // O FieldView já usa o ouvinte de foco para destacar a caixa.
        val highlight = edit.onFocusChangeListener
        edit.setOnFocusChangeListener { view, focused ->
            highlight.onFocusChange(view, focused)
            fuel()?.let { send(if (focused) CardEvent.FieldFocused(it) else CardEvent.FieldLeft(it)) }
        }
    }

    private fun submitOnDone(edit: EditText) {
        edit.imeOptions = EditorInfo.IME_ACTION_DONE or KEEP_CARD_VISIBLE
        edit.setOnEditorActionListener { _, action, _ ->
            val done = action == EditorInfo.IME_ACTION_DONE
            if (done) send(CardEvent.PricesSubmitted)
            done
        }
    }

    /** O texto só é reposto quando difere, para o cursor não pular a cada tecla. */
    private fun bind(field: FieldView, fuel: Fuel, form: PriceForm) {
        if (field.text != form.text(fuel)) field.text = form.text(fuel)
        val error = if (fuel in form.invalid) {
            field.context.getString(
                R.string.error_price_range,
                unbroken(Formatters.price(NumberInput.PRICE_RANGE.start)),
                unbroken(Formatters.price(NumberInput.PRICE_RANGE.endInclusive))
            )
        } else {
            null
        }
        if (field.error?.toString() != error) field.error = error
    }

    /** Na coluna estreita, "R$" não pode ficar numa linha e o valor na outra. */
    private fun unbroken(money: String) = money.replace(' ', '\u00A0')

    private companion object {
        /** Deitado, o teclado em tela cheia esconderia o cartão. */
        const val KEEP_CARD_VISIBLE = EditorInfo.IME_FLAG_NO_EXTRACT_UI
    }

    /** Foco ao abrir os campos e a cada envio recusado; nos demais redesenhos, fica onde está. */
    private fun focusIfNeeded(field: FieldView, form: PriceForm, previous: PriceForm?) {
        val refused = previous != null && form.attempt > previous.attempt
        if (previous != null && !refused) return
        field.editText.requestFocus()
        field.editText.selectAll()
        if (refused) field.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
    }
}
