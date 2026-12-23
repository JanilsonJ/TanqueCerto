package com.tanquecerto.app.ui.main

import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewTreeObserver
import android.widget.FrameLayout
import androidx.core.view.updateLayoutParams
import com.tanquecerto.app.R

/**
 * Fundo escurecido com o cartão do menu, seu único filho, logo abaixo do botão que o abriu. O botão é
 * de outra janela, medida à parte e que ainda pode rolar ao ser recriada: a posição é conferida antes
 * de cada desenho das duas.
 */
class HeaderMenuLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {

    /** Fechando, o menu não responde mais, e o toque também não passa para a tela de trás. */
    var closing = false

    /** O botão do cabeçalho. Definir antes de esta view entrar na janela. */
    lateinit var anchor: View

    private val margin = resources.getDimensionPixelSize(R.dimen.screen_margin)
    private val gap = resources.getDimensionPixelSize(R.dimen.menu_gap)
    private val menuWidth = resources.getDimensionPixelSize(R.dimen.menu_width)
    private val headerHeight = resources.getDimensionPixelSize(R.dimen.ds_header_height)

    private var placement: MenuPlacement? = null
    private val anchorSpot = IntArray(2)
    private val ownSpot = IntArray(2)

    private val beforeDraw = ViewTreeObserver.OnPreDrawListener { !placeCard() }
    private val beforeAnchorDraw = ViewTreeObserver.OnPreDrawListener {
        placeCard()
        true
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        viewTreeObserver.addOnPreDrawListener(beforeDraw)
        anchor.viewTreeObserver.addOnPreDrawListener(beforeAnchorDraw)
    }

    override fun onDetachedFromWindow() {
        viewTreeObserver.removeOnPreDrawListener(beforeDraw)
        anchor.viewTreeObserver.removeOnPreDrawListener(beforeAnchorDraw)
        super.onDetachedFromWindow()
    }

    override fun onInterceptTouchEvent(event: MotionEvent): Boolean = closing || super.onInterceptTouchEvent(event)

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        // O cartão cresce a partir do canto junto ao botão.
        val card = getChildAt(0)
        card.pivotX = card.width.toFloat()
        card.pivotY = 0f
    }

    /** Verdadeiro se o cartão mudou de lugar: a janela precisa ser medida de novo antes de desenhar. */
    private fun placeCard(): Boolean {
        if (!isLaidOut) return false
        val areaWidth = width - paddingLeft - paddingRight
        // A tela de trás recriada ainda vai ser medida: até lá, vale onde o botão fica sem rolagem.
        var anchorRight = areaWidth - margin
        var anchorBottom = headerHeight
        if (anchor.isLaidOut) {
            anchor.getLocationOnScreen(anchorSpot)
            getLocationOnScreen(ownSpot)
            anchorRight = anchorSpot[0] + anchor.width - ownSpot[0] - paddingLeft
            anchorBottom = anchorSpot[1] + anchor.height - ownSpot[1] - paddingTop
        }
        val next = menuPlacement(areaWidth, anchorRight, anchorBottom, menuWidth, margin, gap)
        if (next == placement) return false
        placement = next
        getChildAt(0).updateLayoutParams<LayoutParams> {
            width = next.width
            leftMargin = next.left
            topMargin = next.top
        }
        return true
    }
}
