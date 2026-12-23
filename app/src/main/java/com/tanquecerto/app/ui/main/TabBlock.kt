package com.tanquecerto.app.ui.main

/** Bordas do bloco cheio que marca a aba atual, em px. */
internal data class TabBlock(val left: Float, val right: Float) {
    private val center get() = (left + right) / 2

    /**
     * Posição no caminho até [target], com o quanto já andou, de 0 a 1, a borda do lado do destino
     * ([front]) e a outra ([rear]). O bloco estica quando a da frente está adiantada.
     */
    fun toward(target: TabBlock, front: Float, rear: Float): TabBlock {
        val goesRight = target.center > center
        return TabBlock(
            left = between(left, target.left, if (goesRight) rear else front),
            right = between(right, target.right, if (goesRight) front else rear)
        )
    }

    private fun between(from: Float, to: Float, fraction: Float) = from + (to - from) * fraction
}

/** Quanto andou, de 0 a 1, um trecho da animação que dura [duration] e começa em [delay], em ms. */
internal fun phase(elapsed: Float, duration: Long, delay: Long = 0): Float =
    ((elapsed - delay) / duration).coerceIn(0f, 1f)
