package com.tanquecerto.app.domain.history

import com.tanquecerto.app.domain.FuelType

/** Há quantos km foi o último tanque cheio de gasolina, pelo que está registrado. */
sealed interface GasolineReminder {
    /** [kmSince] vai até o último hodômetro registrado, não até hoje. */
    data class Known(val kmSince: Int, val intervalKm: Int) : GasolineReminder {
        val isDue: Boolean get() = kmSince >= intervalKm
        val remainingKm: Int get() = (intervalKm - kmSince).coerceAtLeast(0)
    }

    data class Unknown(val reason: Reason) : GasolineReminder

    enum class Reason {
        NO_FULL_GASOLINE_TANK,

        /** O último tanque cheio de gasolina foi registrado sem km. */
        GASOLINE_WITHOUT_ODOMETER,

        /** O hodômetro diminui em algum ponto depois dele. */
        ODOMETER_NOT_GROWING
    }

    companion object {
        /** O intervalo mais citado nos manuais que fazem o pedido. */
        const val DEFAULT_INTERVAL_KM = 10_000

        /** Barra erro de digitação, como um zero a menos ou a mais. */
        val INTERVAL_RANGE_KM: IntRange = 1_000..50_000

        /**
         * [intervalKm] é o que o manual do veículo pede; [refuels] é de um veículo só, em qualquer
         * ordem. Um tanque de gasolina mais antigo não substitui o último sem km: a distância
         * sairia maior que a real.
         */
        fun of(refuels: List<Refuel>, intervalKm: Int): GasolineReminder {
            require(intervalKm > 0) { "Intervalo do lembrete precisa ser positivo" }
            require(refuels.distinctBy { it.vehicleId }.size <= 1) { "Lembrete com mais de um veículo" }
            val ordered = refuels.sortedWith(Refuel.chronological)
            val last = ordered.indexOfLast { it.fullTank && it.fuel.type == FuelType.GASOLINE }
            if (last < 0) return Unknown(Reason.NO_FULL_GASOLINE_TANK)
            val start = ordered[last].odometerKm ?: return Unknown(Reason.GASOLINE_WITHOUT_ODOMETER)
            val since = ordered.drop(last)
            if (!since.hasGrowingOdometer()) return Unknown(Reason.ODOMETER_NOT_GROWING)
            return Known(since.mapNotNull { it.odometerKm }.last() - start, intervalKm)
        }
    }
}
