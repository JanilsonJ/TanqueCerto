package com.tanquecerto.app.ui.main

import android.animation.Animator
import android.animation.AnimatorInflater
import android.animation.ValueAnimator
import android.view.View
import androidx.core.animation.doOnEnd
import androidx.core.view.isVisible
import com.tanquecerto.app.R

/**
 * Animação da troca de conteúdo das abas: um esmaece, depois o outro aparece crescendo de leve.
 *
 * Fica fora da transação dos fragments, que ao ser interrompida leva cada animador ao valor final: a
 * aba que ainda entrava apareceria inteira, e a que saiu continuaria transparente.
 */
internal class TabContentMotion {
    private var running = emptyList<Animator>()

    /**
     * [swap] troca os fragments na hora e devolve a view que entra. Sem [leaving], ou com as animações
     * desligadas no Android, a troca é direta.
     */
    fun run(leaving: View?, swap: () -> View?) {
        val alpha = leaving?.alpha ?: FULL
        val scale = leaving?.scaleX ?: FULL
        // Termina a troca anterior antes desta: a aba que saía pode ser a que volta agora.
        running.forEach(Animator::cancel)
        running = emptyList()
        val entering = swap()
        if (leaving == null || entering == null || !ValueAnimator.areAnimatorsEnabled()) return

        // A transação já escondeu a aba que sai: ela só fica à vista até esmaecer.
        leaving.isVisible = true
        leaving.pose(alpha, scale)
        running = listOf(
            animator(R.animator.tab_content_out, leaving) {
                leaving.isVisible = false
                leaving.pose(FULL, FULL)
            },
            animator(R.animator.tab_content_in, entering) { entering.pose(FULL, FULL) }
        )
        running.forEach(Animator::start)
    }

    /** [onEnd] também roda no cancelamento. */
    private fun animator(resource: Int, view: View, onEnd: () -> Unit): Animator =
        AnimatorInflater.loadAnimator(view.context, resource).apply {
            setTarget(view)
            doOnEnd { onEnd() }
        }

    private fun View.pose(alpha: Float, scale: Float) {
        this.alpha = alpha
        scaleX = scale
        scaleY = scale
    }

    private companion object {
        const val FULL = 1f
    }
}
