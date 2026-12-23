package com.tanquecerto.app.ui.expenses

import android.content.Context
import androidx.annotation.StringRes
import com.tanquecerto.app.R
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.NumberInput
import com.tanquecerto.app.domain.history.AmountKind
import com.tanquecerto.app.domain.history.OdometerConflict
import com.tanquecerto.app.domain.history.Refuel
import com.tanquecerto.app.domain.history.RefuelAmount
import com.tanquecerto.app.domain.history.RefuelInput
import com.tanquecerto.app.ui.common.Formatters
import com.tanquecerto.app.ui.home.ReadingMoment
import com.tanquecerto.app.ui.home.dateText
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

// Os textos do formulário de abastecimento que dependem do que foi digitado.

@get:StringRes
internal val AmountKind.label: Int
    get() = when (this) {
        AmountKind.LITERS -> R.string.refuel_by_liters
        AmountKind.TOTAL -> R.string.refuel_by_total
    }

@get:StringRes
internal val AmountKind.fieldLabel: Int
    get() = when (this) {
        AmountKind.LITERS -> R.string.refuel_liters
        AmountKind.TOTAL -> R.string.refuel_total
    }

/** "22/12/2026". */
internal fun fullDate(date: LocalDate): String = dateText(ReadingMoment.OnDate(date, showYear = true))

/** O que não foi digitado e, com cashback, quanto o abastecimento custou de verdade. */
internal fun Context.derivedText(informed: AmountKind, amount: RefuelAmount, refuel: Refuel?): String {
    val derived = when (informed) {
        AmountKind.LITERS -> getString(R.string.refuel_derived_total, Formatters.cents(amount.totalCents))
        AmountKind.TOTAL -> getString(R.string.refuel_derived_liters, Formatters.litersValue(amount.milliliters))
    }
    val net = refuel?.takeIf { it.cashback != null }
        ?.let { getString(R.string.refuel_derived_net, Formatters.cents(it.netCents)) }
    return listOfNotNull(derived, net).joinToString(" ")
}

internal fun Context.otherPriceLabel(fuel: Fuel): String = getString(
    when (fuel) {
        Fuel.ETHANOL -> R.string.refuel_other_ethanol
        Fuel.REGULAR -> R.string.refuel_other_regular
        Fuel.PREMIUM -> R.string.refuel_other_premium
        Fuel.DIESEL, Fuel.DIESEL_S10 -> R.string.refuel_other_diesel
    }
)

internal fun Context.odometerConflictText(conflict: OdometerConflict, zone: ZoneId): String {
    val date = Instant.ofEpochMilli(conflict.with.atMillis).atZone(zone).toLocalDate()
    val km = Formatters.distance(requireNotNull(conflict.with.odometerKm).toDouble())
    return getString(
        when (conflict) {
            is OdometerConflict.BelowEarlier -> R.string.refuel_odometer_below
            is OdometerConflict.AboveLater -> R.string.refuel_odometer_above
        },
        fullDate(date),
        km
    )
}

internal fun Context.problemText(problem: RefuelProblem): String = when (problem) {
    RefuelProblem.MISSING_CAR -> getString(R.string.refuel_error_car)
    RefuelProblem.MISSING_FUEL -> getString(R.string.refuel_error_fuel)
    RefuelProblem.MISSING_PRICE -> getString(R.string.refuel_error_price)
    RefuelProblem.PRICE_RANGE, RefuelProblem.OTHER_PRICE_RANGE -> getString(
        R.string.error_price_range,
        Formatters.price(NumberInput.PRICE_RANGE.start),
        Formatters.price(NumberInput.PRICE_RANGE.endInclusive)
    )
    RefuelProblem.MISSING_TOTAL -> getString(R.string.refuel_error_total_missing)
    RefuelProblem.TOTAL_RANGE -> getString(
        R.string.refuel_error_total,
        Formatters.cents(RefuelInput.TOTAL_CENTS_RANGE.first),
        Formatters.cents(RefuelInput.TOTAL_CENTS_RANGE.last)
    )
    RefuelProblem.MISSING_LITERS -> getString(R.string.refuel_error_liters_missing)
    RefuelProblem.LITERS_RANGE -> getString(
        R.string.refuel_error_liters,
        Formatters.litersValue(RefuelInput.MILLILITERS_RANGE.first),
        Formatters.litersValue(RefuelInput.MILLILITERS_RANGE.last)
    )
    RefuelProblem.TOO_MANY_LITERS -> getString(
        R.string.refuel_error_too_many_liters,
        Formatters.litersValue(RefuelInput.MILLILITERS_RANGE.last)
    )
    RefuelProblem.ODOMETER_RANGE -> getString(
        R.string.refuel_error_odometer,
        Formatters.distance(RefuelInput.ODOMETER_RANGE.last.toDouble())
    )
    RefuelProblem.IN_THE_FUTURE -> getString(R.string.refuel_error_future)
    RefuelProblem.CASHBACK_FORMAT -> getString(R.string.refuel_error_cashback)
    RefuelProblem.CASHBACK_NOT_BELOW_PRICE -> getString(R.string.refuel_error_cashback_high)
}
