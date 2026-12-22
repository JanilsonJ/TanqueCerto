package com.tanquecerto.app.ui.vehicle

import com.tanquecerto.app.domain.FuelType

/** Digita nos campos informados; os outros ficam como estão. */
internal fun VehicleDraft.typing(ethanol: String? = null, gasoline: String? = null, diesel: String? = null) =
    listOf(FuelType.ETHANOL to ethanol, FuelType.GASOLINE to gasoline, FuelType.DIESEL to diesel)
        .fold(this) { draft, (type, text) -> if (text == null) draft else draft.withConsumption(type, text) }

internal fun VehicleDraft.typingRoad(ethanol: String? = null, gasoline: String? = null) =
    listOf(FuelType.ETHANOL to ethanol, FuelType.GASOLINE to gasoline)
        .fold(this) { draft, (type, text) -> if (text == null) draft else draft.withRoadConsumption(type, text) }

internal val VehicleDraft.ethanolText get() = consumption[FuelType.ETHANOL].orEmpty()
internal val VehicleDraft.gasolineText get() = consumption[FuelType.GASOLINE].orEmpty()
