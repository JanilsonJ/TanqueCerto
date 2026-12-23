package com.tanquecerto.app.ui.expenses

import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelPrices
import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.domain.NumberInput
import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.basicFuel
import com.tanquecerto.app.domain.history.AmountKind
import com.tanquecerto.app.domain.history.CashbackInput
import com.tanquecerto.app.domain.history.ComparedFuel
import com.tanquecerto.app.domain.history.OdometerInput
import com.tanquecerto.app.domain.history.Refuel
import com.tanquecerto.app.domain.history.RefuelAmount
import com.tanquecerto.app.domain.history.RefuelInput
import com.tanquecerto.app.domain.history.RefuelMath
import com.tanquecerto.app.ui.common.Formatters
import java.io.Serializable
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** O que está no formulário de abastecimento, como a pessoa escreveu. */
data class RefuelDraft(
    /** Definido ao abrir: salvar duas vezes grava o mesmo registro. */
    val id: String,
    val vehicleId: String?,
    val fuel: Fuel?,
    val price: String = "",
    val amountKind: AmountKind = AmountKind.TOTAL,
    val amount: String = "",
    val odometer: String = "",
    val fullTank: Boolean = false,
    val missedPrevious: Boolean = false,
    val atMillis: Long,
    /** O preço da outra opção por tipo, para trocar de combustível e voltar sem perder. */
    val otherPrices: Map<FuelType, String> = emptyMap(),
    /** Com qual gasolina o etanol é comparado. */
    val otherGasoline: Fuel = Fuel.REGULAR,
    val cashback: String = "",
    /** Os preços que vieram prontos, de onde sai o do combustível escolhido. */
    val known: FuelPrices = FuelPrices()
) : Serializable {

    /**
     * O preço e o cashback que vieram prontos acompanham a troca: senão, quem escolhe a gasolina
     * registraria o preço do etanol. O que a pessoa escreveu fica.
     */
    fun withFuel(chosen: Fuel?) = copy(
        fuel = chosen,
        price = if (price == knownText(fuel, known::get)) knownText(chosen, known::get) else price,
        cashback = if (cashback == knownText(fuel, known.cashback::get)) {
            knownText(chosen, known.cashback::get)
        } else {
            cashback
        }
    )

    private fun knownText(fuel: Fuel?, value: (Fuel) -> PricePerLiter?): String =
        fuel?.let(value)?.let(Formatters::priceValue).orEmpty()

    /** Vazio é o mesmo que não ter: apagar o que se digitou não conta como alteração. */
    fun withOtherPrice(type: FuelType, text: String) =
        copy(otherPrices = if (text.isBlank()) otherPrices - type else otherPrices + (type to text))

    fun moment(zone: ZoneId): LocalDateTime = Instant.ofEpochMilli(atMillis).atZone(zone).toLocalDateTime()

    fun withDate(date: LocalDate, zone: ZoneId) = at(date.atTime(moment(zone).toLocalTime()), zone)

    fun withTime(time: LocalTime, zone: ZoneId) = at(moment(zone).toLocalDate().atTime(time), zone)

    private fun at(moment: LocalDateTime, zone: ZoneId) = copy(atMillis = moment.atZone(zone).toInstant().toEpochMilli())
}

/** Os campos que podem estar errados, na ordem da tela. */
enum class RefuelField { CAR, FUEL, PRICE, AMOUNT, ODOMETER, MOMENT, OTHER_PRICE, CASHBACK }

enum class RefuelProblem {
    MISSING_CAR,
    MISSING_FUEL,
    MISSING_PRICE,
    PRICE_RANGE,
    MISSING_TOTAL,
    TOTAL_RANGE,
    MISSING_LITERS,
    LITERS_RANGE,

    /** O valor é possível, mas, com este preço, daria mais litros do que se abastece. */
    TOO_MANY_LITERS,
    ODOMETER_RANGE,
    IN_THE_FUTURE,
    OTHER_PRICE_RANGE,
    CASHBACK_FORMAT,
    CASHBACK_NOT_BELOW_PRICE
}

/** O campo "preço da outra opção". */
sealed interface OtherPriceField {
    /** O motor não tem outra opção, ou falta escolher o combustível. */
    data object Hidden : OtherPriceField

    /** Sem o consumo dos dois combustíveis não há como comparar. */
    data object NeedsConsumption : OtherPriceField

    data class Asks(val fuel: Fuel) : OtherPriceField
}

data class RefuelCheck(
    val problems: Map<RefuelField, RefuelProblem>,
    /** O informado e o calculado; nulo enquanto faltar preço ou quantidade. */
    val amount: RefuelAmount?,
    val other: OtherPriceField,
    /** Pronto para salvar; nulo enquanto houver problema. */
    val refuel: Refuel?
)

