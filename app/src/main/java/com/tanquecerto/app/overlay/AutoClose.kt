package com.tanquecerto.app.overlay

const val AUTO_CLOSE_MILLIS = 15_000L

/**
 * Em quanto tempo o cartão fecha sozinho, contado do último toque; `null` enquanto não deve fechar.
 */
fun autoCloseDelay(
    enabled: Boolean,
    hasTextField: Boolean,
    fingerDown: Boolean,
    screenReader: Boolean
): Long? = AUTO_CLOSE_MILLIS.takeIf { enabled && !hasTextField && !fingerDown && !screenReader }
