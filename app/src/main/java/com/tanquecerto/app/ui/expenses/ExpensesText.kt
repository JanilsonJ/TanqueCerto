package com.tanquecerto.app.ui.expenses

import android.content.Context
import com.tanquecerto.app.R
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.history.DiscardReason
import com.tanquecerto.app.domain.history.DiscardedStretch
import com.tanquecerto.app.domain.history.MonthlySummary
import com.tanquecerto.app.domain.history.Refuel
import com.tanquecerto.app.ui.common.Formatters
import com.tanquecerto.app.ui.home.ReadingMoment
import com.tanquecerto.app.ui.home.clockText
import com.tanquecerto.app.ui.home.dateText
import java.time.Instant
import java.time.ZoneId
import kotlin.math.abs

// Os textos da aba Gastos, montados a partir do estado.

private const val MILLILITERS_PER_LITER = 1_000.0

/** A menor diferença que aparece como "1%". */
private const val SHOWN_RATIO = 0.005

/** A comparação com o mês anterior. O mês em curso é parcial, e a frase precisa dizer isso. */
internal fun Context.changeText(summary: MonthlySummary, isCurrent: Boolean): String {
    val previous = Formatters.monthName(summary.month.minusMonths(1))
    val change = summary.change ?: return getString(R.string.expenses_change_none, previous)
    if (change.differenceCents == 0L) {
        return getString(if (isCurrent) R.string.expenses_same_so_far else R.string.expenses_same, previous)
    }
    val money = Formatters.cents(abs(change.differenceCents))
    val difference = change.ratio?.let(::abs)?.takeIf { it >= SHOWN_RATIO }
        ?.let { getString(R.string.expenses_change_percent, money, Formatters.wholePercent(it)) }
        ?: money
    val sentence = if (change.differenceCents > 0) {
        if (isCurrent) R.string.expenses_more_so_far else R.string.expenses_more
    } else {
        if (isCurrent) R.string.expenses_less_so_far else R.string.expenses_less
    }
    return getString(sentence, difference, previous)
}

/** As linhas abaixo do total, com nome e valor. */
internal fun Context.summaryLines(state: ExpensesState.Month): List<Pair<String, String>> = buildList {
    val summary = state.summary
    if (summary.cashbackCents > 0) {
        add(getString(R.string.expenses_line_paid) to Formatters.cents(summary.totalCents))
        add(getString(R.string.expenses_line_cashback) to Formatters.cents(summary.cashbackCents))
    }
    add(getString(R.string.expenses_line_liters) to Formatters.liters(summary.milliliters / MILLILITERS_PER_LITER))
    summary.km?.let { add(getString(R.string.expenses_line_km) to Formatters.distance(it.toDouble())) }
    when (val savings = state.savings) {
        MonthSavings.NotApplicable, MonthSavings.Unknown -> Unit
        is MonthSavings.Known -> {
            val cents = savings.savings.cents
            val label = if (cents < 0) R.string.expenses_line_overspent else R.string.expenses_line_savings
            add(getString(label) to Formatters.cents(abs(cents)))
        }
    }
}

/** Quantos abastecimentos sustentam a economia, ou o que falta para haver uma. */
internal fun Context.savingsNote(savings: MonthSavings): String? = when (savings) {
    MonthSavings.NotApplicable -> null
    MonthSavings.Unknown -> getString(R.string.expenses_savings_unknown)
    is MonthSavings.Known -> {
        val (_, counted, total) = savings.savings
        if (counted == total) {
            getString(R.string.expenses_savings_all)
        } else {
            resources.getQuantityString(R.plurals.expenses_savings_some, total, counted, total)
        }
    }
}

/** "12/12, 8h42", "38,5 L a R$ 6,49", "tanque cheio". O nome do carro só vem quando há mais de um. */
internal fun Context.refuelDetails(refuel: Refuel, carName: String?, zone: ZoneId): List<String> {
    val moment = Instant.ofEpochMilli(refuel.atMillis).atZone(zone)
    // O ano já está no título do mês.
    val date = dateText(ReadingMoment.OnDate(moment.toLocalDate(), showYear = false))
    return listOfNotNull(
        carName,
        getString(R.string.expenses_row_moment, date, clockText(moment.toLocalTime())),
        getString(
            R.string.expenses_row_liters,
            Formatters.liters(refuel.milliliters / MILLILITERS_PER_LITER),
            Formatters.price(refuel.price)
        ),
        getString(R.string.expenses_row_full).takeIf { refuel.fullTank }
    )
}

/** "Média de 3 trechos, 1.240 km". Em seguida, por que ainda não dá para usar no carro, ou que já está. */
internal fun Context.measuredDetails(line: MeasuredLine): String {
    val stretches = line.measured.recent.size
    val base = resources.getQuantityString(
        R.plurals.consumption_stretches, stretches, stretches, Formatters.distance(line.measured.km.toDouble())
    )
    val note = when (line.use) {
        MeasuredUse.NEEDS_MORE -> getString(R.string.consumption_needs_more)
        MeasuredUse.IN_USE -> getString(R.string.consumption_in_use)
        MeasuredUse.OFFER, MeasuredUse.NOT_ACCEPTED -> null
    }
    return listOfNotNull(base, note).joinToString(" ")
}

/** De quando a quando foi o trecho e por que ficou de fora. */
internal fun Context.discardedText(discarded: DiscardedStretch, car: Vehicle, zone: ZoneId): Pair<String, String> {
    val stretch = discarded.stretch
    fun date(refuel: Refuel) = fullDate(Instant.ofEpochMilli(refuel.atMillis).atZone(zone).toLocalDate())
    val title = getString(R.string.consumption_discarded_dates, date(stretch.refuels.first()), date(stretch.refuels.last()))
    val reason = when (discarded.reason) {
        DiscardReason.MISSED_REFUEL -> getString(R.string.consumption_reason_missed)
        DiscardReason.MIXED_FUEL -> getString(R.string.consumption_reason_mixed)
        DiscardReason.ODOMETER_NOT_GROWING -> getString(R.string.consumption_reason_odometer)
        DiscardReason.OUT_OF_RANGE -> getString(
            R.string.consumption_reason_range,
            Formatters.consumption(stretch.kmPerLiter),
            car.kind.consumptionRange.start.toInt(),
            car.kind.consumptionRange.endInclusive.toInt()
        )
        DiscardReason.FAR_FROM_REGISTERED -> {
            // Só há este motivo num trecho de um tipo só, com consumo no cadastro.
            val registered = requireNotNull(car.pumpKmPerLiter(stretch.types.single()))
            getString(
                R.string.consumption_reason_far,
                Formatters.consumption(stretch.kmPerLiter),
                Formatters.consumption(registered)
            )
        }
    }
    return title to reason
}
