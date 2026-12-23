package com.tanquecerto.app.domain.history

/**
 * Lembrete do tanque de gasolina que a pessoa dispensou. Vale enquanto o último abastecimento e o
 * intervalo forem estes: outro registro ou outra regra é um aviso novo.
 */
data class ReminderDismissal(val lastRefuelId: String, val intervalKm: Int)
