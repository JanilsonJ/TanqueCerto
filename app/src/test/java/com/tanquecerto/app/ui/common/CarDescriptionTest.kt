package com.tanquecerto.app.ui.common

import com.tanquecerto.app.R
import com.tanquecerto.app.domain.CarBody
import com.tanquecerto.app.domain.CarColor
import org.junit.Assert.assertEquals
import org.junit.Test

class CarDescriptionTest {

    @Test
    fun colorAgreesWithTheBodyGender() {
        assertEquals(R.string.car_color_red, CarColor.RED.nameRes(CarBody.HATCH))
        assertEquals(R.string.car_color_red_feminine, CarColor.RED.nameRes(CarBody.PICKUP))
        assertEquals(R.string.car_color_white_feminine, CarColor.WHITE.nameRes(CarBody.WAGON))
        assertEquals(R.string.car_color_black_feminine, CarColor.BLACK.nameRes(CarBody.MINIVAN))
        assertEquals(R.string.car_color_black, CarColor.BLACK.nameRes(CarBody.SEDAN))
        assertEquals(R.string.car_color_blue, CarColor.BLUE.nameRes(CarBody.PICKUP))
    }
}
