package com.tanquecerto.app.overlay

import android.animation.ValueAnimator
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.WindowInsets
import android.view.WindowManager
import android.view.accessibility.AccessibilityManager
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import com.tanquecerto.app.R
import com.tanquecerto.app.data.LastReading
import com.tanquecerto.app.data.LastReadingStore
import com.tanquecerto.app.data.SettingsStore
import com.tanquecerto.app.data.VehicleStore
import com.tanquecerto.app.domain.ScreenReading

/** A janela do cartão: onde fica, quando aceita foco, quando fecha sozinha e com que tema. */
internal class ResultCardController(
    private val context: Context,
    private val windowManager: WindowManager,
    private val settings: SettingsStore,
    private val vehicles: VehicleStore,
    private val lastReading: LastReadingStore,
    private val host: Host
) {
    /** O que só o serviço pode fazer. */
    interface Host {
        fun onReadAgain()

        fun onRegisterCar()

        fun onEditCar(vehicleId: String)

        /** [byUser] quando a pessoa continua no app do posto: fechou o cartão ou o tempo acabou. */
        fun onCardClosed(byUser: Boolean)
    }

    private class Shown(
        val container: CardContainer,
        val card: FuelWidgetView,
        val window: OverlayWindow
    )

    private val handler = Handler(Looper.getMainLooper())
    private val accessibility = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
    private val keyboard = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
    private val autoClose = Runnable { close(byUser = true) }
    private val screenReaderListener =
        AccessibilityManager.TouchExplorationStateChangeListener { restartAutoClose() }

    private var shown: Shown? = null
    private var leaving: Shown? = null
    private var session: CardSession? = null
    private var appPackage: String? = null
    private var remembered: RememberedPrices? = null
    private var fingerDown = false
    private var keyboardPending = false

    val isOpen: Boolean get() = shown != null

    /** Mostra o resultado de uma leitura; com o cartão aberto, substitui a anterior. */
    fun show(reading: ScreenReading?, fromPackage: String) {
        session = CardSession(reading)
        appPackage = fromPackage
        remembered = null
        rememberPrices()
        if (shown != null) {
            render()
            return
        }
        removeLeaving()
        val created = create() ?: return forget()
        accessibility.addTouchExplorationStateChangeListener(screenReaderListener)
        shown = created
        render()
        enter(created.card)
    }

    fun close(animated: Boolean = true, byUser: Boolean = false) {
        if (!animated) removeLeaving()
        val closing = shown ?: return
        setFocusable(closing, false)
        forget()
        accessibility.removeTouchExplorationStateChangeListener(screenReaderListener)
        closing.card.listener = null
        leaving = closing
        if (animated && ValueAnimator.areAnimatorsEnabled()) {
            closing.card.animate()
                .alpha(0f)
                .translationY(-slide())
                .setDuration(EXIT_MILLIS)
                .setInterpolator(AccelerateInterpolator())
                .withEndAction(::removeLeaving)
        } else {
            removeLeaving()
        }
        host.onCardClosed(byUser)
    }

    /** Tema, rotação ou tamanho de tela mudaram: views novas, mesmo estado. */
    fun rebuild() {
        val old = shown ?: return
        setFocusable(old, false)
        old.card.listener = null
        shown = null
        old.window.remove()
        fingerDown = false
        val created = create()
        if (created == null) {
            forget()
            accessibility.removeTouchExplorationStateChangeListener(screenReaderListener)
            host.onCardClosed(byUser = false)
            return
        }
        shown = created
        render()
        created.card.takeAccessibilityFocusOnTitle()
    }

    /** Redesenha com os carros e ajustes de agora. */
    fun render() {
        val views = shown ?: return
        val current = session ?: return
        val tolerance = settings.premiumGasolineTolerance.takeIf { settings.premiumWarningEnabled }
        views.card.render(
            widgetState(current, vehicles.getVehicles(), vehicles.getSelectedVehicle(), tolerance)
        )
        setFocusable(views, views.card.hasTextField)
        showPendingKeyboard()
        restartAutoClose()
    }

    private fun forget() {
        handler.removeCallbacks(autoClose)
        shown = null
        session = null
        appPackage = null
        fingerDown = false
        keyboardPending = false
    }

    private fun create(): Shown? {
        val themed = context.themedForOverlay(settings.theme)
        val area = windowManager.usableArea(context)
        val resources = themed.resources
        val margin = resources.getDimensionPixelSize(R.dimen.widget_margin_horizontal)
        val cardWidth = FuelWidgetView.widthFor(themed, area.width)

        val container = CardContainer(themed, onBack = ::back, onFocusGained = ::showPendingKeyboard)
        container.setPadding(margin, resources.getDimensionPixelSize(R.dimen.widget_margin_top), margin, margin)
        val card = FuelWidgetView(themed)
        card.listener = CardListener()
        container.addView(
            card,
            FrameLayout.LayoutParams(cardWidth, FrameLayout.LayoutParams.WRAP_CONTENT)
        )

        val params = overlayParams(cardWidth + 2 * margin, WindowManager.LayoutParams.WRAP_CONTENT, IDLE_FLAGS)
        params.x = area.left + (area.width - params.width) / 2
        params.y = area.top
        @Suppress("DEPRECATION") // A troca indicada é por insets de Activity; a janela do serviço não é uma.
        params.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        val window = OverlayWindow(windowManager, container, params)
        return if (window.add()) Shown(container, card, window) else null
    }

    private fun back() {
        if (session?.canGoBack == true) apply(CardEvent.Back) else close(byUser = true)
    }

    private fun apply(event: CardEvent) {
        val current = session ?: return
        session = current.reduce(event)
        rememberPrices()
        render()
    }

    private fun rememberPrices() {
        val prices = session?.pricesToRemember ?: return
        if (prices == remembered) return
        remembered = prices
        lastReading.save(LastReading(prices.prices, System.currentTimeMillis(), appPackage, prices.source))
    }

    /** Focável só com campo: assim o teclado e o voltar continuam sendo do app do posto. */
    private fun setFocusable(views: Shown, focusable: Boolean) {
        val params = views.window.params
        val isFocusable = params.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE == 0
        if (focusable == isFocusable) return
        if (focusable) {
            params.flags = params.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
        } else {
            keyboard.hideSoftInputFromWindow(views.container.windowToken, 0)
            params.flags = params.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        }
        // Com o teclado aberto, a janela termina acima dele e o cartão rola.
        if (Build.VERSION.SDK_INT >= 30) {
            params.fitInsetsTypes = if (focusable) WindowInsets.Type.ime() else 0
        }
        keyboardPending = focusable
        views.container.handlesBack = focusable
        views.window.update()
    }

    /** O teclado só abre para uma janela que já recebeu o foco. */
    private fun showPendingKeyboard() {
        val views = shown ?: return
        if (!keyboardPending || !views.container.hasWindowFocus()) return
        keyboardPending = false
        // Sem atraso: só depois desta mensagem o Android passa o foco da janela ao teclado.
        views.container.post {
            views.card.keyboardTarget?.let { keyboard.showSoftInput(it, 0) }
        }
    }

    private fun restartAutoClose() {
        handler.removeCallbacks(autoClose)
        val views = shown ?: return
        autoCloseDelay(
            enabled = settings.autoCollapse,
            hasTextField = views.card.hasTextField,
            fingerDown = fingerDown,
            screenReader = accessibility.isTouchExplorationEnabled
        )?.let { handler.postDelayed(autoClose, it) }
    }

    /** O foco do leitor de tela só depois de o cartão estar visível por inteiro. */
    private fun enter(card: FuelWidgetView) {
        if (!ValueAnimator.areAnimatorsEnabled()) {
            card.takeAccessibilityFocusOnTitle()
            return
        }
        card.alpha = 0f
        card.translationY = -slide()
        card.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(ENTER_MILLIS)
            .setInterpolator(DecelerateInterpolator())
            .withEndAction { card.takeAccessibilityFocusOnTitle() }
    }

    private fun slide(): Float = context.resources.getDimension(R.dimen.widget_card_slide)

    private fun removeLeaving() {
        val views = leaving ?: return
        leaving = null
        views.card.animate().cancel()
        views.window.remove()
    }

    private inner class CardListener : FuelWidgetView.Listener {
        override fun onEvent(event: CardEvent) = apply(event)

        override fun onReadAgain() = host.onReadAgain()

        override fun onClose() = close(byUser = true)

        override fun onCarChosen(vehicleId: String) = vehicles.select(vehicleId)

        override fun onRegisterCar() = host.onRegisterCar()

        override fun onEditCar(vehicleId: String) = host.onEditCar(vehicleId)

        override fun onTouchChanged(touching: Boolean) {
            fingerDown = touching
            restartAutoClose()
        }
    }

    private companion object {
        const val ENTER_MILLIS = 180L
        const val EXIT_MILLIS = 120L
        const val IDLE_FLAGS = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
    }
}
