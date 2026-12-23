package com.tanquecerto.app.domain.backup

/**
 * O formato do arquivo. Os nomes são contrato: arquivos já exportados dependem deles, e dos nomes dos
 * enums, que vão por extenso. Campo novo opcional pode entrar sem mais nada. Campo obrigatório, valor
 * novo de enum ou mudança de sentido exige subir [VERSION], para a versão antiga do app recusar com o
 * motivo certo.
 */
internal object BackupKeys {
    const val FORMAT_NAME = "tanquecerto"
    const val VERSION = 1
    const val KIND_FULL = "backup"
    const val KIND_VEHICLE = "vehicle"

    const val FORMAT = "format"
    const val FORMAT_VERSION = "version"
    const val KIND = "kind"
    const val CREATED_AT = "createdAtMillis"
    const val APP_VERSION = "appVersion"

    const val VEHICLE = "vehicle"
    const val VEHICLES = "vehicles"
    const val SELECTED_VEHICLE = "selectedVehicleId"
    const val SETTINGS = "settings"
    const val MONITORED_APPS = "monitoredApps"
    const val REFUELS = "refuels"
    const val PRICE_READINGS = "priceReadings"

    /** Opcional: a versão 3.0 não a gravava. */
    const val COMPARISONS = "comparisons"

    const val ID = "id"
    const val NAME = "name"
    const val ENGINE = "engine"
    const val CONSUMPTION = "kmPerLiter"
    const val CITY = "cityKmPerLiter"
    const val ROAD = "roadKmPerLiter"
    const val BRAND = "brand"
    const val MODEL = "model"
    const val MODEL_VERSION = "modelVersion"
    const val TANK = "tankLiters"
    const val USAGE = "usage"
    const val BODY = "body"
    const val COLOR = "color"
    const val GASOLINE_REMINDER = "gasolineReminderKm"
    const val PHOTO = "photoJpegBase64"

    const val THEME = "theme"
    const val AUTO_COLLAPSE = "autoCollapse"
    const val PREMIUM_WARNING = "premiumWarningEnabled"
    const val PREMIUM_TOLERANCE = "premiumToleranceThousandths"
    const val BUTTON_SIDE = "buttonSide"
    const val BUTTON_HEIGHT = "buttonHeightFraction"

    const val VEHICLE_ID = "vehicleId"
    const val AT = "atMillis"
    const val FUEL = "fuel"
    const val PRICE = "priceThousandths"
    const val CASHBACK = "cashbackThousandths"
    const val MILLILITERS = "milliliters"
    const val TOTAL = "totalCents"
    const val ODOMETER = "odometerKm"
    const val FULL_TANK = "fullTank"
    const val MISSED_PREVIOUS = "missedPrevious"
    const val COMPARED = "compared"
    const val RELATIVE_YIELD = "relativeYield"
    const val APP_PACKAGE = "appPackage"
    const val SOURCE = "source"
    const val PRICES = "pricesThousandths"
    const val CASHBACKS = "cashbacksThousandths"
    const val BEST = "best"
}
