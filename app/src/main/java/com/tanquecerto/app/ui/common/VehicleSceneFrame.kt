package com.tanquecerto.app.ui.common

import kotlin.math.max
import kotlin.math.min

// Unidades da composição do design: um quadro de 160 × 90 com o veículo na rua.

private const val SCENE_WIDTH = 160f
private const val SCENE_HEIGHT = 90f

/** Altura centrada que nunca é cortada: do teto do veículo à sombra. */
private const val SCENE_SAFE_HEIGHT = 76f

/** `ds_car_scene` passa dos lados do quadro, para o cartão largo não ficar com faixas vazias. */
internal const val SCENE_BACKDROP_WIDTH = 272f
internal const val SCENE_BACKDROP_HEIGHT = SCENE_HEIGHT

/** Quanto o fundo passa de cada lado do quadro. */
internal const val SCENE_BACKDROP_MARGIN = (SCENE_BACKDROP_WIDTH - SCENE_WIDTH) / 2

internal const val SCENE_VEHICLE_X = 20f
internal const val SCENE_VEHICLE_Y = 21f
internal const val SCENE_VEHICLE_SCALE = 1.95f

/** Onde o quadro cai dentro da área de desenho: canto (0, 0) em [left], [top], ampliado por [scale]. */
internal data class VehicleSceneFrame(val scale: Float, val left: Float, val top: Float)

/** Preenche a área, mas em cartão largo para de ampliar antes de cortar o veículo. */
internal fun vehicleSceneFrame(width: Float, height: Float): VehicleSceneFrame {
    val scale = max(min(width / SCENE_WIDTH, height / SCENE_SAFE_HEIGHT), height / SCENE_HEIGHT)
    return VehicleSceneFrame(
        scale = scale,
        left = (width - SCENE_WIDTH * scale) / 2,
        top = (height - SCENE_HEIGHT * scale) / 2
    )
}
