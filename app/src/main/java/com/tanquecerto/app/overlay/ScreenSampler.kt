package com.tanquecerto.app.overlay

import com.tanquecerto.app.domain.ScreenReading
import com.tanquecerto.app.domain.reading.ScreenText

/**
 * Recebe cada leitura feita por toque com o registro detalhado ligado, para virar teste do leitor.
 * Cada tipo de build tem o seu `createScreenSampler`: só o de desenvolvimento guarda algo.
 */
internal fun interface ScreenSampler {
    fun save(appPackage: String, texts: List<ScreenText>, reading: ScreenReading)
}
