package com.tanquecerto.app.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Typeface
import android.text.SpannableString
import android.text.Spanned
import android.text.TextUtils
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.widget.EditText
import android.widget.ScrollView
import android.widget.TextView
import androidx.annotation.AttrRes
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import com.google.android.material.R as MaterialR
import com.google.android.material.color.MaterialColors
import com.tanquecerto.app.R
import com.tanquecerto.app.databinding.WidgetCardBinding
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelCost
import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.history.PriceAssessment
import com.tanquecerto.app.ui.common.Formatters
import com.tanquecerto.app.ui.common.VehicleThumbnailView
import com.tanquecerto.app.ui.common.fullName
import com.tanquecerto.app.ui.common.missingConsumptionTitle
import com.tanquecerto.app.ui.common.missingPriceTitle
import com.tanquecerto.app.ui.common.priceLevelText
import com.tanquecerto.app.ui.common.shortName
import com.tanquecerto.app.ui.common.singleFuelNote
import com.tanquecerto.app.ui.common.singleFuelTitle
import com.tanquecerto.app.ui.expenses.RefuelPrefill
import com.tanquecerto.app.ui.expenses.refuelPrefill

/**
 * O cartão de resultado. Desenha um [WidgetState] e avisa os toques; não conhece serviço nem
 * preferências.
 *
 * O contexto precisa ter `Theme.TanqueCerto`, já na configuração clara ou escura desejada. Trocou o
 * tema, criar outra view e desenhar o mesmo estado: o que foi digitado está no estado.
 *
 * Limita a própria altura a 60% da tela e rola. Largura, posição, sombra e foco são da janela.
 */
class FuelWidgetView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : ScrollView(context, attrs) {

    interface Listener {
        /** Muda só o cartão: reduzir a sessão e desenhar de novo. */
        fun onEvent(event: CardEvent)

        fun onReadAgain()

        fun onClose()

        /** Passar a usar este carro; em seguida vem [CardEvent.Back]. */
        fun onCarChosen(vehicleId: String)

        fun onRegisterCar()

        fun onEditCar(vehicleId: String)

        /** A pessoa abasteceu com um dos preços do resultado. */
        fun onRefuel(prefill: RefuelPrefill)

        /** Dedo no cartão: o tempo de fechar não corre, e recomeça quando ele sai. */
        fun onTouchChanged(touching: Boolean)
    }

    var listener: Listener? = null

    private val binding = WidgetCardBinding.inflate(LayoutInflater.from(context), this, true)
    private var state: WidgetState? = null

    /** Tela baixa, como deitada: corrigir precisa caber acima do teclado. */
    private val compact = resources.getBoolean(R.bool.widget_compact)

    /** Enquanto desenha, mudanças de texto e de foco são do próprio cartão, não da pessoa. */
    private var rendering = false

    private val sendIfTouched: (CardEvent) -> Unit = { if (!rendering) send(it) }
    private val correctionFields = CorrectionFields(binding.widgetCorrection, sendIfTouched)
    private val missingField = MissingPriceField(
        binding.widgetMissingField, { (state as? WidgetState.MissingPrice)?.field }, sendIfTouched
    )

    /** `true` quando o estado tem campo e a janela precisa aceitar foco. */
    val hasTextField: Boolean get() = state?.hasTextField == true

    /** O campo que deve receber o teclado assim que a janela puder ter foco. */
    val keyboardTarget: EditText?
        get() = if (hasTextField) findFocus() as? EditText else null

    init {
        setBackgroundResource(R.drawable.widget_card_bg)
        clipToOutline = true
        elevation = resources.getDimension(R.dimen.widget_elevation)
        ViewCompat.setAccessibilityPaneTitle(this, context.getString(R.string.widget_pane_title))
        ViewCompat.setAccessibilityHeading(binding.widgetTitle, true)

        binding.widgetReadAgain.setOnClickListener { listener?.onReadAgain() }
        binding.widgetRetry.setOnClickListener { listener?.onReadAgain() }
        binding.widgetType.setOnClickListener { send(CardEvent.CorrectionStarted()) }
        binding.widgetCorrect.setOnClickListener { send(CardEvent.CorrectionStarted()) }
        binding.widgetCar.setOnClickListener { send(CardEvent.CarPickerOpened) }
        binding.widgetCar.describeAsButton(R.string.home_switch_car_action)
        binding.widgetPromoToggle.setOnClickListener { send(CardEvent.PromoToggled) }
        binding.widgetMissingCompare.setOnClickListener { send(CardEvent.PricesSubmitted) }
        binding.widgetHeaderCompare.setOnClickListener { send(CardEvent.PricesSubmitted) }
        binding.widgetClose.setOnClickListener {
            if (isOverlaidStep(state)) send(CardEvent.Back) else listener?.onClose()
        }
    }

