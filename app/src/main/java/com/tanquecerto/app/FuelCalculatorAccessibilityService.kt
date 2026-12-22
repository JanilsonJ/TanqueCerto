package com.tanquecerto.app

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import java.util.Locale
import kotlin.math.abs

class FuelCalculatorAccessibilityService : AccessibilityService() {
    private lateinit var windowManager: WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private var floatingButton: View? = null
    private var resultCard: View? = null
    private var resultTimeout: Runnable? = null
    private var temporarilyHidden = false
    private var targetPackages: Set<String> = emptySet()
    private var activePrices = FuelPrices()
    private var vehicles: List<Vehicle> = emptyList()
    private var selectedVehicle: Vehicle? = null
    private var resultParams: WindowManager.LayoutParams? = null
    private var activeTargetPackage: String? = null
    private val settingsStore by lazy { SettingsStore(this) }

    override fun onServiceConnected() {
        super.onServiceConnected()
        connected = this
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        targetPackages = selectedTargetPackages()
        returnToAppAfterActivation()
    }

    /** Traz o usuário de volta das configurações quando a ativação partiu do app. */
    private fun returnToAppAfterActivation() {
        val elapsed = System.currentTimeMillis() - settingsStore.activationRequestedAt
        if (elapsed !in 0..ACTIVATION_RETURN_WINDOW_MS) return
        settingsStore.activationRequestedAt = 0L
        Toast.makeText(this, "Widget ativado", Toast.LENGTH_SHORT).show()
        runCatching {
            startActivity(
                Intent(this, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            )
        }.onFailure { Log.e(TAG, "Falha ao voltar para o app", it) }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return
        targetPackages = selectedTargetPackages()
        val pkg = event.packageName?.toString()
        if (pkg == packageName) return
        val inputMethods = (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager)
            .enabledInputMethodList.map { it.packageName }.toSet()
        if (pkg != null && pkg in inputMethods) return
        val isTarget = pkg?.startsWith(POSTOAKI_PACKAGE_PREFIX) == true || (pkg != null && pkg in targetPackages)
        if (isTarget) {
            activeTargetPackage = pkg
            if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) temporarilyHidden = false
            if (!temporarilyHidden) showFloatingButton()
        } else if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            temporarilyHidden = false
            activeTargetPackage = null
            hideResultCard()
            hideFloatingButton()
        }
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        connected = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        connected = null
        handler.removeCallbacksAndMessages(null)
        hideResultCard()
        hideFloatingButton()
        super.onDestroy()
    }

    private fun showFloatingButton() {
        if (floatingButton != null) return
        val view = LayoutInflater.from(this).inflate(R.layout.layout_floating_widget, null)
        val params = WindowManager.LayoutParams(
            dp(52),
            dp(52),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or if (settingsStore.initialPosition == InitialWidgetPosition.RIGHT) Gravity.END else Gravity.START
            x = dp(16)
            y = dp(92)
        }
        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var dragged = false
        var longPressed = false
        var longPress: Runnable? = null

        view.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    startX = params.x
                    startY = params.y
                    dragged = false
                    longPressed = false
                    longPress = Runnable {
                        longPressed = true
                        temporarilyHidden = true
                        hideFloatingButton()
                        handler.postDelayed({
                            temporarilyHidden = false
                            if (activeTargetPackage != null) {
                                showFloatingButton()
                            }
                        }, 2000)
                    }.also { handler.postDelayed(it, 650) }
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - downX).toInt()
                    val dy = (event.rawY - downY).toInt()
                    if (abs(dx) > dp(6) || abs(dy) > dp(6)) {
                        dragged = true
                        longPress?.let(handler::removeCallbacks)
                        val maxX = (resources.displayMetrics.widthPixels - dp(52)).coerceAtLeast(0)
                        val maxY = (resources.displayMetrics.heightPixels - dp(80)).coerceAtLeast(0)
                        params.x = (startX - dx).coerceIn(0, maxX)
                        params.y = (startY - dy).coerceIn(0, maxY)
                        runCatching { windowManager.updateViewLayout(view, params) }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    longPress?.let(handler::removeCallbacks)
                    if (!dragged && !longPressed) readScreenAndCalculate()
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    longPress?.let(handler::removeCallbacks)
                    true
                }
                else -> true
            }
        }
        floatingButton = view
        runCatching { windowManager.addView(view, params) }
            .onFailure {
                floatingButton = null
                Log.e(TAG, "Falha ao exibir widget", it)
            }
    }

    private fun hideFloatingButton() {
        floatingButton?.let { runCatching { windowManager.removeView(it) } }
        floatingButton = null
    }

    private fun readScreenAndCalculate() {
        try {
            val root = targetAppRoot()
            if (root == null) {
                showResultCard("Não foi possível ler esta tela. Informe os preços manualmente.")
                return
            }
            val texts = mutableListOf<String>()
            try {
                collectTexts(root, texts)
            } finally {
                root.recycle()
            }
            activePrices = ScreenParser.parse(texts)
            if (settingsStore.detailedLogging) Log.i(TAG, "Preços identificados: ${activePrices.allOptions()}")
            showResultCard(
                if (activePrices.isEmpty()) "Não encontrei preços legíveis. Informe manualmente abaixo." else null
            )
        } catch (error: Exception) {
            if (settingsStore.detailedLogging) Log.e(TAG, "Falha ao ler preços da tela", error)
            showResultCard("A leitura falhou. Informe os preços manualmente abaixo.")
        }
    }

    /**
     * Devolve apenas a janela do app monitorado. O cartão de resultado também é uma janela
     * focável do serviço, por isso a janela ativa nem sempre é a do app.
     */
    private fun targetAppRoot(): AccessibilityNodeInfo? {
        val target = activeTargetPackage ?: return null
        return windows.asSequence()
            .filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
            .mapNotNull { it.root }
            .firstOrNull { it.packageName?.toString() == target }
            ?: rootInActiveWindow?.takeIf { it.packageName?.toString() == target }
    }

    private fun collectTexts(node: AccessibilityNodeInfo, out: MutableList<String>) {
        val text = node.text?.toString()?.trim().orEmpty()
        val description = node.contentDescription?.toString()?.trim().orEmpty()
        if (text.isNotBlank()) out += text
        if (description.isNotBlank()) out += description
        for (i in 0 until node.childCount) {
            node.getChild(i)?.let {
                collectTexts(it, out)
                it.recycle()
            }
        }
    }

    private fun showResultCard(message: String?) {
        hideResultCard()
        val themedContext = ContextThemeWrapper(this, R.style.Theme_TanqueCerto)
        val view = LayoutInflater.from(themedContext).inflate(R.layout.layout_fuel_result, null)

        val pricesView = view.findViewById<TextView>(R.id.capturedPrices)
        val recommendationView = view.findViewById<TextView>(R.id.recommendation)
        val detailView = view.findViewById<TextView>(R.id.resultDetail)
        val manualPanel = view.findViewById<View>(R.id.manualPricesPanel)
        val ethanolEdit = view.findViewById<EditText>(R.id.ethanolInput)
        val regularEdit = view.findViewById<EditText>(R.id.regularInput)
        val premiumEdit = view.findViewById<EditText>(R.id.premiumInput)
        val applyButton = view.findViewById<Button>(R.id.applyPricesButton)

        val store = VehicleStore(this)
        vehicles = store.getVehicles()
        selectedVehicle = store.getSelectedVehicle()

        fun populateManualInputs() {
            ethanolEdit.setText(activePrices.ethanol?.let(::formatInputPrice).orEmpty())
            regularEdit.setText(activePrices.regular?.let(::formatInputPrice).orEmpty())
            premiumEdit.setText(activePrices.premium?.let(::formatInputPrice).orEmpty())
        }
        populateManualInputs()
        if (message != null || activePrices.isEmpty()) {
            manualPanel.visibility = View.VISIBLE
        }

        view.findViewById<ImageButton>(R.id.closeResultButton).setOnClickListener { hideResultCard() }
        view.findViewById<ImageButton>(R.id.reloadResultButton).setOnClickListener { readScreenAndCalculate() }
        view.findViewById<ImageButton>(R.id.editPricesButton).setOnClickListener {
            manualPanel.visibility = if (manualPanel.visibility == View.VISIBLE) View.GONE else View.VISIBLE
            if (manualPanel.visibility == View.VISIBLE) populateManualInputs()
            moveResultCard(manualPanel.visibility == View.VISIBLE)
        }

        applyButton.setOnClickListener {
            activePrices = FuelPrices(
                ethanol = parseConsumption(ethanolEdit.text.toString()),
                regular = parseConsumption(regularEdit.text.toString()),
                premium = parseConsumption(premiumEdit.text.toString())
            )
            manualPanel.visibility = View.GONE
            moveResultCard(false)
            render(pricesView, recommendationView, detailView, null)
        }

        view.findViewById<TextView>(R.id.vehicleLabel).setOnClickListener {
            if (vehicles.size < 2) {
                Toast.makeText(this, "Cadastre mais veículos no TanqueCerto para alternar aqui", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val currentIndex = vehicles.indexOfFirst { it.id == selectedVehicle?.id }.coerceAtLeast(0)
            selectedVehicle = vehicles[(currentIndex + 1) % vehicles.size]
            selectedVehicle?.let(store::select)
            render(pricesView, recommendationView, detailView, message)
        }

        val screenWidth = resources.displayMetrics.widthPixels
        val horizontalMargin = dp(12)
        val params = WindowManager.LayoutParams(
            (screenWidth - horizontalMargin * 2).coerceAtLeast(dp(280)),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            x = 0
            anchorResultCard(manualPanel.visibility == View.VISIBLE)
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }
        resultParams = params
        resultCard = view
        runCatching { windowManager.addView(view, params) }
            .onFailure {
                resultCard = null
                Log.e(TAG, "Falha ao exibir resultado", it)
            }
        render(pricesView, recommendationView, detailView, message)
        scheduleAutoCollapse(editing = manualPanel.visibility == View.VISIBLE)
    }

    /** O cartão não se recolhe enquanto o usuário está digitando os preços. */
    private fun scheduleAutoCollapse(editing: Boolean) {
        resultTimeout?.let(handler::removeCallbacks)
        resultTimeout = null
        if (editing || !settingsStore.autoCollapse) return
        resultTimeout = Runnable { hideResultCard() }.also { handler.postDelayed(it, RESULT_AUTO_COLLAPSE_MS) }
    }

    /** O teclado ocupa a parte de baixo da tela: ao editar, o cartão sobe. */
    private fun WindowManager.LayoutParams.anchorResultCard(editing: Boolean) {
        gravity = (if (editing) Gravity.TOP else Gravity.BOTTOM) or Gravity.CENTER_HORIZONTAL
        y = dp(if (editing) 40 else 92)
    }

    private fun moveResultCard(editing: Boolean) {
        scheduleAutoCollapse(editing)
        val view = resultCard ?: return
        val params = resultParams ?: return
        if (!editing) {
            (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(view.windowToken, 0)
        }
        params.anchorResultCard(editing)
        runCatching { windowManager.updateViewLayout(view, params) }
    }

    private fun render(prices: TextView, recommendation: TextView, detail: TextView, message: String?) {
        val vehicle = selectedVehicle
        val result = vehicle?.let { FuelCalculator.recommend(activePrices, it, settingsStore.premiumGasolineTolerance) }
        val winningPrice = when (result?.fuel) {
            "ETANOL COMPENSA", "ETANOL" -> activePrices.ethanol
            "GASOLINA ADITIVADA" -> activePrices.premium ?: activePrices.regular
            "GASOLINA COMUM" -> activePrices.regular ?: activePrices.premium
            else -> null
        }

        recommendation.text = if (message != null && activePrices.isEmpty()) {
            "REVISAR PREÇOS"
        } else {
            result?.fuel?.takeIf(String::isNotBlank)?.let {
                "$it${winningPrice?.let { price -> " • ${formatPrice(price)}" }.orEmpty()}"
            } ?: "Compare os preços"
        }
        recommendation.setTextColor(
            getColor(
                when {
                    message != null && activePrices.isEmpty() -> R.color.secondary
                    result?.fuel?.contains("ETANOL") == true -> R.color.etanolAccent
                    else -> R.color.gasolinaAccent
                }
            )
        )

        viewResultTitle(detail, message, result)
        resultCard?.findViewById<TextView>(R.id.vehicleLabel)?.text =
            vehicle?.let { "${it.name} ▾" } ?: "Cadastre um veículo ▾"
        updateComparisonBar(vehicle, prices)
    }

    private fun updateComparisonBar(vehicle: Vehicle?, pricesView: TextView) {
        val card = resultCard ?: return
        val cutoffLabel = card.findViewById<TextView>(R.id.cutoffLabel)
        val ratioLabel = card.findViewById<TextView>(R.id.ratioLabel)
        val marker = card.findViewById<View>(R.id.cutoffMarker)
        val track = card.findViewById<View>(R.id.comparisonTrack)
        val fill = card.findViewById<View>(R.id.comparisonFill)
        val comparison = card.findViewById<TextView>(R.id.comparisonText)
        val savings = card.findViewById<TextView>(R.id.savingsBadge)

        val gasoline = activePrices.regular ?: activePrices.premium
        val ethanolPrice = activePrices.ethanol
        val cutoff = if (vehicle?.gasolineKmPerLiter != null && vehicle.ethanolKmPerLiter != null && vehicle.gasolineKmPerLiter > 0) {
            vehicle.ethanolKmPerLiter / vehicle.gasolineKmPerLiter
        } else null
        val ratio = if (gasoline != null && gasoline > 0 && ethanolPrice != null) ethanolPrice / gasoline else null

        cutoffLabel.text = cutoff?.let { "Corte: ${formatPercent(it)}" } ?: "Corte: —"
        ratioLabel.text = ratio?.let { "Atual: ${formatPercent(it)}" } ?: ""
        comparison.text = if (ratio != null && cutoff != null) {
            val status = if (ratio <= cutoff) "abaixo" else "acima"
            "Etanol a ${formatPercent(ratio)} da Gasolina ($status do limite de ${formatPercent(cutoff)})"
        } else {
            "Aguardando preços de etanol e gasolina"
        }

        if (ratio != null && cutoff != null && gasoline != null && cutoff > ratio) {
            val savingPerLiter = (cutoff - ratio) * gasoline
            savings.text = "Economia: ${formatPrice(savingPerLiter)}/L"
            savings.setTextColor(getColor(R.color.primary))
            savings.setBackgroundResource(R.drawable.bg_status_pill_active)
        } else {
            savings.text = if (ratio != null && cutoff != null) "Sem economia no etanol" else "Economia: —"
            savings.setTextColor(getColor(R.color.textSecondary))
            savings.setBackgroundResource(R.drawable.bg_vehicle_item)
        }

        val barColor = if (ratio != null && cutoff != null && ratio <= cutoff) {
            getColor(R.color.etanolAccent)
        } else {
            getColor(R.color.gasolinaAccent)
        }
        fill.setBackgroundColor(barColor)

        track.post {
            val width = track.width
            if (width > 0) {
                val start = 0.5
                val end = 1.0
                val markerFraction = cutoff?.let { ((it - start) / (end - start)).coerceIn(0.0, 1.0) } ?: 1.0
                val ratioFraction = ratio?.let { ((it - start) / (end - start)).coerceIn(0.0, 1.0) } ?: 0.0
                (marker.layoutParams as FrameLayout.LayoutParams).also {
                    it.leftMargin = (width * markerFraction).toInt().coerceAtMost(width - dp(2))
                    marker.layoutParams = it
                }
                (fill.layoutParams as FrameLayout.LayoutParams).also {
                    it.width = (width * ratioFraction).toInt()
                    fill.layoutParams = it
                }
            }
        }

        val badgePrices = buildList {
            activePrices.ethanol?.let { add("E ${formatPrice(it)}") }
            activePrices.regular?.let { add("GC ${formatPrice(it)}") }
            activePrices.premium?.let { add("GA ${formatPrice(it)}") }
        }
        pricesView.text = badgePrices.joinToString("  •  ").ifBlank { "Nenhum preço identificado" }
    }

    private fun formatPercent(value: Double) = String.format(Locale("pt", "BR"), "%.1f%%", value * 100)

    private fun formatInputPrice(value: Double) = String.format(Locale.US, "%.2f", value)

    private fun viewResultTitle(detail: TextView, message: String?, result: FuelRecommendation?) {
        val vehicle = selectedVehicle
        val titleView = resultCard?.findViewById<TextView>(R.id.resultTitle)
        if (message != null && activePrices.isEmpty()) {
            titleView?.text = "Leitura automática incompleta"
            detail.text = message
            return
        }
        val title = if (result?.fuel == "ETANOL COMPENSA" && vehicle?.gasolineKmPerLiter != null && vehicle.ethanolKmPerLiter != null && vehicle.gasolineKmPerLiter > 0) {
            val pct = vehicle.ethanolKmPerLiter / vehicle.gasolineKmPerLiter * 100
            String.format(Locale("pt", "BR"), "%.1f%% da autonomia (corte %s: %.1f%%)", pct, vehicle.name, pct)
        } else {
            result?.fuel?.lowercase(Locale("pt", "BR"))?.replaceFirstChar { it.titlecase(Locale("pt", "BR")) }.orEmpty()
        }
        titleView?.text = title.ifBlank { "Compare os preços capturados" }
        val tankSavings = result?.fuel?.let { fuel ->
            val savingPerLiter = when (fuel) {
                "ETANOL COMPENSA" -> {
                    val gasoline = activePrices.regular ?: activePrices.premium
                    val ethanol = activePrices.ethanol
                    if (gasoline != null && ethanol != null && vehicle?.gasolineKmPerLiter != null && vehicle.ethanolKmPerLiter != null && vehicle.gasolineKmPerLiter > 0) {
                        (gasoline * vehicle.ethanolKmPerLiter / vehicle.gasolineKmPerLiter - ethanol).coerceAtLeast(0.0)
                    } else 0.0
                }
                "GASOLINA ADITIVADA" -> ((activePrices.regular ?: 0.0) + settingsStore.premiumGasolineTolerance - (activePrices.premium ?: activePrices.regular ?: 0.0)).coerceAtLeast(0.0)
                else -> 0.0
            }
            if (savingPerLiter > 0) " • Até ${formatPrice(savingPerLiter * settingsStore.defaultTankCapacity)} de economia por tanque de ${settingsStore.defaultTankCapacity} L." else null
        }.orEmpty()
        detail.text = (result?.message ?: "Selecione um veículo para estimar a economia.") + tankSavings
    }

    private fun hideResultCard() {
        resultTimeout?.let(handler::removeCallbacks)
        resultTimeout = null
        resultCard?.let { runCatching { windowManager.removeView(it) } }
        resultCard = null
        resultParams = null
    }

    private fun formatPrice(value: Double) = String.format(Locale("pt", "BR"), "R$ %.2f", value)

    private fun selectedTargetPackages() =
        getSharedPreferences(PREFERENCES, MODE_PRIVATE)
            .getStringSet(TARGET_PACKAGES_KEY, emptySet())
            .orEmpty()
            .toSet()

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    companion object {
        /** Instância ligada pelo Android, usada pelo app para desligar o próprio serviço. */
        private var connected: FuelCalculatorAccessibilityService? = null

        /** Desliga o serviço nas configurações do Android; religar exige o usuário. */
        fun disable(): Boolean {
            val service = connected ?: return false
            connected = null
            service.disableSelf()
            return true
        }

        const val PREFERENCES = "fuel_float_preferences"
        const val TARGET_PACKAGE_KEY = "target_package_name"
        const val TARGET_PACKAGES_KEY = "target_package_names"
        const val POSTOAKI_PACKAGE_PREFIX = "com.coffeeincode.postoaki."
        private const val TAG = "FUEL_PARSER"
        private const val RESULT_AUTO_COLLAPSE_MS = 15_000L
        private const val ACTIVATION_RETURN_WINDOW_MS = 10 * 60_000L
    }
}
