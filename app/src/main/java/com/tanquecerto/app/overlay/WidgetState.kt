package com.tanquecerto.app.overlay

import com.tanquecerto.app.domain.Comparison
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelComparator
import com.tanquecerto.app.domain.FuelCost
import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.PriceQuote
import com.tanquecerto.app.domain.Vehicle

/** A linha extra do resultado. Só uma por vez. */
sealed interface Complement {
    data class Promo(val usingNormalPrice: Boolean) : Complement

    data object NoRegular : Complement

    data class PremiumSurcharge(val reaisPerLiter: Double) : Complement
}

data class PriceChoice(val fuel: Fuel, val options: List<PriceQuote>, val selected: Int)

/** O que o cartão mostra. Sem texto: quem escolhe as palavras é a view. */
sealed interface WidgetState {
    data class NoPrices(val readFailed: Boolean) : WidgetState

    data class SeveralPrices(val choices: List<PriceChoice>) : WidgetState

    data class MissingPrice(
        /** Combustível do campo oferecido. */
        val field: Fuel,
        val knownFuel: Fuel,
        val knownPrice: PricePerLiter,
        val knownWasTyped: Boolean,
        val form: PriceForm
    ) : WidgetState

    /** Sem carro: só a estimativa, nunca reais por km. */
    data class NoCar(val likely: FuelType, val ratio: Double, val promo: Complement.Promo?) : WidgetState

    data class MissingConsumption(val car: Vehicle, val missing: FuelType) : WidgetState

    data class Tie(
        val car: Vehicle,
        val ranking: List<FuelCost>,
        val differencePerTank: Double,
        val complement: Complement?
    ) : WidgetState

    data class Winner(
        val car: Vehicle,
        val ranking: List<FuelCost>,
        val savingsPerTank: Double,
        val complement: Complement?
    ) : WidgetState

    data class Correcting(val form: PriceForm) : WidgetState

    data class ChoosingCar(val cars: List<Vehicle>, val selectedId: String) : WidgetState
}

/** Só estes estados precisam da janela focável. */
val WidgetState.hasTextField: Boolean
    get() = this is WidgetState.Correcting || this is WidgetState.MissingPrice

/**
 * Decide o estado do cartão. O que a pessoa abriu (correção, lista de carros) vem antes; depois vale
 * a tabela de `docs/redesign/widget.md`, na ordem: sem preços, vários preços, preço faltando, sem
 * carro, carro sem consumo, empate e vencedor.
 *
 * @param premiumWarningTolerance `null` quando o aviso da aditivada está desligado.
 */
fun widgetState(
    session: CardSession,
    cars: List<Vehicle>,
    carInUse: Vehicle?,
    premiumWarningTolerance: Double?
): WidgetState {
    session.correction?.let { return WidgetState.Correcting(it) }
    if (session.choosingCar && carInUse != null) return WidgetState.ChoosingCar(cars, carInUse.id)

    val prices = session.prices
    if (prices.isEmpty) {
        return WidgetState.NoPrices(readFailed = session.reading == null && !session.hasTypedPrices)
    }
    if (session.asksWhichPrice) return severalPrices(session)

    fun complement(comparison: Comparison): Complement? {
        session.promo()?.let { return it }
        if (prices[Fuel.REGULAR] == null) return Complement.NoRegular
        val tolerance = premiumWarningTolerance ?: return null
        return FuelComparator.premiumSurcharge(prices, comparison, tolerance)
            ?.let(Complement::PremiumSurcharge)
    }

    return when (val comparison = FuelComparator.compare(prices, carInUse)) {
        Comparison.NoPrices -> error("Preços vazios já foram tratados")
        is Comparison.MissingPrice -> {
            val field = checkNotNull(session.missingField) { "Falta um tipo sem campo para ele" }
            // Entre as gasolinas, a comum é a citada.
            val known = Fuel.entries.first { prices[it] != null }
            WidgetState.MissingPrice(
                field = field,
                knownFuel = known,
                knownPrice = prices.byFuel.getValue(known),
                knownWasTyped = session.hasTypedPrices,
                form = session.missingForm
            )
        }
        is Comparison.Estimate -> WidgetState.NoCar(comparison.likely, comparison.ratio, session.promo())
        is Comparison.MissingConsumption ->
            WidgetState.MissingConsumption(checkNotNull(carInUse), comparison.missing)
        is Comparison.Tie -> WidgetState.Tie(
            checkNotNull(carInUse), comparison.ranking, comparison.differencePerTank, complement(comparison)
        )
        is Comparison.Winner -> WidgetState.Winner(
            checkNotNull(carInUse), comparison.ranking, comparison.savingsPerTank, complement(comparison)
        )
    }
}

private fun CardSession.promo() = if (hasPromo) Complement.Promo(usingNormalPrice) else null

private fun severalPrices(session: CardSession) = WidgetState.SeveralPrices(
    Fuel.entries.mapNotNull { fuel ->
        val options = session.options(fuel)
        if (options.isEmpty()) null else PriceChoice(fuel, options, session.chosenIndex(fuel))
    }
)
