package com.tanquecerto.app.ui.common

import com.tanquecerto.app.domain.VehicleBody

// Cópia de `desenhosDoCarro`, conferida pelo teste com src/test/resources/design_tokens.json. As unidades são as do viewBox.

internal const val CAR_VIEWPORT_WIDTH = 64f
internal const val CAR_VIEWPORT_HEIGHT = 32f

internal data class CarShape(
    val body: String,
    val windows: String,
    val lowerBand: String,
    val headlightX: Float,
    val tailLightX: Float,
    val headlightY: Float = CarParts.HEADLIGHT_Y,
    val tailLightY: Float = CarParts.TAIL_LIGHT_Y,
    val door: String = CarParts.DOOR,
    val wheels: Wheels = Wheels()
)

internal data class Wheels(
    val frontX: Float = CarParts.FRONT_WHEEL_X,
    val rearX: Float = CarParts.REAR_WHEEL_X,
    val y: Float = CarParts.WHEEL_Y,
    val radius: Float = CarParts.WHEEL_RADIUS
)

/** Desenho provisório, o mesmo para as três carrocerias de moto: sem vidros, faixa nem portas. */
private val MOTORCYCLE_SHAPE = CarShape(
    body = "M18.200 24l4-13h-2.200v-2h5.200l.8 3c2-1.800 4.500-2.500 7-2.300 1.800.1 3 .9 4 2.300l9.500-.8 1.500 1.800-3 2.500-6 .7L45.500 23v2L37 24.200H27.500L24.800 15.500 20.800 24.600z",
    windows = "",
    lowerBand = "",
    headlightX = 19f,
    tailLightX = 45f,
    headlightY = 11.5f,
    tailLightY = 11.2f,
    door = "",
    wheels = Wheels(frontX = 19.5f, rearX = 45.5f, y = 24f, radius = 6f)
)

internal val VehicleBody.shape: CarShape
    get() = when (this) {
        VehicleBody.HATCH -> CarShape(
            body = "M5 25v-6c0-2 1-3 3-3.500l9-2 8-7c1.500-1.300 3-1.800 5-1.800h14c2.500 0 4 .8 5.500 2.700L56 15c2 .8 3 2 3 4v6z",
            windows = "M21 13.500l6.500-5.700c.8-.6 1.500-.8 2.500-.8h4v6.500zM37 7h7c1.500 0 2.500.4 3.300 1.500l3.700 5H37z",
            lowerBand = "M5 25v-4h54.0v4z",
            headlightX = 5f,
            tailLightX = 56f
        )
        VehicleBody.SEDAN -> CarShape(
            body = "M3 25v-5c0-2 1-3 3-3.500l10-2 8-6.500c1.500-1.200 3-1.700 5-1.700h10c2 0 3.500.5 5 1.700l7 5.500 7 1.500c2 .5 3 1.500 3 3.500v6.500z",
            windows = "M20 14l6-4.900c.8-.6 1.700-.8 2.700-.8H33V14zM36 8.300h3c1.200 0 2.200.3 3 1L47.500 14H36z",
            lowerBand = "M3 25v-4h58.0v4z",
            headlightX = 3f,
            tailLightX = 58f
        )
        VehicleBody.SUV -> CarShape(
            body = "M4 25v-7c0-2 1-3 3-3.500l8-1.500 6-7.500C22.200 4 23.500 3.500 25.500 3.500H49c2.500 0 4 1 5 3l3.500 7.500c.5 1 .7 2 .7 3v8z",
            windows = "M19 13l4.800-5.800c.5-.6 1.200-.9 2-.9H33V13zM36 6.300h12c1.300 0 2.200.6 2.700 1.700l2.300 5H36z",
            lowerBand = "M4 25v-4h54.2v4z",
            headlightX = 4f,
            tailLightX = 55.2f
        )
        VehicleBody.PICKUP -> CarShape(
            body = "M3 25v-6c0-2 1-3 3-3.500l8-1.500 6.500-7c1.200-1.300 2.500-1.800 4.500-1.800h8c2 0 3 1 3.300 2.800L37 14h22c1.200 0 2 .8 2 2v9z",
            windows = "M18.500 14l5-5.300c.6-.6 1.200-.8 2-.8h6.700c.8 0 1.200.4 1.300 1.100l.7 5z",
            lowerBand = "M3 25v-4h58.0v4z",
            headlightX = 3f,
            tailLightX = 58f
        )
        VehicleBody.WAGON -> CarShape(
            body = "M3 25v-5c0-2 1-3 3-3.500l10-2 7.500-6.700c1.400-1.200 2.900-1.800 4.800-1.800H51c2 0 3.300.8 4.200 2.400l4.300 7c.9 1.400 1.500 2.600 1.500 4.300V25z",
            windows = "M20 14l6-5.200c.8-.6 1.700-.8 2.700-.8H34v6zM37 8h7v6h-7zM47 8h3.500c1 0 1.700.4 2.200 1.200L55.500 14H47z",
            lowerBand = "M3 25v-4h58.0v4z",
            headlightX = 3f,
            tailLightX = 58f
        )
        VehicleBody.MINIVAN -> CarShape(
            body = "M4 25v-6.500c0-1.800.8-3 2.600-3.600l5.400-1.900 8.500-8.300C22 3.400 23.600 3 25.600 3H50c2.600 0 4.200 1 5 3.200l2.600 7.300c.4 1 .6 2 .6 3.100V25z",
            windows = "M16.500 13L24 6.600c.7-.6 1.400-.8 2.300-.8H32V13zM35 5.800h8V13h-8zM46 5.800h3.600c1.200 0 2 .5 2.400 1.600L54 13h-8z",
            lowerBand = "M4 25v-4h54.2v4z",
            headlightX = 4f,
            tailLightX = 55.2f
        )
        VehicleBody.STREET, VehicleBody.SCOOTER, VehicleBody.TRAIL -> MOTORCYCLE_SHAPE
    }

/** Peças iguais nas seis carrocerias de carro; só a posição horizontal das luzes muda. */
internal object CarParts {
    const val DOOR = "M35.5 14.5v6M39 16.5h3M23 16.5h3"
    const val DOOR_STROKE = 0.7f

    const val OUTLINE_STROKE = 0.6f
    const val DARK_THEME_OUTLINE_STROKE = 2.6f

    const val HEADLIGHT_Y = 17.5f
    const val HEADLIGHT_WIDTH = 4f
    const val HEADLIGHT_HEIGHT = 2f

    const val TAIL_LIGHT_Y = 17.3f
    const val TAIL_LIGHT_WIDTH = 3f
    const val TAIL_LIGHT_HEIGHT = 2.6f

    const val LIGHT_RADIUS = 1f

    const val FRONT_WHEEL_X = 17f
    const val REAR_WHEEL_X = 48f
    const val WHEEL_Y = 25f
    const val WHEEL_RADIUS = 5f
    const val HUB_RADIUS = 2.3f
}
