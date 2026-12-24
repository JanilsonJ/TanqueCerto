package com.tanquecerto.app.ui.expenses

import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.history.MonthlySummary
import com.tanquecerto.app.domain.history.Refuel
import com.tanquecerto.app.domain.history.RefuelSavings
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

/** O que a aba Gastos mostra depois de ler o histórico. */
sealed interface ExpensesState {
    /** Nenhum abastecimento registrado. Sem carro, o primeiro passo é cadastrar um. */
    data class Empty(val hasCar: Boolean) : ExpensesState

    data class Month(
        /** `null` com registros de um carro só: não há o que filtrar. */
        val filter: CarFilter?,
        val summary: MonthlySummary,
        /** O mês em curso ainda vai crescer. */
        val isCurrent: Boolean,
        /** `null` sem registro no mês anterior. */
        val change: MonthChange?,
        /** O total líquido por litro, para bater com o que está no cartão. */
        val averagePriceCents: Long,
        val savings: MonthSavings,
        val chart: MonthChart,
        /** Vazia quando não há o que dividir. */
        val fuels: List<FuelShare>
    ) : ExpensesState
}

/** Os carros com abastecimento, na ordem da garagem; depois, os que não estão mais nela. */
data class CarFilter(val cars: List<FilterCar>, val selectedId: String?)

/** [name] é nulo quando o carro não está mais na garagem. */
data class FilterCar(val id: String, val name: String?)

/** A comparação com o mês anterior. */
sealed interface MonthChange {
    val previous: YearMonth

    /** Com o mês em curso, só em quanto o anterior fechou: a diferença ainda vai mudar. */
    data class PreviousTotal(override val previous: YearMonth, val netCents: Long) : MonthChange

    /** Entre dois meses fechados; positiva quando o mês saiu mais caro. */
    data class Difference(override val previous: YearMonth, val cents: Long) : MonthChange
}

sealed interface MonthSavings {
    /** Nenhum abastecimento do mês tinha outra opção a comparar. */
    data object NotApplicable : MonthSavings

    /** Havia outra opção, mas o preço dela não foi informado em nenhum. */
    data object Unknown : MonthSavings

    data class Known(val savings: RefuelSavings) : MonthSavings
}

data class ExpensesInput(
    /** De todos os carros, em qualquer ordem. */
    val refuels: List<Refuel>,
    val cars: List<Vehicle>,
    /** O carro filtrado; `null` mostra todos. */
    val carId: String?,
    /** O mês escolhido; `null` abre no mais recente com registro. */
    val month: YearMonth?,
    val nowMillis: Long,
    val zone: ZoneId
)

fun expensesState(input: ExpensesInput): ExpensesState {
    if (input.refuels.isEmpty()) return ExpensesState.Empty(input.cars.isNotEmpty())
    val withRefuels = carsWithRefuels(input.refuels, input.cars)
    // O carro filtrado pode ter perdido o último registro ou saído da garagem.
    val carId = input.carId?.takeIf { wanted -> withRefuels.any { it.id == wanted } }
    val months = MonthlySummary.byMonth(input.refuels, input.zone, carId)
    val summary = closest(months, input.month)
    val current = YearMonth.from(Instant.ofEpochMilli(input.nowMillis).atZone(input.zone))
    return ExpensesState.Month(
        filter = CarFilter(withRefuels, carId).takeIf { withRefuels.size > 1 },
        summary = summary,
        isCurrent = summary.month == current,
        change = monthChange(summary, current),
        averagePriceCents = averagePriceCents(summary),
        savings = monthSavings(summary, input.cars),
        chart = monthChart(months, summary.month, current),
        fuels = fuelShares(summary.refuels)
    )
}

private fun carsWithRefuels(refuels: List<Refuel>, cars: List<Vehicle>): List<FilterCar> {
    val ids = refuels.map { it.vehicleId }.distinct()
    val known = cars.filter { it.id in ids }.map { FilterCar(it.id, it.name) }
    val gone = ids.filterNot { id -> cars.any { it.id == id } }.map { FilterCar(it, name = null) }
    return known + gone
}

/** [months] vem do mais novo ao mais antigo. Se o escolhido ficou sem registro, vale o mais próximo. */
private fun closest(months: List<MonthlySummary>, wanted: YearMonth?): MonthlySummary =
    if (wanted == null) months.first() else months.firstOrNull { it.month <= wanted } ?: months.last()

private fun monthChange(summary: MonthlySummary, current: YearMonth): MonthChange? {
    val difference = summary.changeCents ?: return null
    val previous = summary.month.minusMonths(1)
    return when {
        summary.month < current -> MonthChange.Difference(previous, difference)
        summary.month == current -> MonthChange.PreviousTotal(previous, summary.netCents - difference)
        // Um registro de depois de hoje: não há mês fechado para comparar.
        else -> null
    }
}

private const val MILLILITERS_PER_LITER = 1_000L

private fun averagePriceCents(summary: MonthlySummary): Long =
    roundedDivision(summary.netCents * MILLILITERS_PER_LITER, summary.milliliters)

/** Arredonda meio para cima. Só para valores que não são negativos. */
internal fun roundedDivision(value: Long, by: Long): Long = (value + by / 2) / by

private fun monthSavings(summary: MonthlySummary, cars: List<Vehicle>): MonthSavings {
    // Moto e carro de um tipo só não tinham outra opção: não são preços que faltou informar.
    val withChoice = summary.refuels.filter { refuel ->
        refuel.compared != null || cars.any { it.id == refuel.vehicleId && it.engine.fuelTypes.size > 1 }
    }
    if (withChoice.isEmpty()) return MonthSavings.NotApplicable
    val savings = RefuelSavings.of(withChoice)
    return if (savings.counted == 0) MonthSavings.Unknown else MonthSavings.Known(savings)
}
