package com.tanquecerto.app.domain.backup

import com.tanquecerto.app.domain.AppTheme
import com.tanquecerto.app.domain.ButtonPosition
import com.tanquecerto.app.domain.ButtonSide
import com.tanquecerto.app.domain.CarColor
import com.tanquecerto.app.domain.Consumption
import com.tanquecerto.app.domain.EngineType
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelPrices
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

/** Começo de JPEG e mais nada: basta para o formato, não para abrir como imagem. */
internal fun jpeg(size: Int = 6, filler: Byte = 7): ByteArray = ByteArray(size) { filler }.also {
    it[0] = 0xFF.toByte()
    it[1] = 0xD8.toByte()
    it[2] = 0xFF.toByte()
}

internal fun photo(filler: Byte = 7) = requireNotNull(BackupPhoto.of(jpeg(filler = filler)))

internal val origin = BackupOrigin(createdAtMillis = 1_766_401_200_000, appVersion = "3.0")

internal val onix = Vehicle(
    id = "onix",
    name = "Onix da \"Bia\" / 1.0 \\ ção",
    engine = EngineType.FLEX,
    consumption = Consumption.of(ethanol = 9.35, gasoline = 13.0),
    brand = "Chevrolet",
    model = "Onix",
    version = "10MT HB • 2024",
    tankLiters = 44,
    usage = UsageProfile.MIXED,
    body = VehicleBody.HATCH,
    color = CarColor.BLUE,
    city = Consumption.of(ethanol = 8.9, gasoline = 12.7),
    road = Consumption.of(ethanol = 10.1, gasoline = 14.6),
    gasolineReminderKm = 10_000
)

/** Só o obrigatório. */
internal val motorcycle = Vehicle(
    id = "moto",
    name = "CG",
    engine = EngineType.GASOLINE,
    consumption = Consumption(),
    body = VehicleBody.STREET,
    color = CarColor.RED
)

internal val fullRefuel = Refuel(
    id = "r1",
    vehicleId = "onix",
    atMillis = 1_766_000_000_000,
    fuel = Fuel.ETHANOL,
    price = PricePerLiter(4_199),
    cashback = PricePerLiter(200),
    milliliters = 40_000,
    totalCents = 16_796,
    odometerKm = 10_000,
    fullTank = true,
    missedPrevious = true,
    compared = ComparedFuel(Fuel.REGULAR, PricePerLiter(6_000), 1.4285714285714286)
)

internal val simpleRefuel = Refuel(
    id = "r2",
    vehicleId = "moto",
    atMillis = 1_766_100_000_000,
    fuel = Fuel.PREMIUM,
    price = PricePerLiter(6_000),
    milliliters = 10_000,
    totalCents = 6_000,
    fullTank = false
)

internal val reading = PriceReading("com.coffeeincode.postoaki.rede", Fuel.DIESEL_S10, PricePerLiter(6_199), 1_766_200_000_000)

/** Com tudo o que uma comparação pode ter. */
internal val fullComparison = PriceComparison(
    id = "c1",
    atMillis = 1_766_300_000_000,
    source = ReadingSource.SCREEN,
    appPackage = "br.com.posto",
    prices = FuelPrices(
        byFuel = mapOf(
            Fuel.ETHANOL to PricePerLiter(4_099),
            Fuel.REGULAR to PricePerLiter(6_190),
            Fuel.PREMIUM to PricePerLiter(6_390)
        ),
        cashback = mapOf(Fuel.ETHANOL to PricePerLiter(200), Fuel.REGULAR to PricePerLiter(150))
    ),
    best = Fuel.ETHANOL
)

/** Só o obrigatório. */
internal val simpleComparison = PriceComparison(
    id = "c2",
    atMillis = 1_766_250_000_000,
    source = ReadingSource.SCREENSHOT,
    appPackage = null,
    prices = FuelPrices(mapOf(Fuel.DIESEL_S10 to PricePerLiter(6_199))),
    best = null
)

internal val settings = UserSettings(
    theme = AppTheme.DARK,
    autoCollapse = false,
    premiumWarningEnabled = true,
    premiumGasolineTolerance = 0.35,
    buttonPosition = ButtonPosition(ButtonSide.LEFT, 0.1f)
)

internal val content = BackupContent(
    vehicles = listOf(BackupVehicle(onix, photo()), BackupVehicle(motorcycle)),
    selectedVehicleId = "moto",
    settings = settings,
    monitoredApps = setOf("br.com.posto", "com.abc_1"),
    refuels = listOf(fullRefuel, simpleRefuel),
    priceReadings = listOf(reading),
    comparisons = listOf(fullComparison, simpleComparison)
)

internal val fullFile = BackupFile.Full(origin, content)
