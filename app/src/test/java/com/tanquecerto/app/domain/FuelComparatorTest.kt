package com.tanquecerto.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FuelComparatorTest {
    private val onix = Vehicle("onix", "Onix", EngineType.FLEX, Consumption.of(ethanol = 9.3, gasoline = 13.3), tankLiters = 44)

    /** Consumos redondos: o corte é exatamente 70%. */
    private val round = Vehicle("round", "Redondo", EngineType.FLEX, Consumption.of(ethanol = 7.0, gasoline = 10.0))

    /** Consumos iguais: o custo por km é proporcional ao preço. */
    private val even = Vehicle("even", "Igual", EngineType.FLEX, Consumption.of(ethanol = 10.0, gasoline = 10.0))

    private fun prices(ethanol: Int? = null, regular: Int? = null, premium: Int? = null) = FuelPrices(
        listOfNotNull(
            ethanol?.let { Fuel.ETHANOL to PricePerLiter(it) },
            regular?.let { Fuel.REGULAR to PricePerLiter(it) },
            premium?.let { Fuel.PREMIUM to PricePerLiter(it) }
        ).toMap()
    )

    private fun winner(prices: FuelPrices, vehicle: Vehicle) =
        FuelComparator.compare(prices, vehicle) as Comparison.Winner

    @Test
    fun onixExampleMatchesToTheCent() {
        val result = winner(prices(ethanol = 4090, regular = 6190, premium = 6390), onix)

        assertEquals(listOf(Fuel.ETHANOL, Fuel.REGULAR, Fuel.PREMIUM), result.ranking.map { it.fuel })
        assertEquals(0.43978, result.ranking[0].costPerKm, 0.000005)
        assertEquals(0.46541, result.ranking[1].costPerKm, 0.000005)
        assertEquals(0.48045, result.ranking[2].costPerKm, 0.000005)
        assertEquals(0.0, result.ranking[0].extraPerTank, 0.0)
        assertEquals(10.49, result.ranking[1].extraPerTank, 0.005)
        assertEquals(16.64, result.ranking[2].extraPerTank, 0.005)
        assertEquals(10.49, result.savingsPerTank, 0.005)
        assertEquals(Fuel.REGULAR, result.against)
        assertEquals(0.699, FuelComparator.ethanolCutoff(onix)!!, 0.0005)
        assertEquals(PricePerLiter(4320), FuelComparator.maxEthanolPrice(onix, PricePerLiter(6190)))
    }

    @Test
    fun gasolineWinsAgainstEthanolWithTheWinnersRange() {
        val result = winner(prices(ethanol = 5000, regular = 6000), onix.copy(tankLiters = null))

        assertEquals(Fuel.REGULAR, result.ranking.first().fuel)
        assertEquals(Fuel.ETHANOL, result.against)
        // (5,00/9,3 - 6,00/13,3) x 50 L x 13,3 km/L
        assertEquals(57.527, result.savingsPerTank, 0.001)
    }

    @Test
    fun tableGasolineIsCorrectedForThePumpBlend() {
        val fromTable = onix.copy(usage = UsageProfile.CITY)

        assertEquals(0.967, FuelRules.PUMP_GASOLINE_YIELD, 0.0005)
        assertEquals(0.723, FuelComparator.ethanolCutoff(fromTable)!!, 0.0005)
        assertEquals(PricePerLiter(4470), FuelComparator.maxEthanolPrice(fromTable, PricePerLiter(6190)))
        // Entre o limite antigo (4,32) e o novo, o etanol passa a vencer.
        val pumpPrices = prices(ethanol = 4400, regular = 6190)
        assertEquals(Fuel.REGULAR, winner(pumpPrices, onix).ranking.first().fuel)
        assertEquals(Fuel.ETHANOL, winner(pumpPrices, fromTable).ranking.first().fuel)
    }

    @Test
    fun onlyTheTableGasolineIsCorrected() {
        val fromTable = onix.copy(usage = UsageProfile.ROAD)

        assertEquals(13.3, onix.pumpKmPerLiter(FuelType.GASOLINE)!!, 0.0)
        assertEquals(9.3, fromTable.pumpKmPerLiter(FuelType.ETHANOL)!!, 0.0)
        assertEquals(13.3, fromTable.kmPerLiter(FuelType.GASOLINE)!!, 0.0)
        assertEquals(12.86, fromTable.pumpKmPerLiter(FuelType.GASOLINE)!!, 0.005)
    }

    @Test
    fun adversaryIsTheCheapestOfTheOtherType() {
        val result = winner(prices(ethanol = 5000, regular = 6000, premium = 6100), round)

        assertEquals(listOf(Fuel.REGULAR, Fuel.PREMIUM, Fuel.ETHANOL), result.ranking.map { it.fuel })
        assertEquals(Fuel.ETHANOL, result.against)
        assertEquals(result.ranking[2].extraPerTank, result.savingsPerTank, 0.0)
    }

    @Test
    fun premiumCanWinAndIsNotChangedByTolerance() {
        assertEquals(Fuel.PREMIUM, winner(prices(ethanol = 5000, regular = 6200, premium = 6000), round).ranking.first().fuel)
        assertEquals(Fuel.REGULAR, winner(prices(ethanol = 5000, regular = 6000, premium = 6010), round).ranking.first().fuel)
    }

    @Test
    fun differenceOfExactlyOnePercentIsNotATie() {
        assertTrue(FuelComparator.compare(prices(ethanol = 4000, regular = 4040), even) is Comparison.Winner)
        assertTrue(FuelComparator.compare(prices(ethanol = 4040, regular = 4000), even) is Comparison.Winner)
        assertTrue(FuelComparator.compare(prices(ethanol = 4000, regular = 4039), even) is Comparison.Tie)
    }

    @Test
    fun tieReportsTheDifferenceAgainstTheOtherType() {
        val result = FuelComparator.compare(prices(ethanol = 4000, regular = 4020, premium = 4010), even) as Comparison.Tie

        assertEquals(listOf(Fuel.ETHANOL, Fuel.PREMIUM, Fuel.REGULAR), result.ranking.map { it.fuel })
        // (0,401 - 0,400) x 500 km
        assertEquals(0.5, result.differencePerTank, 1e-9)
    }

    @Test
    fun exactlyEqualCostsAreOrderedEthanolRegularPremium() {
        // 4,20/7 e 6,00/10 são iguais, mas em Double não.
        val result = FuelComparator.compare(prices(premium = 6000, regular = 6000, ethanol = 4200), round) as Comparison.Tie

        assertEquals(listOf(Fuel.ETHANOL, Fuel.REGULAR, Fuel.PREMIUM), result.ranking.map { it.fuel })
        assertEquals(listOf(0.0, 0.0, 0.0), result.ranking.map { it.extraPerTank })
        assertEquals(0.0, result.differencePerTank, 0.0)
    }

    @Test
    fun withoutCarTheRuleOfThumbGivesAnEstimate() {
        val below = FuelComparator.compare(prices(ethanol = 4090, regular = 6190), null) as Comparison.Estimate
        // 6,00 x 0,7239 = 4,3435
        val above = FuelComparator.compare(prices(ethanol = 4344, regular = 6000), null) as Comparison.Estimate
        val justBelow = FuelComparator.compare(prices(ethanol = 4343, regular = 6000), null) as Comparison.Estimate

        assertEquals(FuelType.ETHANOL, below.likely)
        assertEquals(0.66074, below.ratio, 0.000005)
        assertEquals(FuelType.GASOLINE, above.likely)
        assertEquals(FuelType.ETHANOL, justBelow.likely)
    }

    @Test
    fun estimateUsesRegularAndFallsBackToPremium() {
        val both = FuelComparator.compare(prices(ethanol = 4000, regular = 5000, premium = 8000), null) as Comparison.Estimate
        val premiumOnly = FuelComparator.compare(prices(ethanol = 4000, premium = 8000), null) as Comparison.Estimate

        assertEquals(0.8, both.ratio, 1e-9)
        assertEquals(0.5, premiumOnly.ratio, 1e-9)
    }

    @Test
    fun missingDataIsReportedInOrder() {
        val onlyEthanol = prices(ethanol = 4090)
        val onlyGasoline = prices(premium = 6390)
        val noConsumption = onix.copy(consumption = Consumption.of(ethanol = null, gasoline = null))

        assertEquals(Comparison.NoPrices, FuelComparator.compare(prices(), null))
        assertEquals(Comparison.NoPrices, FuelComparator.compare(prices(), noConsumption))
        assertEquals(
            Comparison.MissingPrice(FuelType.GASOLINE, onlyEthanol),
            FuelComparator.compare(onlyEthanol, null)
        )
        assertEquals(
            Comparison.MissingPrice(FuelType.ETHANOL, onlyGasoline),
            FuelComparator.compare(onlyGasoline, noConsumption)
        )
    }

    private val everything = FuelPrices(
        prices(ethanol = 4090, regular = 6190, premium = 6290).byFuel +
            mapOf(Fuel.DIESEL to PricePerLiter(6200), Fuel.DIESEL_S10 to PricePerLiter(6000))
    )

    @Test
    fun gasolineOnlyEngineGetsCostsWithoutAWinner() {
        val biz = Vehicle("biz", "Biz", EngineType.GASOLINE, Consumption.of(gasoline = 50.0))
        val result = FuelComparator.compare(everything, biz) as Comparison.SingleFuel

        assertEquals(listOf(Fuel.REGULAR, Fuel.PREMIUM), result.ranking.map { it.fuel })
        assertEquals(6.19 / 50, result.ranking.first().costPerKm, 1e-9)
        assertEquals(0.10, FuelComparator.premiumSurcharge(everything, result, 0.15)!!, 1e-9)
        assertNull(FuelComparator.ethanolCutoff(biz))
        assertNull(FuelComparator.maxEthanolPrice(biz, PricePerLiter(6190)))
    }

    @Test
    fun dieselEngineIgnoresTheOtherFuels() {
        val hilux = Vehicle("hilux", "Hilux", EngineType.DIESEL, Consumption.of(diesel = 10.0))
        val result = FuelComparator.compare(everything, hilux) as Comparison.SingleFuel

        assertEquals(listOf(Fuel.DIESEL_S10, Fuel.DIESEL), result.ranking.map { it.fuel })
        assertEquals(listOf(0.0, 0.0), result.ranking.map { it.extraPerTank })
        assertNull(FuelComparator.premiumSurcharge(everything, result, 0.15))
        assertEquals(
            Comparison.MissingConsumption(FuelType.DIESEL),
            FuelComparator.compare(everything, hilux.copy(consumption = Consumption()))
        )
    }

    @Test
    fun pricesTheEngineDoesNotAcceptAreNotKnownPrices() {
        val onlyDiesel = FuelPrices(mapOf(Fuel.DIESEL to PricePerLiter(6200)))
        val hilux = Vehicle("hilux", "Hilux", EngineType.DIESEL, Consumption.of(diesel = 10.0))

        assertEquals(
            Comparison.MissingPrice(FuelType.ETHANOL, FuelPrices()), FuelComparator.compare(onlyDiesel, onix)
        )
        assertEquals(
            Comparison.MissingPrice(FuelType.DIESEL, FuelPrices()),
            FuelComparator.compare(prices(ethanol = 4090, regular = 6190), hilux)
        )
        assertEquals(
            FuelComparator.compare(prices(ethanol = 4090, regular = 6190, premium = 6290), null),
            FuelComparator.compare(everything, null)
        )
    }

    @Test
    fun cutoffSaysWhatTheEngineAllows() {
        val hilux = Vehicle("hilux", "Hilux", EngineType.DIESEL, Consumption.of(diesel = 10.0))

        assertEquals(CarCutoff.Known(0.7), carCutoff(round))
        assertEquals(CarCutoff.SingleFuel(FuelType.DIESEL, 10.0), carCutoff(hilux))
        assertEquals(
            CarCutoff.Missing(setOf(FuelType.ETHANOL, FuelType.GASOLINE)),
            carCutoff(round.copy(consumption = Consumption()))
        )
    }

    @Test
    fun carWithoutOneConsumptionIsReported() {
        val both = prices(ethanol = 4090, regular = 6190)

        assertEquals(
            Comparison.MissingConsumption(FuelType.ETHANOL),
            FuelComparator.compare(both, onix.withKmPerLiter(FuelType.ETHANOL, null))
        )
        assertEquals(
            Comparison.MissingConsumption(FuelType.GASOLINE),
            FuelComparator.compare(both, onix.withKmPerLiter(FuelType.GASOLINE, 0.0))
        )
    }

    @Test
    fun cutoffAndMaxPriceNeedBothConsumptions() {
        for (car in listOf(onix.withKmPerLiter(FuelType.ETHANOL, null), onix.withKmPerLiter(FuelType.GASOLINE, null))) {
            assertNull(FuelComparator.ethanolCutoff(car))
            assertNull(FuelComparator.maxEthanolPrice(car, PricePerLiter(6190)))
        }
    }

    @Test
    fun maxEthanolPriceRoundsDownWithoutLosingExactCents() {
        assertEquals(PricePerLiter(4200), FuelComparator.maxEthanolPrice(round, PricePerLiter(6000)))
        // 6,19 x 0,7 = 4,333
        assertEquals(PricePerLiter(4330), FuelComparator.maxEthanolPrice(round, PricePerLiter(6190)))
        // 6,57 x 0,7 = 4,599
        assertEquals(PricePerLiter(4590), FuelComparator.maxEthanolPrice(round, PricePerLiter(6570)))
    }

    /** Casos herdados do teste anterior: a 1 centavo do corte, agora é empate. */
    @Test
    fun oneCentAroundTheCutoffIsATieRankedByCost() {
        val below = FuelComparator.compare(prices(ethanol = 4190, regular = 6000), round) as Comparison.Tie
        val above = FuelComparator.compare(prices(ethanol = 4210, regular = 6000), round) as Comparison.Tie

        assertEquals(Fuel.ETHANOL, below.ranking.first().fuel)
        assertEquals(Fuel.REGULAR, above.ranking.first().fuel)
    }

    @Test
    fun consumptionsThatAreNotPositiveAreTreatedAsAbsent() {
        val vehicle = round.copy(consumption = Consumption.of(ethanol = -1.0, gasoline = 0.0))

        assertEquals(
            Comparison.MissingConsumption(FuelType.ETHANOL),
            FuelComparator.compare(prices(ethanol = 4000, regular = 6000), vehicle)
        )
    }

    @Test
    fun ratioUsesRegularAndFallsBackToPremium() {
        assertEquals(0.8, FuelComparator.ethanolRatio(prices(ethanol = 4000, regular = 5000, premium = 8000))!!, 1e-9)
        assertEquals(0.5, FuelComparator.ethanolRatio(prices(ethanol = 4000, premium = 8000))!!, 1e-9)
        assertNull(FuelComparator.ethanolRatio(prices(ethanol = 4000)))
        assertNull(FuelComparator.ethanolRatio(prices(regular = 5000)))
    }

    private fun surcharge(regular: Int, premium: Int, tolerance: Double, ethanol: Int = 5000): Double? {
        val prices = prices(ethanol = ethanol, regular = regular, premium = premium)
        return FuelComparator.premiumSurcharge(prices, FuelComparator.compare(prices, round), tolerance)
    }

    @Test
    fun premiumSurchargeOnlyWithinTolerance() {
        assertEquals(0.10, surcharge(6000, 6100, FuelRules.DEFAULT_PREMIUM_TOLERANCE)!!, 1e-9)
        assertEquals(0.15, surcharge(6000, 6150, FuelRules.DEFAULT_PREMIUM_TOLERANCE)!!, 1e-9)
        assertEquals(0.35, surcharge(6000, 6350, 0.35f.toDouble())!!, 1e-9)
        assertNull(surcharge(6000, 6151, FuelRules.DEFAULT_PREMIUM_TOLERANCE))
        assertNull(surcharge(6000, 6000, FuelRules.DEFAULT_PREMIUM_TOLERANCE))
    }

    @Test
    fun premiumSurchargeOnlyWhenRegularWins() {
        // Etanol vence.
        assertNull(surcharge(6000, 6100, 0.15, ethanol = 3000))
        // Empate.
        assertNull(surcharge(6000, 6100, 0.15, ethanol = 4200))
        // Aditivada vence.
        assertNull(surcharge(6100, 6000, 0.15))
    }
}