/** [cars] são os cadastrados e [inUse], o carro em uso. */
fun newRefuelDraft(
    id: String,
    prefill: RefuelPrefill,
    cars: List<Vehicle>,
    inUse: Vehicle?,
    nowMillis: Long
): RefuelDraft {
    val car = cars.firstOrNull { it.id == prefill.vehicleId } ?: inUse
    val prices = prefill.prices
    return RefuelDraft(
        id = id,
        vehicleId = car?.id,
        fuel = null,
        atMillis = nowMillis,
        // De todos os tipos: qual deles é "a outra opção" depende do combustível escolhido.
        otherPrices = FuelType.entries.mapNotNull { type ->
            prices.cheapest(type)?.let(prices::net)?.let { type to Formatters.priceValue(it) }
        }.toMap(),
        otherGasoline = gasolineOf(prices.cheapest(FuelType.GASOLINE)),
        known = prices
    ).withFuel(prefill.fuel?.takeIf { car == null || it in car.engine.fuels })
}

fun editRefuelDraft(refuel: Refuel): RefuelDraft {
    val kind = informedAmount(refuel)
    return RefuelDraft(
        id = refuel.id,
        vehicleId = refuel.vehicleId,
        fuel = refuel.fuel,
        price = Formatters.priceValue(refuel.price),
        amountKind = kind,
        amount = when (kind) {
            AmountKind.LITERS -> Formatters.litersValue(refuel.milliliters)
            AmountKind.TOTAL -> Formatters.centsValue(refuel.totalCents)
        },
        odometer = refuel.odometerKm?.toString().orEmpty(),
        fullTank = refuel.fullTank,
        missedPrevious = refuel.missedPrevious,
        atMillis = refuel.atMillis,
        otherPrices = refuel.compared?.let { mapOf(it.fuel.type to Formatters.priceValue(it.price)) }.orEmpty(),
        otherGasoline = gasolineOf(refuel.compared?.fuel),
        cashback = refuel.cashback?.let(Formatters::priceValue).orEmpty()
    )
}

/**
 * O registro não guarda qual dos dois a pessoa informou. Mostrar o que reproduz o outro sem sobra faz
 * com que salvar sem mexer nele não altere nem um mililitro.
 */
private fun informedAmount(refuel: Refuel): AmountKind =
    if (RefuelMath.milliliters(refuel.totalCents, refuel.price) == refuel.milliliters) {
        AmountKind.TOTAL
    } else {
        AmountKind.LITERS
    }

private fun gasolineOf(fuel: Fuel?): Fuel = fuel?.takeIf { it.type == FuelType.GASOLINE } ?: Fuel.REGULAR

/**
 * Os combustíveis que o formulário oferece: os do motor e, na edição, também o já registrado, porque
 * o motor pode ter sido corrigido depois.
 */
fun fuelOptions(draft: RefuelDraft, car: Vehicle?, original: Refuel?): List<Fuel> {
    val registered = original?.takeIf { it.vehicleId == draft.vehicleId }?.fuel
    val accepted = car?.engine?.fuels.orEmpty()
    return Fuel.entries.filter { it in accepted || it == registered }
}

/** Troca o carro e solta o combustível que não serve ao novo. */
fun RefuelDraft.withCar(car: Vehicle, original: Refuel?): RefuelDraft {
    val moved = copy(vehicleId = car.id)
    return if (fuel in fuelOptions(moved, car, original)) moved else moved.withFuel(null)
}

/** [car] é o de [draft], nulo se não existe mais; [original], o registro em edição. */
fun checkRefuel(draft: RefuelDraft, car: Vehicle?, original: Refuel?, nowMillis: Long): RefuelCheck {
    val price = NumberInput.parsePrice(draft.price)
    val amount = price?.let { RefuelInput.parseAmount(draft.amount, draft.amountKind, it) }
    val odometer = RefuelInput.parseOdometer(draft.odometer)
    val cashback = RefuelInput.parseCashback(draft.cashback, price)
    val other = otherPriceField(draft, car, original)
    val otherText = (other as? OtherPriceField.Asks)?.let { draft.otherPrices[it.fuel.type] }
    val otherPrice = otherText?.let(NumberInput::parsePrice)

    val problems = buildMap {
        fun report(field: RefuelField, problem: RefuelProblem?) {
            if (problem != null) put(field, problem)
        }
        if (car == null) report(RefuelField.CAR, RefuelProblem.MISSING_CAR)
        if (draft.fuel == null) report(RefuelField.FUEL, RefuelProblem.MISSING_FUEL)
        report(RefuelField.PRICE, priceProblem(draft.price, price))
        report(RefuelField.AMOUNT, amountProblem(draft, price))
        if (odometer is OdometerInput.Invalid) report(RefuelField.ODOMETER, RefuelProblem.ODOMETER_RANGE)
        if (draft.atMillis > nowMillis) report(RefuelField.MOMENT, RefuelProblem.IN_THE_FUTURE)
        if (otherText != null && otherPrice == null) {
            report(RefuelField.OTHER_PRICE, RefuelProblem.OTHER_PRICE_RANGE)
        }
        report(RefuelField.CASHBACK, cashbackProblem(draft.cashback, cashback))
    }
    val refuel = if (problems.isEmpty() && car != null && draft.fuel != null && price != null && amount != null) {
        Refuel(
            id = draft.id,
            vehicleId = car.id,
            atMillis = draft.atMillis,
            fuel = draft.fuel,
            price = price,
            cashback = (cashback as? CashbackInput.PerLiter)?.value,
            milliliters = amount.milliliters,
            totalCents = amount.totalCents,
            odometerKm = (odometer as? OdometerInput.Km)?.value,
            fullTank = draft.fullTank,
            missedPrevious = draft.missedPrevious,
            compared = compared(draft, car, original, other, otherPrice)
        )
    } else {
        null
    }
    return RefuelCheck(problems, amount, other, refuel)
}

