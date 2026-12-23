package com.tanquecerto.app.overlay

import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.WindowInsets
import android.view.WindowManager
import android.view.accessibility.AccessibilityManager
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import com.tanquecerto.app.R
import com.tanquecerto.app.data.LastReading
import com.tanquecerto.app.data.LastReadingStore
import com.tanquecerto.app.data.SettingsStore
import com.tanquecerto.app.data.Subscription
import com.tanquecerto.app.data.VehicleStore
import com.tanquecerto.app.data.history.HistoryRepository
import com.tanquecerto.app.data.history.HistoryResult
import com.tanquecerto.app.domain.ScreenReading
import com.tanquecerto.app.domain.engineOrFlex
import com.tanquecerto.app.domain.history.PriceReading
import com.tanquecerto.app.ui.expenses.RefuelPrefill
import java.time.ZoneId

/** A janela do cartão: onde fica, quando aceita foco, quando fecha sozinha e com que tema. */
internal class ResultCardController(
    private val context: Context,
    private val windowManager: WindowManager,
    private val settings: SettingsStore,
    private val vehicles: VehicleStore,
    private val lastReading: LastReadingStore,
    private val history: HistoryRepository,
    private val host: Host
) {
    /** O que só o serviço pode fazer. */
    interface Host {
        fun onReadAgain()

        fun onRegisterCar()

        fun onEditCar(vehicleId: String)

        fun onRefuel(prefill: RefuelPrefill)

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
    private var session: CardSession? = null
    private var appPackage: String? = null
    private var remembered: LastReading? = null
    private var readAtMillis = 0L

    /** Os preços já lidos no mesmo app; `null` até chegarem do banco. */
    private var pastPrices: List<PriceReading>? = null
    private var pastPricesRequest: Subscription? = null
    private var fingerDown = false
    private var keyboardPending = false

    val isOpen: Boolean get() = shown != null

    /** Mostra o resultado de uma leitura; com o cartão aberto, substitui a anterior. */
    fun show(reading: ScreenReading?, fromPackage: String) {
        saveSession()
        session = CardSession(reading)
        appPackage = fromPackage
        readAtMillis = System.currentTimeMillis()
        remembered = null
        rememberPrices()
        loadPastPrices(fromPackage)
        if (shown != null) {
            render()
            return
        }
        val created = create() ?: return forget()
        accessibility.addTouchExplorationStateChangeListener(screenReaderListener)
        shown = created
        render()
        created.card.takeAccessibilityFocusOnTitle()
    }

    fun close(byUser: Boolean = false) {
        val closing = shown ?: return
        setFocusable(closing, false)
        forget()
        accessibility.removeTouchExplorationStateChangeListener(screenReaderListener)
        closing.card.listener = null
        closing.window.remove()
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
            widgetState(current, vehicles.getVehicles(), vehicles.getSelectedVehicle(), tolerance, record())
        )
        setFocusable(views, views.card.hasTextField)
        showPendingKeyboard()
        restartAutoClose()
    }

    private fun record(): ReadingRecord? {
        val from = appPackage ?: return null
        val past = pastPrices ?: return null
        return ReadingRecord(from, readAtMillis, past, ZoneId.systemDefault())
    }

    private fun loadPastPrices(from: String) {
        pastPricesRequest?.cancel()
        pastPrices = null
        pastPricesRequest = history.loadPriceReadings(from) { result ->
            when (result) {
                is HistoryResult.Success -> {
                    pastPrices = result.value
                    render()
                }
                // Já foi registrada; sem o histórico, o cartão só não diz se o preço está bom.
                is HistoryResult.Failure -> Unit
            }
        }
    }

    /** A comparação também espera o fim da sessão: gravar a cada correção viraria várias linhas de uma leitura. */
    private fun saveSession() {
        savePriceReadings()
        if (changedElsewhere(remembered, lastReading.get())) return
        currentReading()?.let { history.saveComparison(it, vehicles.getSelectedVehicle()) }
    }

    /**
     * Só no fim da sessão: até lá, a pessoa ainda pode corrigir um preço mal lido ou trocar o
     * promocional pelo normal, e o que ela descartou não deve entrar na média.
     */
    private fun savePriceReadings() {
        val from = appPackage ?: return
        val prices = session?.pricesFromScreen(vehicles.getSelectedVehicle().engineOrFlex).orEmpty()
        if (prices.isEmpty()) return
        history.savePriceReadings(prices.map { (fuel, price) -> PriceReading(from, fuel, price, readAtMillis) })
    }

    /** Encerrar a sessão é gravá-la e soltá-la: quem fechar de novo não encontra o que gravar. */
    private fun forget() {
        saveSession()
        handler.removeCallbacks(autoClose)
        pastPricesRequest?.cancel()
        pastPricesRequest = null
        pastPrices = null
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
        params.windowAnimations = R.style.Animation_TanqueCerto_WidgetCard
        val window = OverlayWindow(windowManager, container, params)
        return if (window.add()) Shown(container, card, window) else null
    }

    private fun back() {
        if (session?.canGoBack == true) apply(CardEvent.Back) else close(byUser = true)
    }

    private fun apply(event: CardEvent) {
        val current = session ?: return
        session = current.reduce(event, vehicles.getSelectedVehicle().engineOrFlex)
        rememberPrices()
        render()
    }

    private fun rememberPrices() {
        val reading = currentReading() ?: return
        if (reading == remembered) return
        remembered = reading
        lastReading.save(reading)
    }

    /**
     * Os preços da sessão, com as correções. A hora é a da leitura, na última leitura e na comparação:
     * é por ela que a gaveta, ao mudar só o cashback, encontra a comparação já guardada.
     */
    private fun currentReading(): LastReading? =
        session?.pricesToRemember(vehicles.getSelectedVehicle().engineOrFlex)
            ?.let { LastReading(it.prices, readAtMillis, appPackage, it.source) }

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

    private inner class CardListener : FuelWidgetView.Listener {
        override fun onEvent(event: CardEvent) = apply(event)

        override fun onReadAgain() = host.onReadAgain()

        override fun onClose() = close(byUser = true)

        override fun onCarChosen(vehicleId: String) = vehicles.select(vehicleId)

        override fun onRegisterCar() = host.onRegisterCar()

        override fun onEditCar(vehicleId: String) = host.onEditCar(vehicleId)

        override fun onRefuel(prefill: RefuelPrefill) = host.onRefuel(prefill)

        override fun onTouchChanged(touching: Boolean) {
            fingerDown = touching
            restartAutoClose()
        }
    }

    private companion object {
        const val IDLE_FLAGS = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
    }
}
