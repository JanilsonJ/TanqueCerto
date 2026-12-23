package com.tanquecerto.app.overlay

import com.tanquecerto.app.data.LastReading

/**
 * Outra tela mudou a leitura do cartão depois de ele a guardar, como a gaveta ao pôr só o cashback: a
 * hora continua a mesma, e a comparação que ela gravou é a que vale. Corrigir o cartão guarda de novo,
 * e aí a [stored] volta a ser a dele.
 *
 * @param byCard o que o cartão guardou por último; `null` se ainda não guardou nada.
 */
internal fun changedElsewhere(byCard: LastReading?, stored: LastReading?): Boolean =
    byCard != null && stored != null && stored.readAtMillis == byCard.readAtMillis && stored != byCard
