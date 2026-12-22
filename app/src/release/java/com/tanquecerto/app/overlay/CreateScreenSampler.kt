package com.tanquecerto.app.overlay

import android.content.Context

/** A versão final não guarda texto de tela em hipótese nenhuma: nem o código para isso vai nela. */
@Suppress("UNUSED_PARAMETER") // A assinatura é a mesma da versão de desenvolvimento.
internal fun createScreenSampler(context: Context) = ScreenSampler { _, _, _ -> }