private fun priceProblem(text: String, price: PricePerLiter?): RefuelProblem? = when {
    price != null -> null
    text.isBlank() -> RefuelProblem.MISSING_PRICE
    else -> RefuelProblem.PRICE_RANGE
}

/** Sem um preço válido, só o que foi digitado é conferido. */
private fun amountProblem(draft: RefuelDraft, price: PricePerLiter?): RefuelProblem? {
    val typed = when (draft.amountKind) {
        AmountKind.LITERS -> RefuelInput.parseMilliliters(draft.amount)
        AmountKind.TOTAL -> RefuelInput.parseTotalCents(draft.amount)
    }
    if (typed == null) {
        return when (draft.amountKind) {
            AmountKind.LITERS ->
                if (draft.amount.isBlank()) RefuelProblem.MISSING_LITERS else RefuelProblem.LITERS_RANGE
            AmountKind.TOTAL ->
                if (draft.amount.isBlank()) RefuelProblem.MISSING_TOTAL else RefuelProblem.TOTAL_RANGE
        }
    }
    val possible = price == null || RefuelInput.parseAmount(draft.amount, draft.amountKind, price) != null
    return if (possible) null else RefuelProblem.TOO_MANY_LITERS
}

private fun cashbackProblem(text: String, cashback: CashbackInput): RefuelProblem? = when (cashback) {
    CashbackInput.None, is CashbackInput.PerLiter -> null
    // Sem o preço, só o formato é conferido: se ele basta, o problema é o tamanho.
    CashbackInput.Invalid -> when (RefuelInput.parseCashback(text, price = null)) {
        CashbackInput.Invalid -> RefuelProblem.CASHBACK_FORMAT
        CashbackInput.None, is CashbackInput.PerLiter -> RefuelProblem.CASHBACK_NOT_BELOW_PRICE
    }
}

private fun otherPriceField(draft: RefuelDraft, car: Vehicle?, original: Refuel?): OtherPriceField {
    val fuel = draft.fuel ?: return OtherPriceField.Hidden
    // A comparação guardada vale mesmo que o cadastro do carro tenha mudado.
    storedComparison(draft, original)?.let { return OtherPriceField.Asks(it.fuel) }
    val type = car?.engine?.fuelTypes?.firstOrNull { it != fuel.type } ?: return OtherPriceField.Hidden
    return if (relativeYield(car, of = type, to = fuel.type) == null) {
        OtherPriceField.NeedsConsumption
    } else {
        OtherPriceField.Asks(if (type == FuelType.GASOLINE) draft.otherGasoline else type.basicFuel)
    }
}

private fun compared(
    draft: RefuelDraft,
    car: Vehicle,
    original: Refuel?,
    field: OtherPriceField,
    price: PricePerLiter?
): ComparedFuel? {
    if (field !is OtherPriceField.Asks || price == null || draft.fuel == null) return null
    // Corrigir o consumo do carro depois não reescreve a economia do passado.
    val savedOrCurrent = storedComparison(draft, original)?.relativeYield
        ?: relativeYield(car, of = field.fuel.type, to = draft.fuel.type)
        ?: return null
    return ComparedFuel(field.fuel, price, savedOrCurrent)
}

/** A outra opção já registrada, enquanto o carro e o tipo de combustível forem os mesmos. */
private fun storedComparison(draft: RefuelDraft, original: Refuel?): ComparedFuel? = original
    ?.takeIf { it.vehicleId == draft.vehicleId && it.fuel.type == draft.fuel?.type }
    ?.compared

/** Quanto [of] rende em relação a [to]; nulo sem os dois consumos, ou com um cadastro impossível. */
private fun relativeYield(car: Vehicle, of: FuelType, to: FuelType): Double? {
    val other = car.pumpKmPerLiter(of) ?: return null
    val refueled = car.pumpKmPerLiter(to) ?: return null
    return (other / refueled).takeIf { it in ComparedFuel.RELATIVE_YIELDS }
}
