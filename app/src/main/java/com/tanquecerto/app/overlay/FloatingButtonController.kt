package com.tanquecerto.app.overlay

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import com.tanquecerto.app.R
import com.tanquecerto.app.data.SettingsStore
import kotlin.math.abs
import kotlin.math.roundToInt

/** A janela do botão flutuante e a do alvo de ocultar, que só aparece durante o arraste. */
internal class FloatingButtonController(
    private val context: Context,
    private val windowManager: WindowManager,
    private val settings: SettingsStore,
    private val onTap: () -> Unit,
    private val onHide: () -> Unit
) {
    private class Shown(
        val button: FloatingButtonView,
        val window: OverlayWindow,
        val target: HideTargetView,
        val targetWindow: OverlayWindow
    ) {
        var docking: ValueAnimator? = null
        var docked: Runnable? = null

        fun cancelDock() {
            docking?.cancel()
            docked?.let(button::removeCallbacks)
        }
    }

    private var shown: Shown? = null

    var showsNoCarDot: Boolean = false
        set(value) {
            field = value
            shown?.button?.showsNoCarDot = value
        }

    private val size get() = dimension(R.dimen.widget_button_size) + 2 * dimension(R.dimen.widget_button_shadow)
    private val targetSize get() = dimension(R.dimen.widget_hide_size) + 2 * dimension(R.dimen.widget_hide_padding)

    @SuppressLint("ClickableViewAccessibility") // O ouvinte de arraste chama performClick.
    fun show() {
        if (shown != null) return
        val themed = context.themedForOverlay(settings.theme)
        val area = windowManager.usableArea(context)

        // O alvo é adicionado antes para o botão ficar por cima dele.
        val target = HideTargetView(themed).apply { visibility = View.INVISIBLE }
        val targetParams = overlayParams(targetSize, targetSize, PASSIVE_FLAGS)
        val targetOrigin = targetOrigin(area)
        targetParams.x = targetOrigin.x
        targetParams.y = targetOrigin.y

        val button = FloatingButtonView(themed)
        button.showsNoCarDot = showsNoCarDot
        val params = overlayParams(size, size, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
        val origin = restingOrigin(area)
        params.x = origin.x
        params.y = origin.y

        val views = Shown(
            button,
            OverlayWindow(windowManager, button, params),
            target,
            OverlayWindow(windowManager, target, targetParams)
        )
        button.setOnClickListener { onTap() }
        button.setOnHideAction(onHide)
        button.setOnTouchListener(DragListener(views))
        if (!views.targetWindow.add()) return
        if (!views.window.add()) {
            views.targetWindow.remove()
            return
        }
        shown = views
    }

    /** Devolve ao botão o foco do leitor de tela, quando o cartão é fechado. */
    fun takeAccessibilityFocus() {
        shown?.button?.takeAccessibilityFocusWhenDrawn()
    }

    fun hide() {
        val views = shown ?: return
        shown = null
        views.cancelDock()
        views.window.remove()
        views.targetWindow.remove()
    }

    /** Tema, rotação ou tamanho de tela mudaram. */
    fun rebuild() {
        if (shown == null) return
        hide()
        show()
    }

    private fun restingOrigin(area: ScreenArea): WindowOrigin = buttonOrigin(
        area,
        size,
        dimension(R.dimen.widget_margin_horizontal) - dimension(R.dimen.widget_button_shadow),
        settings.buttonPosition,
        dimension(R.dimen.widget_button_default_bottom)
    )

    private fun targetOrigin(area: ScreenArea) = WindowOrigin(
        area.left + (area.width - targetSize) / 2,
        area.bottom - targetSize - dimension(R.dimen.widget_margin_top)
    )

    private fun dock(views: Shown) {
        val params = views.window.params
        val end = restingOrigin(windowManager.usableArea(context))
        val startX = params.x
        val startY = params.y
        fun moveTo(fraction: Float) {
            params.x = startX + ((end.x - startX) * fraction).roundToInt()
            params.y = startY + ((end.y - startY) * fraction).roundToInt()
            views.window.update()
        }
        if (!ValueAnimator.areAnimatorsEnabled()) {
            moveTo(1f)
            return
        }
        views.docking = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = DOCK_MILLIS
            interpolator = DecelerateInterpolator()
            addUpdateListener { moveTo(it.animatedValue as Float) }
            start()
        }
        // A animação é do processo do serviço, que o aparelho pode congelar: a posição final não
        // depende dela.
        views.docked = Runnable {
            views.docking?.cancel()
            moveTo(1f)
        }.also { views.button.postDelayed(it, DOCK_MILLIS) }
    }

    private fun dimension(id: Int): Int = context.resources.getDimensionPixelSize(id)

    private inner class DragListener(private val views: Shown) : View.OnTouchListener {
        private val slop = ViewConfiguration.get(context).scaledTouchSlop
        private var downX = 0f
        private var downY = 0f
        private var start = WindowOrigin(0, 0)
        private var dragging = false

        @SuppressLint("ClickableViewAccessibility") // Toque sem arraste vira performClick.
        override fun onTouch(view: View, event: MotionEvent): Boolean {
            val params = views.window.params
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    views.cancelDock()
                    downX = event.rawX
                    downY = event.rawY
                    start = WindowOrigin(params.x, params.y)
                    dragging = false
                    view.isPressed = true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downX
                    val dy = event.rawY - downY
                    if (!dragging && (abs(dx) > slop || abs(dy) > slop)) {
                        dragging = true
                        view.isPressed = false
                        views.target.visibility = View.VISIBLE
                    }
                    if (dragging) drag(start.x + dx.roundToInt(), start.y + dy.roundToInt())
                }
                MotionEvent.ACTION_UP -> {
                    view.isPressed = false
                    if (dragging) release() else view.performClick()
                }
                MotionEvent.ACTION_CANCEL -> {
                    view.isPressed = false
                    if (dragging) settle()
                }
            }
            return true
        }

        private fun drag(x: Int, y: Int) {
            val params = views.window.params
            val origin = withinArea(windowManager.usableArea(context), size, x, y)
            params.x = origin.x
            params.y = origin.y
            views.window.update()
            val target = views.targetWindow.params
            views.target.isArmed =
                isOverTarget(origin, size, WindowOrigin(target.x, target.y), targetSize)
        }

        private fun release() {
            if (views.target.isArmed) {
                views.button.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                onHide()
                return
            }
            val params = views.window.params
            val area = windowManager.usableArea(context)
            settings.buttonPosition = droppedPosition(area, size, WindowOrigin(params.x, params.y))
            settle()
        }

        private fun settle() {
            views.target.isArmed = false
            views.target.visibility = View.INVISIBLE
            dock(views)
        }
    }

    private companion object {
        const val DOCK_MILLIS = 200L
        const val PASSIVE_FLAGS = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
    }
}
