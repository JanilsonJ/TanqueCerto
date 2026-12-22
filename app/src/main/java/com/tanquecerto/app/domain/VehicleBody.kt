package com.tanquecerto.app.domain

/**
 * As faixas barram erro de digitação sem recusar veículo de verdade.
 *
 * Motos: a mais econômica à venda anuncia 65 km/L (Mottu Sport 110, Webmotors, 2026) e a BMW R 1300
 * GS Adventure mediu 9,4 km/L no pior caso (Insella). O tanque vai dos 4,2 L da Pop 110i aos 30 L da
 * mesma GS; 12 L fica entre as pequenas e as de 160 cm³, que levam de 14 a 16 L.
 */
enum class VehicleKind(
    val consumptionRange: ClosedRange<Double>,
    val tankRange: IntRange,
    /** Usado na conta quando o tanque não foi informado. */
    val defaultTankLiters: Int,
    /** Os motores que existem no tipo, na ordem em que aparecem na tela. */
    val engines: List<EngineType>
) {
    CAR(
        consumptionRange = 3.0..30.0,
        tankRange = 5..250,
        defaultTankLiters = 50,
        engines = listOf(EngineType.FLEX, EngineType.GASOLINE, EngineType.DIESEL)
    ),
    MOTORCYCLE(
        consumptionRange = 8.0..80.0,
        tankRange = 3..40,
        defaultTankLiters = 12,
        engines = listOf(EngineType.FLEX, EngineType.GASOLINE)
    );

    /** A carroceria de quem ainda não escolheu. */
    val defaultBody: VehicleBody get() = VehicleBody.entries.first { it.kind == this }
}

/** O tipo de veículo sai da carroceria, para não existir moto com carroceria de carro. */
enum class VehicleBody(val kind: VehicleKind) {
    HATCH(VehicleKind.CAR),
    SEDAN(VehicleKind.CAR),
    SUV(VehicleKind.CAR),
    PICKUP(VehicleKind.CAR),
    WAGON(VehicleKind.CAR),
    MINIVAN(VehicleKind.CAR),
    STREET(VehicleKind.MOTORCYCLE),
    SCOOTER(VehicleKind.MOTORCYCLE),
    TRAIL(VehicleKind.MOTORCYCLE)
}
