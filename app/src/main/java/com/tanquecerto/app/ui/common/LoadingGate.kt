package com.tanquecerto.app.ui.common

/**
 * Decide quando um indicador de espera aparece: só depois de [showDelayMillis] e, uma vez visível,
 * por pelo menos [minVisibleMillis]. Não usa relógio próprio: quem chama informa o instante.
 */
class LoadingGate(
    private val showDelayMillis: Long = SHOW_DELAY_MILLIS,
    private val minVisibleMillis: Long = MIN_VISIBLE_MILLIS
) {
    private var loadingSince: Long? = null
    private var shownSince: Long? = null

    val isLoading: Boolean get() = loadingSince != null

    fun setLoading(loading: Boolean, now: Long) {
        if (!loading) loadingSince = null else if (loadingSince == null) loadingSince = now
    }

    /** Aplica o tempo decorrido e diz se o indicador deve estar na tela. */
    fun isVisible(now: Long): Boolean {
        val loading = loadingSince
        val shown = shownSince
        if (loading != null && shown == null && now - loading >= showDelayMillis) {
            shownSince = now
        } else if (loading == null && shown != null && now - shown >= minVisibleMillis) {
            shownSince = null
        }
        return shownSince != null
    }

    /** Em quanto tempo [isVisible] muda sozinho; nulo se nada mais está pendente. */
    fun millisToNextChange(now: Long): Long? {
        val loading = loadingSince
        val shown = shownSince
        val deadline = when {
            loading != null && shown == null -> loading + showDelayMillis
            loading == null && shown != null -> shown + minVisibleMillis
            else -> return null
        }
        return (deadline - now).coerceAtLeast(0)
    }

    companion object {
        const val SHOW_DELAY_MILLIS = 200L
        const val MIN_VISIBLE_MILLIS = 400L
    }
}
