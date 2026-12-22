package com.tanquecerto.app.ui.common

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// Perfis próprios do app, na mesma área dos carros e na proporção de uma moto de verdade: a roda tem
// perto de um quarto do comprimento, e o chão fica na altura das rodas do carro.

private const val RIM_STROKE = 0.6f
private const val SPOKE_STROKE = 0.7f
private const val SPOKE_START = 1f
private const val HUB_RADIUS = 1.5f
private const val MOTORCYCLE_HALO_STROKE = 1.6f

/** Moto de rua: farol redondo, tanque em gota, motor à vista e escapamento baixo. */
internal val STREET_SHAPE = motorcycleShape(
    wheels = motorcycleWheel(x = 15f, y = 22.5f, radius = 7.4f, tire = 2.1f, spokes = 5) +
        motorcycleWheel(x = 49f, y = 22.5f, radius = 7.4f, tire = 2.1f, spokes = 5),
    layers = listOf(
        // Balança, suporte da placa e amortecedor.
        ShapeLayer(VehiclePart.FRAME, "M49 22.5L38 20.8", stroke = 1.5f),
        ShapeLayer(VehiclePart.FRAME, "M51 11.5l5.3 4.9", stroke = 1.3f),
        ShapeLayer(VehiclePart.METAL, "M46.5 13.5l1.8 7", stroke = 1.3f),
        // Quadro.
        ShapeLayer(VehiclePart.FRAME, "M21.7 8.2l3.8 2.3L27.5 21L38 21.5L40.5 13", stroke = 1.4f),
        // Cilindro com aletas.
        ShapeLayer(VehiclePart.METAL, "M27.8 13h6l1.3 5.5h-6.3z"),
        ShapeLayer(VehiclePart.CREASE, "M28 14.6h6.2M28.4 16.2h6.2", stroke = 0.6f),
        // Escapamento, por trás do motor.
        ShapeLayer(VehiclePart.METAL, "M28.5 15.5c-3 .8-3.7 3.8-3 7.3.5 2.6 2 3.7 4.5 3.7h10", stroke = 1.2f),
        // Motor.
        ShapeLayer(VehiclePart.FRAME, "M27 19.5c0-1.2.8-2 2-2h7.5c2.6 0 4.2 1.6 4.2 3.8s-1.8 3.8-4.2 3.8h-7c-1.5 0-2.5-1-2.5-2.5z"),
        ShapeLayer(VehiclePart.HUB, circlePath(36.3f, 21.3f, 1.6f)),
        // Ponteira do escapamento.
        ShapeLayer(VehiclePart.METAL, "M39.5 25.4l14-3.2c1.5-.3 2.5.2 2.6 1.1s-.6 1.7-2 1.9l-14.3 2.4c-1.5.2-1.8-1.9-.3-2.2z"),
        // Garfo e paralama.
        ShapeLayer(VehiclePart.METAL, "M15 22.5L21.7 8.2", stroke = 1.6f),
        ShapeLayer(VehiclePart.PAINTWORK, "M9.21 15.09A9.4 9.4 0 0 1 22.97 17.52L21.78 18.26A8 8 0 0 0 10.07 16.2z"),
        // Guidão e espelho.
        ShapeLayer(VehiclePart.FRAME, "M21.7 8.2L22.9 4.9L26.8 4.5", stroke = 1.2f),
        ShapeLayer(VehiclePart.FRAME, "M22.9 4.9l.7-2.2", stroke = 0.7f),
        ShapeLayer(VehiclePart.FRAME, "M23.4 2.2l2.4-.2", stroke = 1.6f),
        // Farol.
        ShapeLayer(VehiclePart.PAINTWORK, "M19.3 5.9c2.3 0 4.1 1.6 4.1 3.7s-1.8 3.7-4.1 3.7c-.9 0-1.5-.3-1.9-.8V6.7c.4-.5 1-.8 1.9-.8z"),
        ShapeLayer(VehiclePart.HEADLIGHT, "M18 6.2c-1.6.5-2.5 1.8-2.5 3.4s.9 2.9 2.5 3.4z"),
        // Tanque.
        ShapeLayer(VehiclePart.PAINTWORK, "M25 10.2c1.3-2.2 3.5-3.5 6.3-3.5 2.7 0 4.7 1.1 5.8 3.2l1 2.4-3.8 1.2h-6.3c-2.3 0-3.6-1.2-3-3.3z"),
        // Rabeta e lanterna.
        ShapeLayer(VehiclePart.PAINTWORK, "M38 12.6c5-.1 10-1.3 14.5-3.4l1.8 1c-2.4 2.1-5 3.2-7.8 3.7-1.5 2.3-3.7 3.6-6.7 3.9l-1.3.1z"),
        ShapeLayer(VehiclePart.TAIL_LIGHT, "M53.2 8.9l2 .9-.9 1.7-2.2.5z"),
        // Banco.
        ShapeLayer(VehiclePart.SEAT, "M36 9.2c2.7 1.2 5 1.2 7 .5 2.9-1.1 5.9-1.9 9.2-2.1 1.3-.1 1.7.9.7 1.6-3.9 2.4-8.7 3.6-13.9 3.5-1.6 0-2.5-1-3-3.5z")
    )
)

