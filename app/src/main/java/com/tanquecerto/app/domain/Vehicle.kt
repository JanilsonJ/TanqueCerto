package com.tanquecerto.app.domain

enum class UsageProfile { CITY, MIXED, ROAD }

enum class CarBody { HATCH, SEDAN, SUV, PICKUP, WAGON, MINIVAN }

enum class CarColor { WHITE, SILVER, GRAY, BLACK, RED, BLUE, GREEN, BROWN }

data class Vehicle(
    val id: String,
    val name: String,
    val gasolineKmPerLiter: Double?,
    val ethanolKmPerLiter: Double?,
    val brand: String = "",
    val model: String = "",
    val version: String = "",
    /** `null` quando não informado; o cálculo usa [FuelRules.DEFAULT_TANK_LITERS]. */
    val tankLiters: Int? = null,
    /** `null` quando o consumo foi informado à mão. */
    val usage: UsageProfile? = null,
    val body: CarBody = CarBody.HATCH,
    val color: CarColor = CarColor.RED,
    /** `null` quando o carro usa o desenho. */
    val photoPath: String? = null
) {
    fun kmPerLiter(type: FuelType): Double? = when (type) {
        FuelType.ETHANOL -> ethanolKmPerLiter
        FuelType.GASOLINE -> gasolineKmPerLiter
    }?.takeIf { it > 0 }
}
