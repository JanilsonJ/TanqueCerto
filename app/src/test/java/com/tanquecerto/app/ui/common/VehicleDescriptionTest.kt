package com.tanquecerto.app.ui.common

import com.tanquecerto.app.R
import com.tanquecerto.app.domain.CarColor
import com.tanquecerto.app.domain.VehicleBody
import org.junit.Assert.assertEquals
import org.junit.Test

class VehicleDescriptionTest {

    @Test
    fun colorAgreesWithTheBodyGender() {
        assertEquals(R.string.car_color_red, CarColor.RED.nameRes(VehicleBody.HATCH))
        assertEquals(R.string.car_color_red_feminine, CarColor.RED.nameRes(VehicleBody.PICKUP))
        assertEquals(R.string.car_color_white_feminine, CarColor.WHITE.nameRes(VehicleBody.WAGON))
        assertEquals(R.string.car_color_black_feminine, CarColor.BLACK.nameRes(VehicleBody.MINIVAN))
        assertEquals(R.string.car_color_black, CarColor.BLACK.nameRes(VehicleBody.SEDAN))
        assertEquals(R.string.car_color_blue, CarColor.BLUE.nameRes(VehicleBody.PICKUP))
        assertEquals(R.string.car_color_red_feminine, CarColor.RED.nameRes(VehicleBody.SCOOTER))
    }
}