/** Scooter: rodas pequenas, escudo na frente, piso baixo e motor coberto. */
internal val SCOOTER_SHAPE = motorcycleShape(
    wheels = motorcycleWheel(x = 14.5f, y = 24.2f, radius = 5.7f, tire = 2.1f, spokes = 5) +
        motorcycleWheel(x = 49f, y = 24.2f, radius = 5.7f, tire = 2.1f, spokes = 5),
    layers = listOf(
        // Garfo.
        ShapeLayer(VehiclePart.METAL, "M14.5 24.2L20 12", stroke = 1.6f),
        // Motor e escapamento.
        ShapeLayer(VehiclePart.FRAME, "M38 22.5h6l5 1.7", stroke = 2.4f),
        ShapeLayer(VehiclePart.METAL, "M45.5 21.6h8.3c1.3 0 2.1.7 2.1 1.7s-.8 1.7-2.1 1.7h-8.3z"),
        // Paralama.
        ShapeLayer(VehiclePart.PAINTWORK, "M7.52 20.95A7.7 7.7 0 0 1 21.94 22.21L20.59 22.57A6.3 6.3 0 0 0 8.79 21.54z"),
        // Guidão e espelho.
        ShapeLayer(VehiclePart.FRAME, "M22 8L22.9 4.5L27.2 4.2", stroke = 1.2f),
        ShapeLayer(VehiclePart.FRAME, "M22.9 4.5l.7-2", stroke = 0.7f),
        ShapeLayer(VehiclePart.FRAME, "M23.4 2l2.4-.2", stroke = 1.6f),
        // Escudo, piso e traseira em uma peça só.
        ShapeLayer(VehiclePart.PAINTWORK, "M20.3 5.3c1.7-.3 3.2.5 3.7 2.3l2.9 10.7c.3 1.2.9 1.7 2.2 1.7h6.2c1.6 0 2.3-.7 2.7-2.2l1.3-4.8h14.2c2 .9 2.7 2.6 2.3 4.6l-.9 3.9c-1.4-2.9-3.6-4.3-6.4-4.3-4.3 0-6.9 2.5-7.3 7H27.5c-3.7 0-5.5-1.6-6.4-4.9l-1.4-5.3-3.3-2.6c-.7-.6-.8-1.3-.4-2z"),
        ShapeLayer(VehiclePart.CREASE, "M22.3 8.5l2.9 10.8c.3 1.2 1 1.8 2.2 1.8h8.6", stroke = 0.7f),
        ShapeLayer(VehiclePart.CREASE, "M42 16.8c1.6-1.5 3.8-2.2 6.7-2.2h4", stroke = 0.7f),
        // Farol.
        ShapeLayer(VehiclePart.HEADLIGHT, "M19.2 7.3l-2.7 3.3c-.4.5-.3 1 .1 1.3l2.2 1.6c1-1.7 1.3-3.8 1.2-5.9z"),
        // Banco.
        ShapeLayer(VehiclePart.SEAT, "M38 11.6c1.7-1.7 3.9-2.2 6.3-1.7 3 .6 5.5-.8 8.5-1.1 1.6-.2 2.6.7 2.8 2.2l.1 1.3c0 .7-.3 1-1 1H39.2c-1.3 0-1.9-.9-1.2-1.7z"),
        // Lanterna.
        ShapeLayer(VehiclePart.TAIL_LIGHT, "M55.3 14.3c.9.9 1.2 2.1.9 3.5l-2.7-.6.4-2.9z")
    )
)

