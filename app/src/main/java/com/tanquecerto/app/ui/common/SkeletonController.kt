package com.tanquecerto.app.ui.common

import android.animation.ValueAnimator
import android.os.SystemClock
import android.view.View
import androidx.core.view.isVisible
import com.tanquecerto.app.R

/**
 * Troca entre skeleton, conteúdo e falha respeitando os 200 ms antes de aparecer e os 400 ms mínimos
 * na tela. [skeleton] e [content] ocupam o mesmo lugar (um sobre o outro), para nada pular.
 *
 * @param error o que aparece na falha, com "Tentar de novo" (em geral um [EmptyStateView]).
 * @param loadingAnnouncement o que o leitor de tela diz, como "Carregando lista de carros".
 */
class SkeletonController(
    private val skeleton: View,
    private val content: View,
    private val error: View,
    private val loadingAnnouncement: CharSequence,
    private val loadedAnnouncement: CharSequence = content.context.getString(R.string.ds_list_loaded)
) {
    private val gate = LoadingGate()
    private val refresh = Runnable { render() }
    private var result: View? = null
    private var announced = false
    private var announceLoaded = true

    /** Começa uma carga, inclusive a nova tentativa depois de uma falha. */
    fun showLoading() {
        cancel()
        result = null
        content.visibility = View.INVISIBLE
        error.isVisible = false
        skeleton.contentDescription = loadingAnnouncement
        skeleton.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
        gate.setLoading(true, SystemClock.uptimeMillis())
        render()
    }

    /** Sem [announceLoaded], o conteúdo volta em silêncio: a carga não deu certo. */
    fun showContent(announceLoaded: Boolean = true) {
        this.announceLoaded = announceLoaded
        finish(content)
    }

    fun showError() = finish(error)

    /** Chamar quando a tela for destruída. */
    fun cancel() {
        skeleton.removeCallbacks(refresh)
        skeleton.animate().cancel()
        content.animate().cancel()
        error.animate().cancel()
    }

    private fun finish(target: View) {
        result = target
        gate.setLoading(false, SystemClock.uptimeMillis())
        render()
    }

    private fun render() {
        skeleton.removeCallbacks(refresh)
        val now = SystemClock.uptimeMillis()
        if (gate.isVisible(now)) {
            skeleton.animate().cancel()
            skeleton.alpha = 1f
            skeleton.visibility = View.VISIBLE
            if (!announced) {
                announced = true
                announce(loadingAnnouncement)
            }
        } else {
            val target = result
            if (target == null) skeleton.visibility = View.INVISIBLE else reveal(target)
        }
        gate.millisToNextChange(now)?.let { skeleton.postDelayed(refresh, it) }
    }

    private fun reveal(target: View) {
        val wasShown = skeleton.isVisible
        target.animate().cancel()
        target.visibility = View.VISIBLE
        if (wasShown && ValueAnimator.areAnimatorsEnabled()) {
            target.alpha = 0f
            target.animate().alpha(1f).setDuration(CROSSFADE_MILLIS).start()
            skeleton.animate().alpha(0f).setDuration(CROSSFADE_MILLIS)
                .withEndAction { skeleton.visibility = View.INVISIBLE }
                .start()
        } else {
            target.alpha = 1f
            skeleton.visibility = View.INVISIBLE
        }
        // A falha tem texto próprio, lido pela tela; anunciar que carregou seria mentira.
        if (announced && announceLoaded && target === content) announce(loadedAnnouncement)
        announced = false
    }

    private fun announce(message: CharSequence) {
        // Obsoleto no Android 16, mas é o que fala uma vez só em todas as versões atendidas: região
        // viva não avisa de forma confiável quando a view apenas passa a ser visível.
        @Suppress("DEPRECATION")
        skeleton.announceForAccessibility(message)
    }

    private companion object {
        const val CROSSFADE_MILLIS = 150L
    }
}
