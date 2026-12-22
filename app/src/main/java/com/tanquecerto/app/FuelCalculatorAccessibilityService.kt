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
import com.tanquecerto.app.data.ButtonSide
import com.tanquecerto.app.data.LastReading
import com.tanquecerto.app.data.LastReadingStore
import com.tanquecerto.app.data.ReadingSource
import com.tanquecerto.app.data.SettingsStore
import com.tanquecerto.app.data.VehicleStore
import com.tanquecerto.app.ui.main.MainActivity
import com.tanquecerto.app.domain.Comparison
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelComparator
import com.tanquecerto.app.domain.FuelCost
import com.tanquecerto.app.domain.FuelPrices
import com.tanquecerto.app.domain.FuelRules
import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.domain.NumberInput
import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.ScreenParser
import com.tanquecerto.app.domain.ScreenReading
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.ui.common.Formatters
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
    private var readFailed = false
    private var vehicles: List<Vehicle> = emptyList()
    private var selectedVehicle: Vehicle? = null
    private var resultParams: WindowManager.LayoutParams? = null
    private var activeTargetPackage: String? = null
    private val settingsStore by lazy { SettingsStore.from(this) }
    private val vehicleStore by lazy { VehicleStore.from(this) }
    private val lastReadingStore by lazy { LastReadingStore.from(this) }

    override fun onServiceConnected() {
        super.onServiceConnected()
        connected = this
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        targetPackages = selectedTargetPackages()
        AccessibilityAccess.notifyServiceChanged()
        returnToAppAfterActivation()
    }

    /** Traz o usuário de volta das configurações quando a ativação partiu do app. */
    private fun returnToAppAfterActivation() {
        val elapsed = System.currentTimeMillis() - settingsStore.activationRequestedAt
        if (elapsed !in 0..ACTIVATION_RETURN_WINDOW_MS) return
        settingsStore.activationRequestedAt = 0L
        Toast.makeText(this, R.string.widget_enabled, Toast.LENGTH_SHORT).show()
        runCatching {
            startActivity(
                Intent(this, MainActivity::class.java)
                    // SINGLE_TOP: sem ele o CLEAR_TOP recria a tela e a aba e a rolagem se perdem.
                    .addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP
                    )
            )
        }.onFailure { Log.e(LOG_TAG, "Falha ao voltar para o app", it) }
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
        AccessibilityAccess.notifyServiceChanged()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        connected = null
        AccessibilityAccess.notifyServiceChanged()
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
            gravity = Gravity.BOTTOM or when (settingsStore.buttonPosition.side) {
                ButtonSide.LEFT -> Gravity.START
                ButtonSide.RIGHT -> Gravity.END
            }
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
                        updateWindow(view, params)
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
        if (addWindow(view, params)) floatingButton = view
    }

    private fun hideFloatingButton() {
        floatingButton?.let(::removeWindow)
        floatingButton = null
    }

    private fun addWindow(view: View, params: WindowManager.LayoutParams): Boolean = try {
        windowManager.addView(view, params)
        true
    } catch (error: RuntimeException) {
        // O Android recusa a janela quando o serviço está sendo desligado.
        Log.e(LOG_TAG, "Falha ao exibir janela do widget", error)
        false
    }

    private fun updateWindow(view: View, params: WindowManager.LayoutParams) {
        try {
            windowManager.updateViewLayout(view, params)
        } catch (error: IllegalArgumentException) {
            Log.w(LOG_TAG, "Janela do widget já removida", error)
        }
    }

    private fun removeWindow(view: View) {
        try {
            windowManager.removeView(view)
        } catch (error: IllegalArgumentException) {
            Log.w(LOG_TAG, "Janela do widget já removida", error)
        }
    }

    /** Único caminho que percorre a árvore de acessibilidade; só roda depois de um toque. */
    private fun readScreenAndCalculate() {
        val reading = readScreen()
        readFailed = reading == null
        activePrices = reading?.defaultPrices() ?: FuelPrices()
        if (reading != null && settingsStore.detailedLogging) logPrices(reading)
        rememberPrices(ReadingSource.SCREEN)
        showResultCard()
    }

    /** `null` quando a tela não pôde ser lida. */
    private fun readScreen(): ScreenReading? = try {
        targetAppRoot()?.let { root ->
            val texts = mutableListOf<String>()
            try {
                collectTexts(root, texts)
            } finally {
                root.recycle()
            }
            ScreenParser.parse(texts)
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

    /** Guarda só preços, horário, app e origem. Sem nenhum preço, a leitura anterior fica. */
    private fun rememberPrices(source: ReadingSource) {
        lastReadingStore.save(LastReading(activePrices, System.currentTimeMillis(), activeTargetPackage, source))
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

    private fun showResultCard() {
        hideResultCard()
        val themedContext = ContextThemeWrapper(this, R.style.Theme_TanqueCerto_Legacy)
        val view = LayoutInflater.from(themedContext).inflate(R.layout.layout_fuel_result, null)

        val manualPanel = view.findViewById<View>(R.id.manualPricesPanel)
        val inputs = mapOf(
            Fuel.ETHANOL to view.findViewById<EditText>(R.id.ethanolInput),
            Fuel.REGULAR to view.findViewById<EditText>(R.id.regularInput),
            Fuel.PREMIUM to view.findViewById<EditText>(R.id.premiumInput)
        )

        vehicles = vehicleStore.getVehicles()
        selectedVehicle = vehicleStore.getSelectedVehicle()

        fun populateManualInputs() {
            inputs.forEach { (fuel, input) ->
                input.setText(activePrices[fuel]?.let(Formatters::priceValue).orEmpty())
                input.error = null
            }
        }
        populateManualInputs()
        val comparison = FuelComparator.compare(activePrices, selectedVehicle)
        if (comparison is Comparison.NoPrices || comparison is Comparison.MissingPrice) {
            manualPanel.visibility = View.VISIBLE
        }

        view.findViewById<ImageButton>(R.id.closeResultButton).setOnClickListener { hideResultCard() }
        view.findViewById<ImageButton>(R.id.reloadResultButton).setOnClickListener { readScreenAndCalculate() }
        view.findViewById<ImageButton>(R.id.editPricesButton).setOnClickListener {
            manualPanel.visibility = if (manualPanel.visibility == View.VISIBLE) View.GONE else View.VISIBLE
            if (manualPanel.visibility == View.VISIBLE) populateManualInputs()
            moveResultCard(manualPanel.visibility == View.VISIBLE)
        }

        view.findViewById<Button>(R.id.applyPricesButton).setOnClickListener {
            val typed = readTypedPrices(inputs) ?: return@setOnClickListener
            activePrices = typed
            readFailed = false
            rememberPrices(ReadingSource.TYPED)
            manualPanel.visibility = View.GONE
            moveResultCard(false)
            render(view)
        }

        view.findViewById<TextView>(R.id.vehicleLabel).setOnClickListener {
            if (vehicles.size < 2) {
                Toast.makeText(this, R.string.card_register_more_vehicles, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val currentIndex = vehicles.indexOfFirst { it.id == selectedVehicle?.id }.coerceAtLeast(0)
            val next = vehicles[(currentIndex + 1) % vehicles.size]
            selectedVehicle = next
            vehicleStore.select(next.id)
            render(view)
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
        render(view)
        if (!addWindow(view, params)) {
            resultCard = null
            resultParams = null
            return
        }
        scheduleAutoCollapse(editing = manualPanel.visibility == View.VISIBLE)
    }

    /**
     * Campo vazio significa que o posto não tem o combustível. Um valor inválido mostra o erro no
     * próprio campo e devolve `null`, sem aplicar nada.
     */
    private fun readTypedPrices(inputs: Map<Fuel, EditText>): FuelPrices? {
        val prices = mutableMapOf<Fuel, PricePerLiter>()
        var firstInvalid: EditText? = null
        inputs.forEach { (fuel, input) ->
            val text = input.text.toString()
            val price = NumberInput.parsePrice(text)
            val invalid = price == null && text.isNotBlank()
            input.error = if (invalid) {
                getString(
                    R.string.error_price_range,
                    Formatters.price(NumberInput.PRICE_RANGE.start),
                    Formatters.price(NumberInput.PRICE_RANGE.endInclusive)
                )
            } else {
                null
            }
            if (invalid && firstInvalid == null) firstInvalid = input
            if (price != null) prices[fuel] = price
        }
        firstInvalid?.requestFocus()
        return if (firstInvalid == null) FuelPrices(prices) else null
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
        updateWindow(view, params)
    }

    /** Palavras e cor do veredito; a decisão vem pronta em [Comparison]. */
    private class CardText(val verdict: String, val title: String, val detail: String, val color: Int)

    private fun render(card: View) {
        val vehicle = selectedVehicle
        val comparison = FuelComparator.compare(activePrices, vehicle)
        val text = describe(comparison, vehicle)

        card.findViewById<TextView>(R.id.recommendation).apply {
            this.text = text.verdict
            setTextColor(getColor(text.color))
        }
        card.findViewById<TextView>(R.id.resultTitle).text = text.title
        card.findViewById<TextView>(R.id.resultDetail).text = text.detail
        card.findViewById<TextView>(R.id.vehicleLabel).text =
            vehicle?.let { getString(R.string.card_vehicle, it.name) } ?: getString(R.string.card_no_vehicle)
        card.findViewById<TextView>(R.id.capturedPrices).text = priceSummary()
        updateSavingsBadge(card.findViewById(R.id.savingsBadge), comparison)
        updateComparisonBar(card, comparison, vehicle)
    }

    private fun describe(comparison: Comparison, vehicle: Vehicle?): CardText = when (comparison) {
        is Comparison.Winner -> describeWinner(comparison, vehicle)
        is Comparison.Tie -> CardText(
            verdict = getString(R.string.verdict_tie),
            title = getString(R.string.card_tie_difference, Formatters.money(comparison.differencePerTank)),
            detail = costLines(comparison.ranking),
            color = R.color.legacy_textPrimary
        )
        is Comparison.Estimate -> CardText(
            verdict = getString(
                when (comparison.likely) {
                    FuelType.ETHANOL -> R.string.verdict_estimate_ethanol
                    FuelType.GASOLINE -> R.string.verdict_estimate_gasoline
                }
            ),
            title = getString(R.string.card_estimate_ratio, Formatters.estimateRatio(comparison.ratio)),
            detail = getString(R.string.card_estimate_detail),
            color = colorOf(comparison.likely)
        )
        is Comparison.MissingPrice -> CardText(
            verdict = getString(
                when (comparison.missing) {
                    FuelType.ETHANOL -> R.string.verdict_missing_ethanol_price
                    FuelType.GASOLINE -> R.string.verdict_missing_gasoline_price
                }
            ),
            title = getString(R.string.card_missing_price_title),
            detail = getString(R.string.card_missing_price_detail),
            color = R.color.legacy_secondary
        )
        is Comparison.MissingConsumption -> CardText(
            verdict = getString(
                when (comparison.missing) {
                    FuelType.ETHANOL -> R.string.verdict_missing_ethanol_consumption
                    FuelType.GASOLINE -> R.string.verdict_missing_gasoline_consumption
                }
            ),
            title = "",
            detail = getString(R.string.card_missing_consumption_detail),
            color = R.color.legacy_secondary
        )
        Comparison.NoPrices -> CardText(
            verdict = getString(if (readFailed) R.string.verdict_read_failed else R.string.verdict_no_prices),
            title = "",
            detail = getString(R.string.card_no_prices_detail),
            color = R.color.legacy_secondary
        )
    }

    private fun describeWinner(comparison: Comparison.Winner, vehicle: Vehicle?): CardText {
        val winner = comparison.ranking.first()
        val verdict = getString(
            when (winner.fuel) {
                Fuel.ETHANOL -> R.string.verdict_ethanol
                Fuel.REGULAR -> R.string.verdict_regular
                Fuel.PREMIUM -> R.string.verdict_premium
            },
            Formatters.price(winner.price)
        )
        val tank = vehicle?.tankLiters ?: FuelRules.DEFAULT_TANK_LITERS
        val surcharge = if (settingsStore.premiumWarningEnabled) {
            FuelComparator.premiumSurcharge(activePrices, comparison, settingsStore.premiumGasolineTolerance)
        } else {
            null
        }
        val detail = listOfNotNull(
            costLines(comparison.ranking),
            surcharge?.let { getString(R.string.card_premium_surcharge, Formatters.money(it)) }
        ).joinToString("\n")
        return CardText(
            verdict = verdict,
            title = getString(R.string.card_savings_per_tank, Formatters.money(comparison.savingsPerTank), tank),
            detail = detail,
            color = colorOf(winner.fuel.type)
        )
    }

    /** Uma linha por combustível, do menor para o maior custo por km. */
    private fun costLines(ranking: List<FuelCost>): String =
        ranking.zip(Formatters.costsPerKm(ranking.map { it.costPerKm })).joinToString("\n") { (cost, perKm) ->
            getString(R.string.card_cost_per_km, getString(nameOf(cost.fuel)), perKm)
        }

    private fun priceSummary(): String = Fuel.entries
        .mapNotNull { fuel ->
            activePrices[fuel]?.let { price ->
                val label = when (fuel) {
                    Fuel.ETHANOL -> R.string.card_price_ethanol
                    Fuel.REGULAR -> R.string.card_price_regular
                    Fuel.PREMIUM -> R.string.card_price_premium
                }
                getString(label, Formatters.price(price))
            }
        }
        .joinToString("  •  ")
        .ifEmpty { getString(R.string.card_no_price_identified) }

    private fun updateSavingsBadge(badge: TextView, comparison: Comparison) {
        badge.text = when (comparison) {
            is Comparison.Winner -> getString(R.string.badge_savings, Formatters.money(comparison.savingsPerTank))
            is Comparison.Tie -> getString(R.string.badge_no_difference)
            is Comparison.Estimate,
            is Comparison.MissingPrice,
            is Comparison.MissingConsumption,
            Comparison.NoPrices -> getString(R.string.badge_no_savings)
        }
        val highlighted = comparison is Comparison.Winner
        badge.setTextColor(getColor(if (highlighted) R.color.legacy_primary else R.color.legacy_textSecondary))
        badge.setBackgroundResource(if (highlighted) R.drawable.bg_status_pill_active else R.drawable.bg_vehicle_item)
    }

    private fun updateComparisonBar(card: View, comparison: Comparison, vehicle: Vehicle?) {
        val cutoff = vehicle?.let(FuelComparator::ethanolCutoff)
        val ratio = FuelComparator.ethanolRatio(activePrices)
        val marker = card.findViewById<View>(R.id.cutoffMarker)
        val track = card.findViewById<View>(R.id.comparisonTrack)
        val fill = card.findViewById<View>(R.id.comparisonFill)

        card.findViewById<TextView>(R.id.cutoffLabel).text =
            cutoff?.let { getString(R.string.bar_cutoff, Formatters.cutoff(it)) }
                ?: getString(R.string.bar_cutoff_unknown)
        card.findViewById<TextView>(R.id.ratioLabel).text =
            ratio?.let { getString(R.string.bar_ratio, Formatters.cutoff(it)) }.orEmpty()
        card.findViewById<TextView>(R.id.comparisonText).text = when {
            ratio == null -> getString(R.string.bar_waiting_prices)
            cutoff == null -> getString(R.string.bar_ratio_only, Formatters.cutoff(ratio))
            else -> getString(R.string.bar_ratio_and_cutoff, Formatters.cutoff(ratio), Formatters.cutoff(cutoff))
        }

        fill.setBackgroundColor(
            getColor(
                when (comparison) {
                    is Comparison.Winner -> colorOf(comparison.ranking.first().fuel.type)
                    is Comparison.Estimate -> colorOf(comparison.likely)
                    is Comparison.Tie,
                    is Comparison.MissingPrice,
                    is Comparison.MissingConsumption,
                    Comparison.NoPrices -> R.color.legacy_textSecondary
                }
            )
        )
        marker.visibility = if (cutoff == null) View.GONE else View.VISIBLE

        track.post {
            val width = track.width
            if (width > 0) {
                (marker.layoutParams as FrameLayout.LayoutParams).also {
                    it.leftMargin = (width * barFraction(cutoff)).toInt().coerceAtMost(width - dp(2))
                    marker.layoutParams = it
                }
                (fill.layoutParams as FrameLayout.LayoutParams).also {
                    it.width = (width * barFraction(ratio)).toInt()
                    fill.layoutParams = it
                }
            }
        }
    }

    /** Posição na barra, que mostra razões de 50% a 100%. */
    private fun barFraction(ratio: Double?): Double =
        if (ratio == null) 0.0 else ((ratio - BAR_START_RATIO) / (BAR_END_RATIO - BAR_START_RATIO)).coerceIn(0.0, 1.0)

    private fun nameOf(fuel: Fuel): Int = when (fuel) {
        Fuel.ETHANOL -> R.string.fuel_ethanol
        Fuel.REGULAR -> R.string.fuel_regular
        Fuel.PREMIUM -> R.string.fuel_premium
    }

    private fun colorOf(type: FuelType): Int = when (type) {
        FuelType.ETHANOL -> R.color.legacy_etanolAccent
        FuelType.GASOLINE -> R.color.legacy_gasolinaAccent
    }

    private fun hideResultCard() {
        resultTimeout?.let(handler::removeCallbacks)
        resultTimeout = null
        resultCard?.let(::removeWindow)
        resultCard = null
        resultParams = null
    }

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
            AccessibilityAccess.notifyServiceChanged()
            return true
        }

        const val PREFERENCES = "fuel_float_preferences"
        const val TARGET_PACKAGE_KEY = "target_package_name"
        const val TARGET_PACKAGES_KEY = "target_package_names"
        const val POSTOAKI_PACKAGE_PREFIX = "com.coffeeincode.postoaki."

        /** Só com o registro detalhado ligado, e só com preços. */
        private const val PARSER_TAG = "FUEL_PARSER"
        private const val LOG_TAG = "TanqueCerto"
        private const val BAR_START_RATIO = 0.5
        private const val BAR_END_RATIO = 1.0
        private const val RESULT_AUTO_COLLAPSE_MS = 15_000L
        private const val ACTIVATION_RETURN_WINDOW_MS = 10 * 60_000L
    }
}
