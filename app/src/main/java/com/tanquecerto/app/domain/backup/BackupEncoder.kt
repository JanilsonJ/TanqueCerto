package com.tanquecerto.app.domain.backup

import com.tanquecerto.app.domain.Consumption
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.UserSettings
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.history.ComparedFuel
import com.tanquecerto.app.domain.history.PriceComparison
import com.tanquecerto.app.domain.history.PriceReading
import com.tanquecerto.app.domain.history.Refuel
import kotlin.math.roundToInt
import org.json.JSONArray
import org.json.JSONObject

object BackupEncoder {
    fun encode(file: BackupFile): String {
        val json = JSONObject()
            .put(BackupKeys.FORMAT, BackupKeys.FORMAT_NAME)
            .put(BackupKeys.FORMAT_VERSION, BackupKeys.VERSION)
            .put(BackupKeys.CREATED_AT, file.origin.createdAtMillis)
            .put(BackupKeys.APP_VERSION, file.origin.appVersion)
        when (file) {
            is BackupFile.Full -> json.put(BackupKeys.KIND, BackupKeys.KIND_FULL).putContent(file.content)
            is BackupFile.SharedVehicle ->
                json.put(BackupKeys.KIND, BackupKeys.KIND_VEHICLE).put(BackupKeys.VEHICLE, vehicle(file.vehicle))
        }
        return json.toString()
    }

    private fun JSONObject.putContent(content: BackupContent) = this
        .put(
            BackupKeys.VEHICLES,
            array(content.vehicles) { item ->
                vehicle(item.vehicle)
                    .put(BackupKeys.ID, item.vehicle.id)
                    .putOpt(BackupKeys.PHOTO, item.photo?.base64)
            }
        )
        .putOpt(BackupKeys.SELECTED_VEHICLE, content.selectedVehicleId)
        .put(BackupKeys.SETTINGS, settings(content.settings))
        .put(BackupKeys.MONITORED_APPS, array(content.monitoredApps) { it })
        .put(BackupKeys.REFUELS, array(content.refuels, ::refuel))
        .put(BackupKeys.PRICE_READINGS, array(content.priceReadings, ::priceReading))
        .put(BackupKeys.COMPARISONS, array(content.comparisons, ::comparison))

    /** Sem o id e a foto, que só vão no completo. O caminho da foto não vai em nenhum. */
    private fun vehicle(vehicle: Vehicle) = JSONObject()
        .put(BackupKeys.NAME, vehicle.name)
        .put(BackupKeys.ENGINE, vehicle.engine.name)
        .put(BackupKeys.CONSUMPTION, consumption(vehicle.consumption))
        .put(BackupKeys.BRAND, vehicle.brand)
        .put(BackupKeys.MODEL, vehicle.model)
        .put(BackupKeys.MODEL_VERSION, vehicle.version)
        .putOpt(BackupKeys.TANK, vehicle.tankLiters)
        .putOpt(BackupKeys.USAGE, vehicle.usage?.name)
        .put(BackupKeys.BODY, vehicle.body.name)
        .put(BackupKeys.COLOR, vehicle.color.name)
        .putOpt(BackupKeys.CITY, vehicle.city?.let(::consumption))
        .putOpt(BackupKeys.ROAD, vehicle.road?.let(::consumption))
        .putOpt(BackupKeys.GASOLINE_REMINDER, vehicle.gasolineReminderKm)

    private fun consumption(consumption: Consumption) = JSONObject().apply {
        consumption.byType.keys.forEach { type -> putOpt(type.name, consumption[type]) }
    }

    private fun settings(settings: UserSettings) = JSONObject()
        .put(BackupKeys.THEME, settings.theme.name)
        .put(BackupKeys.AUTO_COLLAPSE, settings.autoCollapse)
        .put(BackupKeys.PREMIUM_WARNING, settings.premiumWarningEnabled)
        .put(BackupKeys.PREMIUM_TOLERANCE, (settings.premiumGasolineTolerance * THOUSANDTHS).roundToInt())
        .put(BackupKeys.BUTTON_SIDE, settings.buttonPosition.side.name)
        .putOpt(BackupKeys.BUTTON_HEIGHT, settings.buttonPosition.heightFraction?.toDouble())

    private fun refuel(refuel: Refuel) = JSONObject()
        .put(BackupKeys.ID, refuel.id)
        .put(BackupKeys.VEHICLE_ID, refuel.vehicleId)
        .put(BackupKeys.AT, refuel.atMillis)
        .put(BackupKeys.FUEL, refuel.fuel.name)
        .put(BackupKeys.PRICE, refuel.price.thousandths)
        .putOpt(BackupKeys.CASHBACK, refuel.cashback?.thousandths)
        .put(BackupKeys.MILLILITERS, refuel.milliliters)
        .put(BackupKeys.TOTAL, refuel.totalCents)
        .putOpt(BackupKeys.ODOMETER, refuel.odometerKm)
        .put(BackupKeys.FULL_TANK, refuel.fullTank)
        .put(BackupKeys.MISSED_PREVIOUS, refuel.missedPrevious)
        .putOpt(BackupKeys.COMPARED, refuel.compared?.let(::compared))

    private fun compared(compared: ComparedFuel) = JSONObject()
        .put(BackupKeys.FUEL, compared.fuel.name)
        .put(BackupKeys.PRICE, compared.price.thousandths)
        .put(BackupKeys.RELATIVE_YIELD, compared.relativeYield)

    private fun priceReading(reading: PriceReading) = JSONObject()
        .put(BackupKeys.APP_PACKAGE, reading.appPackage)
        .put(BackupKeys.FUEL, reading.fuel.name)
        .put(BackupKeys.PRICE, reading.price.thousandths)
        .put(BackupKeys.AT, reading.atMillis)

    private fun comparison(comparison: PriceComparison) = JSONObject()
        .put(BackupKeys.ID, comparison.id)
        .put(BackupKeys.AT, comparison.atMillis)
        .put(BackupKeys.SOURCE, comparison.source.name)
        .putOpt(BackupKeys.APP_PACKAGE, comparison.appPackage)
        .put(BackupKeys.PRICES, prices(comparison.prices.byFuel))
        .putOpt(BackupKeys.CASHBACKS, comparison.prices.cashback.takeIf { it.isNotEmpty() }?.let(::prices))
        .putOpt(BackupKeys.BEST, comparison.best?.name)

    private fun prices(byFuel: Map<Fuel, PricePerLiter>) = JSONObject().apply {
        byFuel.forEach { (fuel, price) -> put(fuel.name, price.thousandths) }
    }

    private fun <T> array(items: Collection<T>, encode: (T) -> Any) =
        JSONArray().apply { items.forEach { put(encode(it)) } }
}

internal const val THOUSANDTHS = 1_000
