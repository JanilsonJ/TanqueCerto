package com.tanquecerto.app

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.util.Log
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import androidx.core.content.ContextCompat
import com.tanquecerto.app.data.LastReadingStore
import com.tanquecerto.app.data.MonitoredAppsStore
import com.tanquecerto.app.data.SettingsStore
import com.tanquecerto.app.data.Subscription
import com.tanquecerto.app.data.VehicleStore
import com.tanquecerto.app.data.history.HistoryRepository
import com.tanquecerto.app.domain.ScreenParser
import com.tanquecerto.app.domain.ScreenReading
import com.tanquecerto.app.overlay.AccessibilityTextReader
import com.tanquecerto.app.overlay.AppWindows
import com.tanquecerto.app.overlay.FloatingButtonController
import com.tanquecerto.app.overlay.Presence
import com.tanquecerto.app.overlay.ResultCardController
import com.tanquecerto.app.overlay.createScreenSampler
import com.tanquecerto.app.overlay.frontApp
import com.tanquecerto.app.overlay.startForm
import com.tanquecerto.app.overlay.startOverOtherApp
import com.tanquecerto.app.ui.common.Formatters
import com.tanquecerto.app.ui.expenses.RefuelActivity
import com.tanquecerto.app.ui.expenses.RefuelPrefill
import com.tanquecerto.app.ui.onboarding.OnboardingActivity
import com.tanquecerto.app.ui.vehicle.FormStep
import com.tanquecerto.app.ui.vehicle.VehicleFormActivity

/**
 * Eventos de acessibilidade, app na frente e ciclo de vida do widget. A árvore de outro app só é
 * percorrida por [readAndShow], chamado apenas pelo toque no botão ou em "Ler de novo".
 */
class FuelCalculatorAccessibilityService : AccessibilityService(), ResultCardController.Host {

    /** O que existe enquanto o serviço está conectado. */
    private class Widget(
        val button: FloatingButtonController,
        val card: ResultCardController,
        val subscriptions: List<Subscription>
    )