    /** Ao abrir o cartão, o leitor de tela começa pelo veredito. */
    fun takeAccessibilityFocusOnTitle() {
        binding.widgetTitle.takeAccessibilityFocusWhenDrawn()
    }

    fun render(state: WidgetState) {
        val previous = this.state
        this.state = state
        rendering = true
        showSectionsOf(state)
        binding.widgetReadAgain.isVisible =
            state is WidgetState.Winner || state is WidgetState.Tie || state is WidgetState.SingleFuel
        binding.widgetHeaderCompare.isVisible = compact && state is WidgetState.Correcting
        binding.widgetClose.contentDescription =
            context.getString(if (isOverlaidStep(state)) R.string.ds_back else R.string.ds_close)
        if (previous == null || previous::class != state::class) scrollTo(0, 0)

        when (state) {
            is WidgetState.NoPrices -> renderNoPrices(state)
            is WidgetState.SeveralPrices -> renderSeveralPrices(state)
            is WidgetState.MissingPrice -> renderMissingPrice(state, previous as? WidgetState.MissingPrice)
            is WidgetState.NoCar -> renderNoCar(state)
            is WidgetState.MissingConsumption -> renderMissingConsumption(state)
            is WidgetState.Tie -> {
                header(
                    text(R.string.verdict_tie),
                    text(R.string.widget_tie_difference, Formatters.money(state.differencePerTank))
                )
                renderResult(state.car, state.ranking, highlightBest = false, state.complement, level = null)
            }
            is WidgetState.Winner -> {
                header(
                    text(verdictOf(state.ranking.first().fuel)),
                    TextUtils.expandTemplate(
                        resources.getText(R.string.widget_savings),
                        emphasized(Formatters.money(state.savingsPerTank))
                    )
                )
                renderResult(state.car, state.ranking, highlightBest = true, state.complement, state.level)
            }
            is WidgetState.SingleFuel -> {
                header(context.singleFuelTitle(state.ranking), singleFuelNote(state.ranking)?.let { text(it) })
                renderResult(state.car, state.ranking, highlightBest = false, state.complement, state.level)
            }
            is WidgetState.Correcting -> renderCorrection(state, (previous as? WidgetState.Correcting)?.form)
            is WidgetState.ChoosingCar -> renderCars(state)
        }
        rendering = false
    }

