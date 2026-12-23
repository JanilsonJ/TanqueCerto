package com.tanquecerto.app.ui.expenses

import com.tanquecerto.app.data.LastReading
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
        val savings: MonthSavings,
        /** O mês em curso ainda vai crescer, e o anterior entra inteiro na comparação. */
        val isCurrent: Boolean,
        /** Os meses vizinhos com registro; `null` quando não há. */
        val older: YearMonth?,
        val newer: YearMonth?,
        val consumptions: List<CarConsumption>
    ) : ExpensesState
}

/** Os carros com abastecimento, na ordem da garagem; depois, os que não estão mais nela. */
data class CarFilter(val cars: List<FilterCar>, val selectedId: String?)

/** [name] é nulo quando o carro não está mais na garagem. */
data class FilterCar(val id: String, val name: String?)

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
    return ExpensesState.Month(
        filter = CarFilter(withRefuels, carId).takeIf { withRefuels.size > 1 },
        summary = summary,
        savings = monthSavings(summary, input.cars),
        isCurrent = summary.month == YearMonth.from(Instant.ofEpochMilli(input.nowMillis).atZone(input.zone)),
        older = months.firstOrNull { it.month < summary.month }?.month,
        newer = months.lastOrNull { it.month > summary.month }?.month,
        consumptions = input.cars
            .filter { car -> withRefuels.any { it.id == car.id } && (carId == null || car.id == carId) }
            .map { car -> carConsumption(car, input.refuels.filter { it.vehicleId == car.id }) }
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

private fun monthSavings(summary: MonthlySummary, cars: List<Vehicle>): MonthSavings {
    // Moto e carro de um tipo só não tinham outra opção: não são preços que faltou informar.
    val withChoice = summary.refuels.filter { refuel ->
        refuel.compared != null || cars.any { it.id == refuel.vehicleId && it.engine.fuelTypes.size > 1 }
    }
    if (withChoice.isEmpty()) return MonthSavings.NotApplicable
    val savings = RefuelSavings.of(withChoice)
    return if (savings.counted == 0) MonthSavings.Unknown else MonthSavings.Known(savings)
}

/** As contas que não dependem do histórico. */
data class ExpensesTools(
    /** Precisa do consumo de um carro. */
    val trip: Boolean,
    /** Precisa também de preços que sirvam a ele. */
    val monthly: Boolean
)

fun expensesTools(car: Vehicle?, reading: LastReading?) = ExpensesTools(
    trip = car != null,
    monthly = car != null && reading != null && !reading.prices.acceptedBy(car.engine).isEmpty
)