/** Trail: suspensão longa, paralama alto, roda dianteira maior e escapamento por cima. */
internal val TRAIL_SHAPE = motorcycleShape(
    wheels = motorcycleWheel(x = 13.5f, y = 22f, radius = 8f, tire = 1.8f, spokes = 8) +
        motorcycleWheel(x = 50f, y = 22.6f, radius = 7.4f, tire = 2f, spokes = 8),
    layers = listOf(
        // Amortecedor, balança e quadro.
        ShapeLayer(VehiclePart.METAL, "M44.5 11.5l1.3 8.5", stroke = 1.4f),
        ShapeLayer(VehiclePart.FRAME, "M50 22.6L38 18.7", stroke = 1.5f),
        ShapeLayer(VehiclePart.FRAME, "M21.8 6.5l3.7 2.5L28 19.5L38 20L40.5 11", stroke = 1.4f),
        // Cilindro com aletas.
        ShapeLayer(VehiclePart.METAL, "M28.5 12.5h6l1.2 4.6h-6.3z"),
        ShapeLayer(VehiclePart.CREASE, "M29 14.2h5.8M29.3 15.6h5.8", stroke = 0.6f),
        // Motor.
        ShapeLayer(VehiclePart.FRAME, "M27 18.3c0-1.1.8-1.9 2-1.9h7c2.5 0 4 1.5 4 3.5s-1.6 3.5-4 3.5h-6.5c-1.5 0-2.5-1-2.5-2.3z"),
        ShapeLayer(VehiclePart.HUB, circlePath(35.8f, 19.9f, 1.5f)),
        // Garfo e paralama.
        ShapeLayer(VehiclePart.METAL, "M13.5 22L21.8 6.5", stroke = 1.7f),
        ShapeLayer(VehiclePart.PAINTWORK, "M6.8 12.3c4.3-3 9-4.2 14.2-3.7l-.8 2.4c-4.4-.3-8.4.4-12.2 2.3-1 .5-2-.4-1.2-1z"),
        // Guidão.
        ShapeLayer(VehiclePart.FRAME, "M21.8 6.5L23.2 3.2L27.3 2.9", stroke = 1.2f),
        // Farol com a máscara.
        ShapeLayer(VehiclePart.PAINTWORK, "M19.8 3l2.3.8 1.1 5.5-3.4.8-3.7-.6c-.5-2.4.9-5 3.7-6.5z"),
        ShapeLayer(VehiclePart.HEADLIGHT, "M17.9 5.1c-1.3 1.3-1.9 2.8-1.7 4.3l2.9.2z"),
        // Tanque com as abas.
        ShapeLayer(VehiclePart.PAINTWORK, "M23.8 9.2c2-2.2 4.6-3.1 7.3-2.7 2.2.3 3.9 1.3 5 2.9l1 2.3-6.2 1.6-2.7 3.9c-2.4-1.3-4-3.2-4.5-5.6z"),
        // Rabeta.
        ShapeLayer(VehiclePart.PAINTWORK, "M38 11.3l19-4.6c.4.7.2 1.2-.4 1.6l-7.1 3.8-7 2.9-3.7.4z"),
        // Escapamento.
        ShapeLayer(VehiclePart.METAL, "M42.5 16.3l11.7-4.6c1.3-.5 2.3 0 2.5.9s-.2 1.7-1.4 2.1l-11.8 4.5c-1.6.6-2.6-2.3-1-2.9z"),
        ShapeLayer(VehiclePart.CREASE, "M45.5 16.8l7.5-2.9", stroke = 0.7f),
        // Banco e lanterna.
        ShapeLayer(VehiclePart.SEAT, "M34.7 8.3c2.8.9 6 .8 9.5.1l11.3-2.3c1-.1 1.3.8.6 1.2-2.2 1.1-5.2 1.9-8.7 2.8-4.3 1.1-8.2 1.8-11 1.6z"),
        ShapeLayer(VehiclePart.TAIL_LIGHT, "M56.3 6.4l2.5.3-.9 1.9-1.9.2z")
    )
)

/** As rodas ficam atrás do resto: garfo, balança e escapamento passam na frente delas. */
private fun motorcycleShape(wheels: List<ShapeLayer>, layers: List<ShapeLayer>) = VehicleShape(
    layers = wheels + layers,
    // Quase tudo na moto é escuro e fino: só a lataria contornada deixaria o resto sumir.
    haloParts = setOf(
        VehiclePart.PAINTWORK, VehiclePart.TIRE, VehiclePart.FRAME, VehiclePart.METAL, VehiclePart.SEAT,
        VehiclePart.HEADLIGHT, VehiclePart.TAIL_LIGHT
    ),
    haloStroke = MOTORCYCLE_HALO_STROKE
)

/** Roda vazada: o pneu e o aro são anéis, e o fundo aparece entre os raios. */
private fun motorcycleWheel(x: Float, y: Float, radius: Float, tire: Float, spokes: Int) = listOf(
    ShapeLayer(VehiclePart.TIRE, circlePath(x, y, radius - tire / 2), tire),
    ShapeLayer(VehiclePart.RIM, circlePath(x, y, radius - tire), RIM_STROKE),
    ShapeLayer(VehiclePart.RIM, spokesPath(x, y, radius - tire, spokes), SPOKE_STROKE),
    ShapeLayer(VehiclePart.HUB, circlePath(x, y, HUB_RADIUS))
)

/** O primeiro raio aponta para cima. */
private fun spokesPath(x: Float, y: Float, length: Float, count: Int): String = (0 until count).joinToString("") {
    val angle = 2 * PI * it / count - PI / 2
    fun point(distance: Float) = "${hundredths(x + distance * cos(angle))} ${hundredths(y + distance * sin(angle))}"
    "M${point(SPOKE_START)}L${point(length)}"
}

private fun hundredths(value: Double): Float = (value * 100).roundToInt() / 100f
