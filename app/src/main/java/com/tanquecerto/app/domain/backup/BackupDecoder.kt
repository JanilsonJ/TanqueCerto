package com.tanquecerto.app.domain.backup

import com.tanquecerto.app.domain.AppTheme
import com.tanquecerto.app.domain.ButtonPosition
import com.tanquecerto.app.domain.ButtonSide
import com.tanquecerto.app.domain.CarColor
import com.tanquecerto.app.domain.Consumption
import com.tanquecerto.app.domain.EngineType
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelPrices
import com.tanquecerto.app.domain.FuelRules
import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.ReadingSource
import com.tanquecerto.app.domain.UsageProfile
import com.tanquecerto.app.domain.UserSettings
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.VehicleBody
import com.tanquecerto.app.domain.history.ComparedFuel
import com.tanquecerto.app.domain.history.PriceComparison
import com.tanquecerto.app.domain.history.PriceReading
import com.tanquecerto.app.domain.history.Refuel
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import kotlin.math.roundToInt
import org.json.JSONException
import org.json.JSONObject

/** Lê um arquivo que pode vir de qualquer lugar. Ou tudo nele vale, ou nada é usado. */
object BackupDecoder {
    private const val BYTE_ORDER_MARK = "\uFEFF"

    /** Nome de pacote do Android; o app só guarda os que o sistema informou. */
    private val packageName = Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)*")

    /** @param sharedVehicleId o id que o veículo compartilhado ganha; o arquivo não traz nenhum. */
    fun decode(bytes: ByteArray, sharedVehicleId: String): BackupDecoding {
        if (bytes.size > BackupLimits.MAX_FILE_BYTES) return BackupDecoding.Refused(BackupProblem.TooLarge)
        if (!startsWithObject(bytes)) return BackupDecoding.Refused(BackupProblem.NotABackup)
        return try {
            // Diferente de String(bytes), recusa a sequência inválida em vez de trocá-la por outra letra.
            val text = Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString().removePrefix(BYTE_ORDER_MARK)
            JsonShape.problemIn(text)?.let(BackupDecoding::Refused) ?: decode(JSONObject(text), sharedVehicleId)
        } catch (_: CharacterCodingException) {
            BackupDecoding.Refused(BackupProblem.Damaged)
        } catch (_: JSONException) {
            BackupDecoding.Refused(BackupProblem.Damaged)
        } catch (invalid: InvalidField) {
            BackupDecoding.Refused(BackupProblem.InvalidValue(invalid.place))
        }
    }

    /** Distingue uma foto ou um PDF escolhido por engano de um backup que se estragou. */
    private fun startsWithObject(bytes: ByteArray): Boolean {
        val mark = BYTE_ORDER_MARK.toByteArray()
        val start = if (mark.indices.all { bytes.getOrNull(it) == mark[it] }) mark.size else 0
        val first = (start until bytes.size).firstOrNull { !bytes[it].toInt().toChar().isWhitespace() }
        return first != null && bytes[first] == '{'.code.toByte()
    }

    private fun decode(json: JSONObject, sharedVehicleId: String): BackupDecoding {
        // Antes de ler qualquer campo: o JSON de outro app não tem por que ter os nossos.
        if (json.opt(BackupKeys.FORMAT) != BackupKeys.FORMAT_NAME) {
            return BackupDecoding.Refused(BackupProblem.NotABackup)
        }
        val fields = JsonFields(json, BackupPlace(BackupSection.HEADER))
        if (fields.int(BackupKeys.FORMAT_VERSION, 1..Int.MAX_VALUE) > BackupKeys.VERSION) {
            return BackupDecoding.Refused(BackupProblem.NewerVersion)
        }
        val origin = BackupOrigin(
            createdAtMillis = fields.long(BackupKeys.CREATED_AT, BackupLimits.MOMENTS),
            appVersion = fields.text(BackupKeys.APP_VERSION)
        )
        val file = when (fields.text(BackupKeys.KIND)) {
            BackupKeys.KIND_FULL -> BackupFile.Full(origin, content(fields))
            BackupKeys.KIND_VEHICLE -> BackupFile.SharedVehicle(
                origin,
                vehicle(fields.section(BackupKeys.VEHICLE, BackupSection.VEHICLE), sharedVehicleId)
            )
            else -> fields.refuse(BackupKeys.KIND)
        }
        return BackupDecoding.Success(file)
    }

    private fun content(fields: JsonFields): BackupContent {
        val vehicles = vehicles(fields)
        val vehicleIds = vehicles.map { it.vehicle.id }.toSet()
        return BackupContent(
            vehicles = vehicles,
            selectedVehicleId = fields.optionalIdentifier(BackupKeys.SELECTED_VEHICLE)
                ?.also { if (it !in vehicleIds) fields.refuse(BackupKeys.SELECTED_VEHICLE) },
            settings = settings(fields.section(BackupKeys.SETTINGS, BackupSection.SETTINGS)),
            monitoredApps = fields
                .texts(BackupKeys.MONITORED_APPS, BackupSection.MONITORED_APP, ::isPackageName)
                .toSet(),
            refuels = refuels(fields, vehicleIds),
            priceReadings = fields.items(BackupKeys.PRICE_READINGS, BackupSection.PRICE_READING).map(::priceReading),
            comparisons = comparisons(fields)
        )
    }

    private fun vehicles(fields: JsonFields): List<BackupVehicle> {
        val items = fields.items(BackupKeys.VEHICLES, BackupSection.VEHICLE)
        if (items.size > BackupLimits.MAX_VEHICLES) fields.refuse(BackupKeys.VEHICLES)
        val ids = mutableSetOf<String>()
        return items.map { item ->
            val id = item.identifier(BackupKeys.ID)
            if (!ids.add(id)) item.refuse(BackupKeys.ID)
            BackupVehicle(vehicle(item, id), photo(item))
        }
    }

    private fun photo(item: JsonFields): BackupPhoto? =
        item.optionalText(BackupKeys.PHOTO, BackupLimits.MAX_FILE_BYTES)
            ?.let { BackupPhoto.parse(it) ?: item.refuse(BackupKeys.PHOTO) }

    private fun vehicle(item: JsonFields, id: String): Vehicle {
        val engine = item.one(BackupKeys.ENGINE, EngineType.entries)
        return Vehicle(
            id = id,
            name = item.text(BackupKeys.NAME),
            engine = engine,
            consumption = consumption(item.child(BackupKeys.CONSUMPTION), engine),
            brand = item.text(BackupKeys.BRAND),
            model = item.text(BackupKeys.MODEL),
            version = item.text(BackupKeys.MODEL_VERSION),
            tankLiters = item.optionalInt(BackupKeys.TANK, BackupLimits.TANK_LITERS),
            usage = item.optionalOne(BackupKeys.USAGE, UsageProfile.entries),
            body = item.one(BackupKeys.BODY, VehicleBody.entries),
            color = item.one(BackupKeys.COLOR, CarColor.entries),
            city = route(item, BackupKeys.CITY, engine),
            road = route(item, BackupKeys.ROAD, engine),
            gasolineReminderKm = item.optionalInt(BackupKeys.GASOLINE_REMINDER, BackupLimits.REMINDER_KM)
        )
    }

    private fun consumption(fields: JsonFields, engine: EngineType) = Consumption(
        FuelType.entries.mapNotNull { type ->
            val kmPerLiter = fields.optionalNumber(type.name, BackupLimits.KM_PER_LITER)
            if (kmPerLiter != null && type !in engine.fuelTypes) fields.refuse(type.name)
            kmPerLiter?.let { type to it }
        }.toMap()
    )

    /** Cidade ou estrada. Como no cadastro salvo, só vale com todos os combustíveis do motor. */
    private fun route(item: JsonFields, key: String, engine: EngineType): Consumption? =
        item.optionalChild(key)?.let { consumption(it, engine) }?.also { if (!it.covers(engine)) item.refuse(key) }

    private fun settings(fields: JsonFields) = UserSettings(
        theme = fields.one(BackupKeys.THEME, AppTheme.entries),
        autoCollapse = fields.flag(BackupKeys.AUTO_COLLAPSE),
        premiumWarningEnabled = fields.flag(BackupKeys.PREMIUM_WARNING),
        premiumGasolineTolerance =
            fields.int(BackupKeys.PREMIUM_TOLERANCE, premiumToleranceThousandths) / THOUSANDTHS.toDouble(),
        buttonPosition = ButtonPosition(
            side = fields.one(BackupKeys.BUTTON_SIDE, ButtonSide.entries),
            heightFraction = fields.optionalNumber(BackupKeys.BUTTON_HEIGHT, 0.0..1.0)?.toFloat()
        )
    )

    private val premiumToleranceThousandths = with(FuelRules.PREMIUM_TOLERANCE_RANGE) {
        (start * THOUSANDTHS).roundToInt()..(endInclusive * THOUSANDTHS).roundToInt()
    }

    private fun refuels(fields: JsonFields, vehicleIds: Set<String>): List<Refuel> {
        val ids = mutableSetOf<String>()
        return fields.items(BackupKeys.REFUELS, BackupSection.REFUEL).map { item ->
            val refuel = refuel(item)
            if (!ids.add(refuel.id)) item.refuse(BackupKeys.ID)
            if (refuel.vehicleId !in vehicleIds) item.refuse(BackupKeys.VEHICLE_ID)
            refuel
        }
    }

    private fun refuel(item: JsonFields): Refuel = item.coherent {
        Refuel(
            id = item.identifier(BackupKeys.ID),
            vehicleId = item.identifier(BackupKeys.VEHICLE_ID),
            atMillis = item.long(BackupKeys.AT, BackupLimits.MOMENTS),
            fuel = item.one(BackupKeys.FUEL, Fuel.entries),
            price = item.price(BackupKeys.PRICE),
            cashback = item.optionalInt(BackupKeys.CASHBACK, BackupLimits.PRICE_THOUSANDTHS)?.let(::PricePerLiter),
            milliliters = item.long(BackupKeys.MILLILITERS, 1..Refuel.MAX_MILLILITERS),
            totalCents = item.long(BackupKeys.TOTAL, 1..Refuel.MAX_TOTAL_CENTS),
            odometerKm = item.optionalInt(BackupKeys.ODOMETER, 0..Refuel.MAX_ODOMETER_KM),
            fullTank = item.flag(BackupKeys.FULL_TANK),
            missedPrevious = item.flag(BackupKeys.MISSED_PREVIOUS),
            compared = item.optionalChild(BackupKeys.COMPARED)?.let(::compared)
        )
    }

    private fun compared(fields: JsonFields): ComparedFuel = fields.coherent {
        ComparedFuel(
            fuel = fields.one(BackupKeys.FUEL, Fuel.entries),
            price = fields.price(BackupKeys.PRICE),
            relativeYield = fields.number(BackupKeys.RELATIVE_YIELD, 0.0..Double.MAX_VALUE)
        )
    }

    private fun priceReading(item: JsonFields) = PriceReading(
        appPackage = item.optionalPackage(BackupKeys.APP_PACKAGE) ?: item.refuse(BackupKeys.APP_PACKAGE),
        fuel = item.one(BackupKeys.FUEL, Fuel.entries),
        price = item.price(BackupKeys.PRICE),
        atMillis = item.long(BackupKeys.AT, BackupLimits.MOMENTS)
    )

    private fun comparisons(fields: JsonFields): List<PriceComparison> {
        val ids = mutableSetOf<String>()
        return fields.optionalItems(BackupKeys.COMPARISONS, BackupSection.COMPARISON).orEmpty().map { item ->
            comparison(item).also { if (!ids.add(it.id)) item.refuse(BackupKeys.ID) }
        }
    }

    private fun comparison(item: JsonFields): PriceComparison = item.coherent {
        PriceComparison(
            id = item.identifier(BackupKeys.ID),
            atMillis = item.long(BackupKeys.AT, BackupLimits.MOMENTS),
            source = item.one(BackupKeys.SOURCE, ReadingSource.entries),
            appPackage = item.optionalPackage(BackupKeys.APP_PACKAGE),
            prices = FuelPrices(
                byFuel = prices(item.child(BackupKeys.PRICES)),
                cashback = item.optionalChild(BackupKeys.CASHBACKS)?.let(::prices).orEmpty()
            ),
            best = item.optionalOne(BackupKeys.BEST, Fuel.entries)
        )
    }

    private fun prices(fields: JsonFields): Map<Fuel, PricePerLiter> =
        fields.names(Fuel.entries).associateWith { fields.price(it.name) }

    private fun JsonFields.optionalPackage(key: String): String? =
        optionalText(key, BackupLimits.MAX_TEXT_LENGTH)?.also { if (!isPackageName(it)) refuse(key) }

    private fun JsonFields.price(key: String) = PricePerLiter(int(key, BackupLimits.PRICE_THOUSANDTHS))

    private fun isPackageName(text: String): Boolean =
        text.length <= BackupLimits.MAX_TEXT_LENGTH && packageName.matches(text)
}
