package com.tanquecerto.app.overlay

import com.tanquecerto.app.domain.Comparison
import com.tanquecerto.app.domain.EngineType
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelComparator
import com.tanquecerto.app.domain.FuelCost
import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.PriceQuote
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.engineOrFlex
import com.tanquecerto.app.domain.history.PriceAssessment
import com.tanquecerto.app.domain.history.PriceHistory
import com.tanquecerto.app.domain.history.PriceReading
import java.time.ZoneId

/** A linha extra do resultado. Só uma por vez. */
sealed interface Complement {
    data class Promo(val usingNormalPrice: Boolean) : Complement

    data object NoRegular : Complement

    data class PremiumSurcharge(val reaisPerLiter: Double) : Complement
}

data class PriceChoice(val fuel: Fuel, val options: List<PriceQuote>, val selected: Int)

/** O preço que já se tem quando falta o do outro tipo. */
data class KnownPrice(val fuel: Fuel, val price: PricePerLiter, val typed: Boolean)

/** O que o cartão mostra. Sem texto: quem escolhe as palavras é a view. */
sealed interface WidgetState {
    data class NoPrices(val readFailed: Boolean) : WidgetState

    data class SeveralPrices(val choices: List<PriceChoice>) : WidgetState

    data class MissingPrice(
        /** Combustível do campo oferecido. */
        val field: Fuel,
        /** `null` quando nenhum preço lido serve ao motor. */
        val known: KnownPrice?,
        val car: Vehicle?,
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
        val complement: Complement?,
        /** Como está o preço do vencedor; `null` sem leituras que bastem. */
        val level: PriceAssessment.Known? = null
    ) : WidgetState

    /** Motor de um tipo só: quanto custa rodar com cada preço, sem vencedor. */
    data class SingleFuel(
        val car: Vehicle,
        val ranking: List<FuelCost>,
        val complement: Complement?,
        /** Como está o preço do primeiro; `null` sem leituras que bastem. */
        val level: PriceAssessment.Known? = null
    ) : WidgetState

    /** [fuels] são os campos, na ordem da tela: os combustíveis do motor em uso. */
    data class Correcting(val fuels: List<Fuel>, val form: PriceForm) : WidgetState

    data class ChoosingCar(val cars: List<Vehicle>, val selectedId: String) : WidgetState
}

/** Com preços só de outros combustíveis, o cartão diz qual é o carro e deixa trocar. */
val WidgetState.MissingPrice.offersCarSwitch: Boolean get() = known == null && car != null

/** De que app e de quando são os preços do cartão, e o que já foi lido no mesmo app. */
data class ReadingRecord(
    val appPackage: String,
    val readAtMillis: Long,
    val history: List<PriceReading>,
    val zone: ZoneId
)

/** Só estes estados precisam da janela focável. */
val WidgetState.hasTextField: Boolean
    get() = this is WidgetState.Correcting || this is WidgetState.MissingPrice

/**
 * Decide o estado do cartão. O que a pessoa abriu (correção, lista de carros) vem antes; depois vale
 * a tabela de `docs/overlay-maintenance.md`, na ordem: sem preços, vários preços, preço faltando, sem
 * carro, carro sem consumo, motor de um tipo só, empate e vencedor.
 *
 * @param premiumWarningTolerance `null` quando o aviso da aditivada está desligado.
 * @param record `null` enquanto o histórico não chega: o resultado não espera por ele.
 */
fun widgetState(
    session: CardSession,
    cars: List<Vehicle>,
    carInUse: Vehicle?,
    premiumWarningTolerance: Double?,
    record: ReadingRecord? = null
): WidgetState {
    val engine = carInUse.engineOrFlex
    session.correction?.let { return WidgetState.Correcting(engine.fuels, it) }
    if (session.choosingCar && carInUse != null) return WidgetState.ChoosingCar(cars, carInUse.id)

    val prices = session.prices
    if (prices.isEmpty) {
        return WidgetState.NoPrices(readFailed = session.reading == null && !session.hasTypedPrices)
    }
    if (session.asksWhichPrice(engine)) return severalPrices(session, engine)
    val promo = if (session.hasPromo(engine)) Complement.Promo(session.usingNormalPrice) else null

    fun complement(comparison: Comparison): Complement? {
        if (promo != null) return promo
        // "Comparado com a aditivada" só faz sentido onde há comparação com o etanol.
        if (comparison !is Comparison.SingleFuel && prices[Fuel.REGULAR] == null) return Complement.NoRegular
        val tolerance = premiumWarningTolerance ?: return null
        return FuelComparator.premiumSurcharge(prices, comparison, tolerance)
            ?.let(Complement::PremiumSurcharge)
    }

    fun level(best: FuelCost): PriceAssessment.Known? {
        if (record == null) return null
        val price = session.pricesFromScreen(engine)[best.fuel] ?: return null
        val current = PriceReading(record.appPackage, best.fuel, price, record.readAtMillis)
        return when (val assessment = PriceHistory.assess(current, record.history, record.zone)) {
            is PriceAssessment.Known -> assessment
            is PriceAssessment.NotEnoughData -> null
        }
    }

    return when (val comparison = FuelComparator.compare(prices, carInUse)) {
        Comparison.NoPrices -> error("Preços vazios já foram tratados")
        is Comparison.MissingPrice -> WidgetState.MissingPrice(
            field = checkNotNull(session.missingField(engine)) { "Falta um tipo sem campo para ele" },
            // Entre as gasolinas, a comum é a citada.
            known = engine.fuels.firstNotNullOfOrNull { fuel ->
                prices[fuel]?.let { KnownPrice(fuel, it, session.hasTypedPrices) }
            },
            car = carInUse,
            form = session.missingForm
        )
        is Comparison.Estimate -> WidgetState.NoCar(comparison.likely, comparison.ratio, promo)
        is Comparison.MissingConsumption ->
            WidgetState.MissingConsumption(checkNotNull(carInUse), comparison.missing)
        is Comparison.Tie -> WidgetState.Tie(
            checkNotNull(carInUse), comparison.ranking, comparison.differencePerTank, complement(comparison)
        )
        is Comparison.SingleFuel -> WidgetState.SingleFuel(
            checkNotNull(carInUse), comparison.ranking, complement(comparison), level(comparison.ranking.first())
        )
        is Comparison.Winner -> WidgetState.Winner(
            checkNotNull(carInUse),
            comparison.ranking,
            comparison.savingsPerTank,
            complement(comparison),
            level(comparison.ranking.first())
        )
    }
}

private fun severalPrices(session: CardSession, engine: EngineType) = WidgetState.SeveralPrices(
    engine.fuels.mapNotNull { fuel ->
        val options = session.options(fuel)
        if (options.isEmpty()) null else PriceChoice(fuel, options, session.chosenIndex(fuel))
    }
)