    @SuppressLint("ClickableViewAccessibility") // Só observa o toque; nada é consumido aqui.
    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> listener?.onTouchChanged(true)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> listener?.onTouchChanged(false)
        }
        return super.dispatchTouchEvent(event)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val screen = resources.configuration.screenHeightDp * resources.displayMetrics.density
        var max = (screen * ResourcesCompat.getFloat(resources, R.dimen.widget_max_height_fraction)).toInt()
        if (MeasureSpec.getMode(heightMeasureSpec) != MeasureSpec.UNSPECIFIED) {
            max = minOf(max, MeasureSpec.getSize(heightMeasureSpec))
        }
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(max, MeasureSpec.AT_MOST))
    }

    private fun send(event: CardEvent) {
        listener?.onEvent(event)
    }

    /** Passo aberto por cima do resultado: o X volta em vez de fechar. */
    private fun isOverlaidStep(state: WidgetState?) =
        state is WidgetState.Correcting || state is WidgetState.ChoosingCar

    /**
     * Cada seção muda de visibilidade uma só vez por desenho: esconder tudo para reexibir tiraria o
     * foco do campo a cada tecla.
     */
    private fun showSectionsOf(state: WidgetState) {
        val shown: List<View> = with(binding) {
            when (state) {
                is WidgetState.NoPrices -> listOf(widgetNoPrices)
                is WidgetState.SeveralPrices -> listOf(widgetChoices, widgetPrimary)
                is WidgetState.MissingPrice ->
                    listOfNotNull(widgetCarRow.takeIf { state.offersCarSwitch }, widgetMissing)
                is WidgetState.NoCar ->
                    listOfNotNull(widgetComplement.takeIf { state.promo != null }, widgetPrimary)
                is WidgetState.MissingConsumption -> listOf(widgetCarRow, widgetPrimary)
                is WidgetState.Tie -> resultSections(state.complement)
                is WidgetState.Winner -> resultSections(state.complement)
                is WidgetState.SingleFuel -> resultSections(state.complement)
                is WidgetState.Correcting -> listOfNotNull(widgetCorrection, widgetPrimary.takeUnless { compact })
                // Com um carro só, a lista vem com o atalho de cadastrar outro.
                is WidgetState.ChoosingCar ->
                    listOfNotNull(widgetCars, widgetPrimary.takeIf { state.cars.size == 1 })
            }
        }
        with(binding) {
            listOf(
                widgetCarRow, widgetBlocks, widgetComplement, widgetRefuelRow, widgetChoices, widgetCorrection,
                widgetMissing, widgetPrimary, widgetNoPrices, widgetCars
            ).forEach { it.isVisible = it in shown }
        }
    }

    private fun resultSections(complement: Complement?): List<View> = with(binding) {
        listOfNotNull(widgetCarRow, widgetBlocks, widgetComplement.takeIf { complement != null }, widgetRefuelRow)
    }

    private fun header(title: CharSequence, support: CharSequence?) {
        binding.widgetTitle.setIfChanged(title)
        binding.widgetSupport.isVisible = support != null
        binding.widgetSupport.setIfChanged(support ?: "")
    }

    private fun renderNoPrices(state: WidgetState.NoPrices) {
        header(
            text(if (state.readFailed) R.string.verdict_read_failed else R.string.verdict_no_prices),
            text(R.string.widget_no_prices_text)
        )
    }

    private fun renderSeveralPrices(state: WidgetState.SeveralPrices) {
        header(text(R.string.widget_several_prices), null)
        val rows = binding.widgetChoices.resize(state.choices.size, R.layout.widget_price_choice)
        rows.zip(state.choices).forEach { (row, choice) ->
            row.bindChoice(choice) { send(CardEvent.PriceOptionChosen(choice.fuel, it)) }
        }
        primary(R.string.widget_compare, null) { send(CardEvent.PriceOptionsConfirmed) }
    }

    private fun renderMissingPrice(state: WidgetState.MissingPrice, previous: WidgetState.MissingPrice?) {
        header(text(state.field.type.missingPriceTitle), knownPriceText(state.known))
        if (state.offersCarSwitch) state.car?.let(::renderCar)
        binding.widgetMissingLabel.setText(state.field.fullName)
        binding.widgetMissingLabel.labelFor = binding.widgetMissingField.editText.id
        missingField.show(state.field, state.form, previous?.takeIf { it.field == state.field }?.form)
    }

    private fun knownPriceText(known: KnownPrice?): String {
        if (known == null) return text(R.string.only_other_fuels)
        return text(
            if (known.typed) R.string.widget_known_typed else R.string.widget_known_read,
            text(known.fuel.shortName),
            Formatters.price(known.price)
        )
    }

    private fun renderNoCar(state: WidgetState.NoCar) {
        val (title, support) = when (state.likely) {
            FuelType.ETHANOL -> R.string.verdict_estimate_ethanol to R.string.widget_estimate_ethanol
            FuelType.GASOLINE -> R.string.verdict_estimate_gasoline to R.string.widget_estimate_gasoline
            FuelType.DIESEL -> error("A estimativa só compara etanol e gasolina")
        }
        header(text(title), text(support, Formatters.estimateRatio(state.ratio)))
        renderComplement(state.promo)
        primary(R.string.widget_register_car, R.drawable.ic_plus) { listener?.onRegisterCar() }
    }

    private fun renderMissingConsumption(state: WidgetState.MissingConsumption) {
        header(text(state.missing.missingConsumptionTitle), text(R.string.home_missing_consumption_text))
        renderCar(state.car)
        primary(R.string.home_fill_consumption, R.drawable.ic_edit) { listener?.onEditCar(state.car.id) }
    }

    private fun renderResult(
        car: Vehicle,
        ranking: List<FuelCost>,
        highlightBest: Boolean,
        complement: Complement?,
        level: PriceAssessment.Known?
    ) {
        renderCar(car)
        val costs = Formatters.costsPerKm(ranking.map { it.costPerKm })
        binding.widgetBlocks.resize(ranking.size, R.layout.widget_fuel_block).forEachIndexed { index, block ->
            val cost = ranking[index]
            block.bindBlock(cost, costs[index], best = highlightBest && index == 0) {
                send(CardEvent.CorrectionStarted(cost.fuel))
            }
        }
        renderComplement(complement)
        binding.widgetPriceLevel.setIfChanged(level?.let { context.priceLevelText(ranking.first().fuel, it) }.orEmpty())
        binding.widgetRefuel.setOnClickListener { listener?.onRefuel(refuelPrefill(car.id, ranking)) }
    }

    private fun renderCar(car: Vehicle) {
        binding.widgetCarThumbnail.show(car)
        val name = binding.widgetCarName
        name.setIfChanged(TextUtils.expandTemplate(resources.getText(R.string.widget_cost_per_km_car), bold(car.name)))
        // Presa ao texto, a seta continua ao lado dele quando o nome quebra em linhas.
        val arrow = AppCompatResources.getDrawable(context, R.drawable.ic_chevron_down)?.mutate()?.apply {
            val size = resources.getDimensionPixelSize(R.dimen.ds_icon_small)
            setBounds(0, 0, size, size)
            setTint(color(MaterialR.attr.colorOnSurfaceVariant))
        }
        name.compoundDrawablePadding = resources.getDimensionPixelSize(R.dimen.widget_gap)
        name.setCompoundDrawablesRelative(null, null, arrow, null)
    }

    private fun renderComplement(complement: Complement?) {
        if (complement == null) return
        binding.widgetPromoToggle.isVisible = complement is Complement.Promo
        binding.widgetComplementText.text = when (complement) {
            is Complement.Promo -> {
                binding.widgetPromoToggle.setText(
                    if (complement.usingNormalPrice) R.string.widget_use_promo else R.string.widget_use_normal
                )
                text(if (complement.usingNormalPrice) R.string.widget_promo_off else R.string.widget_promo_on)
            }
            Complement.NoRegular -> text(R.string.widget_no_regular)
            is Complement.PremiumSurcharge ->
                text(R.string.widget_premium_surcharge, Formatters.money(complement.reaisPerLiter))
        }
    }

    private fun renderCorrection(state: WidgetState.Correcting, previous: PriceForm?) {
        header(text(R.string.widget_correct_title), text(R.string.widget_correct_text).takeUnless { compact })
        correctionFields.show(state.fuels, state.form, previous)
        if (!compact) primary(R.string.widget_compare, null) { send(CardEvent.PricesSubmitted) }
    }

    private fun renderCars(state: WidgetState.ChoosingCar) {
        header(text(R.string.widget_which_car), null)
        val rows = binding.widgetCars.resize(state.cars.size, R.layout.widget_car_row)
        rows.zip(state.cars).forEach { (row, car) ->
            val selected = car.id == state.selectedId
            row.findViewById<VehicleThumbnailView>(R.id.widgetRowThumbnail).show(car)
            row.findViewById<TextView>(R.id.widgetRowName).text = car.name
            row.findViewById<View>(R.id.widgetRowCheck).visibility = if (selected) View.VISIBLE else View.INVISIBLE
            row.isSelected = selected
            row.setOnClickListener {
                listener?.onCarChosen(car.id)
                send(CardEvent.Back)
            }
        }
        primary(R.string.switch_car_add, R.drawable.ic_plus) { listener?.onRegisterCar() }
    }

    private fun primary(@StringRes label: Int, @DrawableRes icon: Int?, onClick: () -> Unit) {
        with(binding.widgetPrimary) {
            setText(label)
            if (icon == null) this.icon = null else setIconResource(icon)
            setOnClickListener { onClick() }
        }
    }

    @StringRes
    private fun verdictOf(fuel: Fuel): Int = when (fuel) {
        Fuel.ETHANOL -> R.string.widget_verdict_ethanol
        Fuel.REGULAR -> R.string.widget_verdict_regular
        Fuel.PREMIUM -> R.string.widget_verdict_premium
        Fuel.DIESEL, Fuel.DIESEL_S10 -> error("Diesel não disputa com outro tipo")
    }

    private fun text(@StringRes id: Int, vararg args: Any): String = context.getString(id, *args)

    private fun color(@AttrRes attribute: Int): Int = MaterialColors.getColor(this, attribute)

    private fun bold(value: String) = SpannableString(value).apply {
        setSpan(StyleSpan(Typeface.BOLD), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }

    /** O valor em destaque dentro de uma frase em cor secundária. */
    private fun emphasized(value: String) = bold(value).apply {
        setSpan(
            ForegroundColorSpan(color(MaterialR.attr.colorOnSurface)),
            0,
            length,
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
        )
    }

    /** Repetir o mesmo texto faria o leitor de tela anunciar o título outra vez. */
    private fun TextView.setIfChanged(value: CharSequence) {
        if (text.toString() != value.toString()) text = value
    }

    companion object {
        /** Largura do cartão numa área de [areaWidth] px: margens laterais e no máximo 480 dp. */
        fun widthFor(context: Context, areaWidth: Int): Int {
            val resources = context.resources
            val margins = 2 * resources.getDimensionPixelSize(R.dimen.widget_margin_horizontal)
            return minOf(areaWidth - margins, resources.getDimensionPixelSize(R.dimen.widget_max_width))
        }
    }
}
