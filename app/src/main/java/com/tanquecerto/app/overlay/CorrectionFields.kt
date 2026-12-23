package com.tanquecerto.app.overlay

import android.view.HapticFeedbackConstants
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import androidx.core.widget.doAfterTextChanged
import com.tanquecerto.app.R
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.NumberInput
import com.tanquecerto.app.ui.common.FieldView
import com.tanquecerto.app.ui.common.Formatters

// O texto, o erro e o foco dos campos vêm do [PriceForm]; aqui só se avisa o que a pessoa fez.

/** Um campo por combustível, criados dentro de [container]: a correção do cartão e a conferência de um print. */
internal class CorrectionFields(private val container: ViewGroup, private val send: (CardEvent) -> Unit) {
    private var columns: Map<Fuel, PriceColumn> = emptyMap()

    fun show(fuels: List<Fuel>, form: PriceForm, previous: PriceForm?) {
        // Recriar a cada desenho tiraria o foco do campo: só quando os combustíveis são outros.
        if (columns.keys.toList() != fuels) createColumns(fuels)
        columns.forEach { (fuel, column) -> column.field.bind(fuel, form) }
        val target = columns[form.focus] ?: columns.values.first()
        target.field.focusIfNeeded(form, previous)
    }

    private fun createColumns(fuels: List<Fuel>) {
        container.removeAllViews()
        columns = fuels.associateWith { fuel ->
            PriceColumn(container.context).also {
                it.setFuel(fuel)
                it.field.watch({ fuel }, send)
                it.field.editText.imeOptions = EditorInfo.IME_ACTION_NEXT or KEEP_CARD_VISIBLE
                container.addView(it, ViewGroup.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            }
        }
        columns.values.last().field.editText.submitOnDone(send)
    }
}

/** O campo do preço que falta. [fuel] é `null` fora desse estado. */
internal class MissingPriceField(
    private val field: FieldView,
    fuel: () -> Fuel?,
    send: (CardEvent) -> Unit
) {
    init {
        field.watch(fuel, send)
        field.editText.submitOnDone(send)
    }

    fun show(fuel: Fuel, form: PriceForm, previous: PriceForm?) {
        field.fuel = fuel
        field.bind(fuel, form)
        field.focusIfNeeded(form, previous)
    }
}

/** Deitado, o teclado em tela cheia esconderia o cartão. */
private const val KEEP_CARD_VISIBLE = EditorInfo.IME_FLAG_NO_EXTRACT_UI

private fun FieldView.watch(fuel: () -> Fuel?, send: (CardEvent) -> Unit) {
    editText.doAfterTextChanged { fuel()?.let { send(CardEvent.FieldChanged(it, text)) } }
    // O FieldView já usa o ouvinte de foco para destacar a caixa.
    val highlight = editText.onFocusChangeListener
    editText.setOnFocusChangeListener { view, focused ->
        highlight.onFocusChange(view, focused)
        fuel()?.let { send(if (focused) CardEvent.FieldFocused(it) else CardEvent.FieldLeft(it)) }
    }
}

private fun EditText.submitOnDone(send: (CardEvent) -> Unit) {
    imeOptions = EditorInfo.IME_ACTION_DONE or KEEP_CARD_VISIBLE
    setOnEditorActionListener { _, action, _ ->
        val done = action == EditorInfo.IME_ACTION_DONE
        if (done) send(CardEvent.PricesSubmitted)
        done
    }
}

/** O texto só é reposto quando difere, para o cursor não pular a cada tecla. */
private fun FieldView.bind(fuel: Fuel, form: PriceForm) {
    if (text != form.text(fuel)) text = form.text(fuel)
    val message = if (fuel in form.invalid) {
        context.getString(
            R.string.error_price_range,
            unbroken(Formatters.price(NumberInput.PRICE_RANGE.start)),
            unbroken(Formatters.price(NumberInput.PRICE_RANGE.endInclusive))
        )
    } else {
        null
    }
    if (error?.toString() != message) error = message
}

/** Na coluna estreita, "R$" não pode ficar numa linha e o valor na outra. */
private fun unbroken(money: String) = money.replace(' ', '\u00A0')

/** Foco ao abrir os campos e a cada envio recusado; nos demais redesenhos, fica onde está. */
private fun FieldView.focusIfNeeded(form: PriceForm, previous: PriceForm?) {
    val refused = previous != null && form.attempt > previous.attempt
    if (previous != null && !refused) return
    editText.requestFocus()
    editText.selectAll()
    if (refused) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
}
