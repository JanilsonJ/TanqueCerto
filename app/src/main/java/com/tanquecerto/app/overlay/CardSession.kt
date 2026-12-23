package com.tanquecerto.app.overlay

import com.tanquecerto.app.domain.EngineType
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelPrices
import com.tanquecerto.app.domain.NumberInput
import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.PriceQuote
import com.tanquecerto.app.domain.ReadingSource
import com.tanquecerto.app.domain.ScreenReading
import com.tanquecerto.app.domain.basicFuel
import com.tanquecerto.app.ui.common.Formatters
import java.io.Serializable

/**
 * O que está escrito em campos de preço. [attempt] conta os envios recusados, para a tela levar o
 * foco ao erro a cada um deles.
 */
data class PriceForm(
    val texts: Map<Fuel, String> = emptyMap(),
    val invalid: Set<Fuel> = emptySet(),
    /** `null` é o primeiro campo. */
    val focus: Fuel? = null,
    val attempt: Int = 0
) : Serializable {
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
    data class CorrectionStarted(val focus: Fuel? = null) : CardEvent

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
 *
 * Guarda os preços de todos os combustíveis da tela, mas só pergunta e só edita os do motor em uso.
 * O motor vem de fora a cada chamada porque o carro pode ser trocado com o cartão aberto.
 */
data class CardSession(
    /** `null` quando a tela não pôde ser lida. */
    val reading: ScreenReading?,
    private val picks: Map<Fuel, Int> = emptyMap(),
    /** Combustíveis em que a pessoa já disse qual dos preços vale. */
    private val confirmed: Set<Fuel> = emptySet(),
    val usingNormalPrice: Boolean = false,
    /** Preços corrigidos, digitados ou que faltavam, por cima da leitura. */
    private val typed: Map<Fuel, PricePerLiter> = emptyMap(),
    /** Combustíveis lidos que a pessoa apagou na correção. */
    private val removed: Set<Fuel> = emptySet(),
    val correction: PriceForm? = null,
    val missingForm: PriceForm = PriceForm(),
    val choosingCar: Boolean = false
) : Serializable {
    /**
     * As cotações possíveis de um combustível, na ordem da tela. Só contam como uma as iguais nos
     * dois preços: com o mesmo promocional e normais diferentes, são ofertas diferentes.
     */
    fun options(fuel: Fuel): List<PriceQuote> = reading?.quotes?.get(fuel).orEmpty().distinct()

    fun chosenIndex(fuel: Fuel): Int = picks[fuel] ?: 0

    private fun chosenQuotes(): Map<Fuel, PriceQuote> = Fuel.entries.mapNotNull { fuel ->
        options(fuel).getOrNull(chosenIndex(fuel))?.let { fuel to it }
    }.toMap()

    private fun isAmbiguous(fuel: Fuel): Boolean =
        options(fuel).size > 1 && fuel !in confirmed && fuel !in typed && fuel !in removed

    /** Há preços diferentes para o mesmo combustível do motor e a pessoa ainda não escolheu. */
    fun asksWhichPrice(engine: EngineType): Boolean = engine.fuels.any(::isAmbiguous)

    val prices: FuelPrices
        get() = FuelPrices(
            chosenQuotes().mapValues { (_, quote) ->
                if (usingNormalPrice) quote.regularPrice else quote.lowest
            } - removed + typed
        )

    /** Algum preço do motor que ainda vem da leitura tem promocional. */
    fun hasPromo(engine: EngineType): Boolean = chosenQuotes().any { (fuel, quote) ->
        fuel in engine.fuels && quote.promoPrice != null && fuel !in typed && fuel !in removed
    }

    /** A pessoa mexeu em algum preço. */
    val hasTypedPrices: Boolean get() = typed.isNotEmpty() || removed.isNotEmpty()

    /**
     * `null` enquanto não há o que guardar, inclusive antes da escolha entre vários preços. Os de
     * outros motores vão junto, para o próximo carro; menos os que ninguém escolheu, porque guardar
     * um deles seria adivinhar.
     */
    fun pricesToRemember(engine: EngineType): RememberedPrices? {
        if (asksWhichPrice(engine)) return null
        val known = FuelPrices(prices.byFuel.filterKeys { !isAmbiguous(it) })
        if (known.isEmpty) return null
        val source = if (hasTypedPrices) ReadingSource.TYPED else ReadingSource.SCREEN
        return RememberedPrices(known, source)
    }

    /**
     * O que entra na média do app: só o que estava na tela e não deixa dúvida. O que a pessoa digitou
     * pode ser de outro posto.
     */
    fun pricesFromScreen(engine: EngineType): Map<Fuel, PricePerLiter> =
        pricesToRemember(engine)?.prices?.byFuel.orEmpty() - typed.keys

    /** O voltar do sistema desfaz um passo dentro do cartão; sem isso, fecha o cartão. */
    val canGoBack: Boolean get() = correction != null || choosingCar

    /** O campo oferecido quando falta o preço de um tipo que o motor usa; `null` quando há todos. */
    fun missingField(engine: EngineType): Fuel? {
        val known = prices.byFuel.keys.map { it.type }.toSet()
        return engine.fuelTypes.firstOrNull { it !in known }?.basicFuel
    }

    fun reduce(event: CardEvent, engine: EngineType): CardSession = when (event) {
        is CardEvent.PriceOptionChosen -> copy(picks = picks + (event.fuel to event.index))
        CardEvent.PriceOptionsConfirmed -> copy(confirmed = confirmed + engine.fuels)
        CardEvent.PromoToggled -> copy(usingNormalPrice = !usingNormalPrice)
        is CardEvent.CorrectionStarted -> copy(correction = correctionFor(event.focus, engine))
        is CardEvent.FieldFocused -> editForm { it.copy(focus = event.fuel) }
        is CardEvent.FieldLeft -> editForm { form ->
            if (isWrong(form.text(event.fuel))) form.copy(invalid = form.invalid + event.fuel) else form
        }
        is CardEvent.FieldChanged -> editForm { form -> changed(form, event.fuel, event.text) }
        CardEvent.PricesSubmitted ->
            if (correction != null) applyCorrection(correction, engine) else addMissing(engine)
        CardEvent.CarPickerOpened -> copy(choosingCar = true)
        CardEvent.Back -> if (correction != null) copy(correction = null) else copy(choosingCar = false)
    }

    private fun correctionFor(focus: Fuel?, engine: EngineType): PriceForm {
        val current = prices
        val texts = engine.fuels.mapNotNull { fuel ->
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

    private fun applyCorrection(form: PriceForm, engine: EngineType): CardSession {
        val invalid = engine.fuels.filter { isWrong(form.text(it)) }
        if (invalid.isNotEmpty()) return copy(correction = form.refused(invalid))
        // Só os campos do motor estão na tela: o preço dos outros combustíveis não é apagado.
        val entered = engine.fuels.associateWith { NumberInput.parsePrice(form.text(it)) }
        // Só o que mudou passa a ser digitado; o resto continua lido, com o promocional que tiver.
        val changed = entered.filter { (fuel, price) -> price != prices[fuel] }
        if (changed.isEmpty()) return copy(correction = null)
        val written = changed.mapNotNull { (fuel, price) -> price?.let { fuel to it } }.toMap()
        return copy(
            typed = typed - changed.keys + written,
            removed = removed - changed.keys + (changed.keys - written.keys),
            // Quem corrigiu viu todos os campos: não há mais o que perguntar.
            confirmed = confirmed + engine.fuels,
            correction = null,
            missingForm = PriceForm()
        )
    }

    private fun addMissing(engine: EngineType): CardSession {
        val fuel = missingField(engine) ?: return this
        val price = NumberInput.parsePrice(missingForm.text(fuel))
            ?: return copy(missingForm = missingForm.refused(listOf(fuel)))
        return copy(typed = typed + (fuel to price), removed = removed - fuel, missingForm = PriceForm())
    }

    private fun PriceForm.refused(fuels: List<Fuel>) =
        copy(invalid = fuels.toSet(), focus = fuels.first(), attempt = attempt + 1)

    private fun isWrong(text: String) = text.isNotBlank() && NumberInput.parsePrice(text) == null
}