    private val settings by lazy { SettingsStore.from(this) }
    private val vehicles by lazy { VehicleStore.from(this) }
    private val sampler by lazy { createScreenSampler(this) }
    private val monitoredApps by lazy { MonitoredAppsStore.from(this) }
    private val appWindows = AppWindows()
    private var widget: Widget? = null
    private var presence = Presence()
    private var monitoredPackages: Set<String> = emptySet()

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            // As janelas do serviço apareceriam sobre a tela de bloqueio.
            if (intent.action == Intent.ACTION_SCREEN_OFF) removeWindows() else refreshPresence()
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        disconnect()
        connected = this
        widget = createWidget()
        monitoredPackages = monitoredApps.selected()
        val screenChanges = IntentFilter(Intent.ACTION_SCREEN_OFF).apply { addAction(Intent.ACTION_USER_PRESENT) }
        ContextCompat.registerReceiver(this, screenReceiver, screenChanges, ContextCompat.RECEIVER_NOT_EXPORTED)
        AccessibilityAccess.notifyServiceChanged()
        returnToAppAfterActivation()
        refreshPresence()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return
        val learned = appWindows.learn(event)
        // Conteúdo mudando numa janela já conhecida não muda o app na frente, e chega o tempo todo.
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED && !learned) return
        refreshPresence()
    }

    /** Pede para calar o retorno ao usuário, o que este serviço não emite; qualquer app pode pedir. */
    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        disconnect()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        disconnect()
        super.onDestroy()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        widget?.button?.rebuild()
        widget?.card?.rebuild()
    }

    override fun onReadAgain() = readAndShow()

    override fun onRegisterCar() = openForm(VehicleFormActivity.intent(this))

    override fun onEditCar(vehicleId: String) =
        openForm(VehicleFormActivity.intent(this, vehicleId, FormStep.CONSUMPTION))

    override fun onRefuel(prefill: RefuelPrefill) {
        widget?.card?.close()
        open { startOverOtherApp(RefuelActivity.newIntent(this, prefill)) }
    }

    override fun onCardClosed(byUser: Boolean) {
        syncButton()
        if (byUser) widget?.button?.takeAccessibilityFocus()
    }

    private fun createWidget(): Widget {
        val windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        val button = FloatingButtonController(this, windowManager, settings, ::readAndShow, ::hideButton)
        val history = HistoryRepository.from(this)
        history.deleteExpiredPriceReadings(System.currentTimeMillis())
        val card = ResultCardController(
            this, windowManager, settings, vehicles, LastReadingStore.from(this), history, this
        )
        button.showsNoCarDot = vehicles.getVehicles().isEmpty()
        var theme = settings.theme
        val subscriptions = listOf(
            vehicles.observe {
                button.showsNoCarDot = vehicles.getVehicles().isEmpty()
                card.render()
            },
            settings.observe {
                if (settings.theme == theme) {
                    card.render()
                } else {
                    theme = settings.theme
                    button.rebuild()
                    card.rebuild()
                }
            },
            monitoredApps.observe {
                monitoredPackages = monitoredApps.selected()
                refreshPresence()
            }
        )
        return Widget(button, card, subscriptions)
    }

    /** Pode ser chamado mais de uma vez: `onUnbind` e `onDestroy` passam por aqui. */
    private fun disconnect() {
        val current = widget ?: return
        removeWindows()
        widget = null
        presence = Presence()
        current.subscriptions.forEach(Subscription::cancel)
        unregisterReceiver(screenReceiver)
        if (connected === this) connected = null
        AccessibilityAccess.notifyServiceChanged()
    }

    private fun removeWindows() {
        widget?.card?.close()
        widget?.button?.hide()
    }

    private fun isMonitored(appPackage: String): Boolean =
        appPackage.startsWith(POSTOAKI_PACKAGE_PREFIX) || appPackage in monitoredPackages

    /** Não pede conteúdo de janela nenhuma: o pacote de cada uma vem dos eventos. */
    private fun refreshPresence() {
        val current = widget ?: return
        val front = frontApp(appWindows.snapshot(windows), presence.appPackage, ::isMonitored)
        val next = presence.after(front)
        val left = next.appPackage != presence.appPackage
        presence = next
        if (left) current.card.close()
        syncButton()
    }

    private fun syncButton() {
        val current = widget ?: return
        // Só pergunta pelo bloqueio com algo a mostrar: os eventos chegam o tempo todo.
        if (!presence.wantsButton && !current.card.isOpen) {
            current.button.hide()
            return
        }
        val locked = (getSystemService(KEYGUARD_SERVICE) as KeyguardManager).isKeyguardLocked
        if (locked) current.card.close()
        if (presence.wantsButton && !current.card.isOpen && !locked) {
            current.button.show()
        } else {
            current.button.hide()
        }
    }

    private fun hideButton() {
        presence = presence.hideButton()
        syncButton()
    }

    /** Único caminho que percorre a árvore de acessibilidade; só roda depois de um toque. */
    private fun readAndShow() {
        val current = widget ?: return
        val target = presence.appPackage ?: return
        current.card.show(readScreen(target), target)
        syncButton()
    }

    /** `null` quando a tela não pôde ser lida. */
    private fun readScreen(target: String): ScreenReading? = try {
        // Só a janela do app monitorado: o cartão também é uma janela e pode ser a ativa.
        val root = appWindows.rootOf(windows, target)
            ?: rootInActiveWindow?.takeIf { it.packageName?.toString() == target }
        root?.let(AccessibilityTextReader::read)?.let { texts ->
            val reading = ScreenParser.parse(texts)
            if (settings.detailedLogging) {
                logPrices(reading)
                sampler.save(target, texts, reading)
            }
            reading
        }
    } catch (error: RuntimeException) {
        // A árvore é de outro app e pode mudar durante a leitura.
        Log.w(LOG_TAG, "Falha ao ler a tela", error)
        null
    }

    private fun logPrices(reading: ScreenReading) {
        val prices = reading.quotes.entries.joinToString { (fuel, quotes) ->
            val values = quotes.joinToString("/") { quote ->
                listOfNotNull(quote.regularPrice, quote.promoPrice)
                    .joinToString("+", transform = Formatters::priceValue)
            }
            "$fuel=$values"
        }
        Log.i(PARSER_TAG, "Preços identificados: $prices")
    }

    /**
     * Traz a pessoa de volta das configurações quando a ativação partiu do app. O destino é a tela de
     * ativação: ela vem para a frente sem as do Android por cima, vê o widget ligado e se encerra,
     * revelando a tela de onde foi aberta.
     */
    private fun returnToAppAfterActivation() {
        val elapsed = System.currentTimeMillis() - settings.activationRequestedAt
        if (elapsed !in 0..ACTIVATION_RETURN_WINDOW_MS) return
        settings.activationRequestedAt = 0L
        // SINGLE_TOP: sem ele o CLEAR_TOP trocaria a tela por uma nova.
        val activation = Intent(this, OnboardingActivity::class.java).addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        )
        open { startActivity(activation) }
    }

    private fun openForm(form: Intent) {
        widget?.card?.close()
        open { startForm(form) }
    }

    private fun open(start: () -> Unit) {
        try {
            start()
        } catch (error: RuntimeException) {
            Log.e(LOG_TAG, "Falha ao abrir o app", error)
        }
    }

    companion object {
        /** Instância ligada pelo Android, usada pelo app para desligar o próprio serviço. */
        private var connected: FuelCalculatorAccessibilityService? = null

        /** Desliga o serviço nas configurações do Android; religar exige o usuário. */
        fun disable(): Boolean {
            val service = connected ?: return false
            connected = null
            service.disableSelf()
            AccessibilityAccess.notifyServiceChanged()
            return true
        }

        const val POSTOAKI_PACKAGE_PREFIX = "com.coffeeincode.postoaki."

        /** Só com o registro detalhado ligado, e só com preços. */
        private const val PARSER_TAG = "FUEL_PARSER"
        private const val LOG_TAG = "TanqueCerto"
        private const val ACTIVATION_RETURN_WINDOW_MS = 10 * 60_000L
    }
}
