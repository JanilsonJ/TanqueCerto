package com.tanquecerto.app.overlay

import com.tanquecerto.app.data.ReadingSource
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelPrices
import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.domain.NumberInput
import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.PriceQuote
import com.tanquecerto.app.domain.ScreenReading
import com.tanquecerto.app.ui.common.Formatters

/**
 * O que está escrito em campos de preço. [attempt] conta os envios recusados, para a tela levar o
 * foco ao erro a cada um deles.
 */
data class PriceForm(
    val texts: Map<Fuel, String> = emptyMap(),
    val invalid: Set<Fuel> = emptySet(),
    val focus: Fuel = Fuel.ETHANOL,
    val attempt: Int = 0
) {
    fun text(fuel: Fuel): String = texts[fuel].orEmpty()
}

/** Os preços que devem virar a última leitura. */
data class RememberedPrices(val prices: FuelPrices, val source: ReadingSource)

/** O que a pessoa faz no cartão e só muda o próprio cartão. */
sealed interface CardEvent {
    /** [index] na lista de opções daquele combustível, com vários preços na tela. */
    data class PriceOptionChosen(val fuel: Fuel, val index: Int) : CardEvent

    data object PriceOptionsConfirmed : CardEvent

    /** "Usar o normal" e "Usar o promocional". */
    data object PromoToggled : CardEvent

    /** O lápis, "Digitar" (ambos no primeiro campo) ou o toque em um combustível. */
    data class CorrectionStarted(val focus: Fuel = Fuel.ETHANOL) : CardEvent

    data class FieldFocused(val fuel: Fuel) : CardEvent

    data class FieldLeft(val fuel: Fuel) : CardEvent

    data class FieldChanged(val fuel: Fuel, val text: String) : CardEvent

    /** "Comparar" da correção e do preço que falta. */
    data object PricesSubmitted : CardEvent

    data object CarPickerOpened : CardEvent

    /** Fecha a correção ou a lista de carros, sem aplicar nada. */
    data object Back : CardEvent
}

/**
 * Uma leitura e tudo que a pessoa escolheu depois dela. Ler de novo é criar outra sessão, o que
 * descarta correção e escolhas. Imutável: cada toque passa por [reduce].
 */
data class CardSession(
    /** `null` quando a tela não pôde ser lida. */
    val reading: ScreenReading?,
    private val picks: Map<Fuel, Int> = emptyMap(),
    private val picksConfirmed: Boolean = false,
    val usingNormalPrice: Boolean = false,
    /** Preços corrigidos, digitados ou que faltavam, por cima da leitura. */
    private val typed: Map<Fuel, PricePerLiter> = emptyMap(),
    /** Combustíveis lidos que a pessoa apagou na correção. */
    private val removed: Set<Fuel> = emptySet(),
    val correction: PriceForm? = null,
    val missingForm: PriceForm = PriceForm(),
    val choosingCar: Boolean = false
) {
    /**
     * As cotações possíveis de um combustível, na ordem da tela. Só contam como uma as iguais nos
     * dois preços: com o mesmo promocional e normais diferentes, são ofertas diferentes.
     */
    fun options(fuel: Fuel): List<PriceQuote> = reading?.quotes?.get(fuel).orEmpty().distinct()

    fun chosenIndex(fuel: Fuel): Int = picks[fuel] ?: 0

    private fun chosenQuotes(): Map<Fuel, PriceQuote> = Fuel.entries.mapNotNull { fuel ->
        options(fuel).getOrNull(chosenIndex(fuel))?.let { fuel to it }
    }.toMap()

    /** Há preços diferentes para o mesmo combustível e a pessoa ainda não escolheu. */
    val asksWhichPrice: Boolean
        get() = !hasTypedPrices && !picksConfirmed && Fuel.entries.any { options(it).size > 1 }

    val prices: FuelPrices
        get() = FuelPrices(
            chosenQuotes().mapValues { (_, quote) ->
                if (usingNormalPrice) quote.regularPrice else quote.lowest
            } - removed + typed
        )

    /** Algum preço que ainda vem da leitura tem promocional. */
    val hasPromo: Boolean
        get() = chosenQuotes().any { (fuel, quote) ->
            quote.promoPrice != null && fuel !in typed && fuel !in removed
        }

    /** A pessoa mexeu em algum preço. */
    val hasTypedPrices: Boolean get() = typed.isNotEmpty() || removed.isNotEmpty()

    /** `null` enquanto não há o que guardar, inclusive antes da escolha entre vários preços. */
    val pricesToRemember: RememberedPrices?
        get() {
            val current = prices
            if (current.isEmpty || asksWhichPrice) return null
            val source = if (hasTypedPrices) ReadingSource.TYPED else ReadingSource.SCREEN
            return RememberedPrices(current, source)
        }

    /** O voltar do sistema desfaz um passo dentro do cartão; sem isso, fecha o cartão. */
    val canGoBack: Boolean get() = correction != null || choosingCar

    /** O campo oferecido quando falta um dos dois tipos; `null` quando há os dois ou nenhum. */
    val missingField: Fuel?
        get() {
            val types = prices.byFuel.keys.map { it.type }.toSet()
            return when {
                types.size != 1 -> null
                FuelType.ETHANOL !in types -> Fuel.ETHANOL
                else -> Fuel.REGULAR
            }
        }

    fun reduce(event: CardEvent): CardSession = when (event) {
        is CardEvent.PriceOptionChosen -> copy(picks = picks + (event.fuel to event.index))
        CardEvent.PriceOptionsConfirmed -> copy(picksConfirmed = true)
        CardEvent.PromoToggled -> copy(usingNormalPrice = !usingNormalPrice)
        is CardEvent.CorrectionStarted -> copy(correction = correctionFor(event.focus))
        is CardEvent.FieldFocused -> editForm { it.copy(focus = event.fuel) }
        is CardEvent.FieldLeft -> editForm { form ->
            if (isWrong(form.text(event.fuel))) form.copy(invalid = form.invalid + event.fuel) else form
        }
        is CardEvent.FieldChanged -> editForm { form -> changed(form, event.fuel, event.text) }
        CardEvent.PricesSubmitted -> if (correction != null) applyCorrection(correction) else addMissing()
        CardEvent.CarPickerOpened -> copy(choosingCar = true)
        CardEvent.Back -> if (correction != null) copy(correction = null) else copy(choosingCar = false)
    }

    private fun correctionFor(focus: Fuel): PriceForm {
        val current = prices
        val texts = Fuel.entries.mapNotNull { fuel ->
            current[fuel]?.let { fuel to Formatters.priceValue(it) }
        }.toMap()
        return PriceForm(texts, focus = focus)
    }

    private fun editForm(change: (PriceForm) -> PriceForm): CardSession =
        if (correction != null) copy(correction = change(correction)) else copy(missingForm = change(missingForm))

    /** Depois do primeiro erro, ele some assim que o campo fica certo. */
    private fun changed(form: PriceForm, fuel: Fuel, text: String): PriceForm {
        // Na correção, campo vazio é um combustível que o posto não tem; no que falta, não.
        val fixed = NumberInput.parsePrice(text) != null || (correction != null && text.isBlank())
        return form.copy(
            texts = form.texts + (fuel to text),
            invalid = if (fixed) form.invalid - fuel else form.invalid
        )
    }

    private fun applyCorrection(form: PriceForm): CardSession {
        val invalid = Fuel.entries.filter { isWrong(form.text(it)) }
        if (invalid.isNotEmpty()) return copy(correction = form.refused(invalid))
        val entered = Fuel.entries.associateWith { NumberInput.parsePrice(form.text(it)) }
        // Só o que mudou passa a ser digitado; o resto continua lido, com o promocional que tiver.
        val changed = entered.filter { (fuel, price) -> price != prices[fuel] }
        if (changed.isEmpty()) return copy(correction = null)
        val written = changed.mapNotNull { (fuel, price) -> price?.let { fuel to it } }.toMap()
        return copy(
            typed = typed - changed.keys + written,
            removed = removed - changed.keys + (changed.keys - written.keys),
            correction = null,
            missingForm = PriceForm()
        )
    }

    private fun addMissing(): CardSession {
        val fuel = missingField ?: return this
        val price = NumberInput.parsePrice(missingForm.text(fuel))
            ?: return copy(missingForm = missingForm.refused(listOf(fuel)))
        return copy(typed = typed + (fuel to price), removed = removed - fuel, missingForm = PriceForm())
    }

    private fun PriceForm.refused(fuels: List<Fuel>) =
        copy(invalid = fuels.toSet(), focus = fuels.first(), attempt = attempt + 1)

    private fun isWrong(text: String) = text.isNotBlank() && NumberInput.parsePrice(text) == null
}
