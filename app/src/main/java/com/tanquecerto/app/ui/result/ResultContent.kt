package com.tanquecerto.app.ui.result

import android.content.Context
import android.view.LayoutInflater
import androidx.annotation.AttrRes
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.view.isInvisible
import androidx.core.view.isNotEmpty
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import com.google.android.material.color.MaterialColors
import com.tanquecerto.app.R
import com.tanquecerto.app.databinding.ActivityResultBinding
import com.tanquecerto.app.databinding.ViewFuelRowBinding
import com.tanquecerto.app.domain.Comparison
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelCost
import com.tanquecerto.app.domain.FuelPrices
import com.tanquecerto.app.domain.FuelRules
import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.domain.PricePerLiter
import com.tanquecerto.app.domain.costs
import com.tanquecerto.app.domain.history.PriceAssessment
import com.tanquecerto.app.domain.history.PriceHistory
import com.tanquecerto.app.ui.common.Formatters
import com.tanquecerto.app.ui.common.cashbackText
import com.tanquecerto.app.ui.common.fullName
import com.tanquecerto.app.ui.common.missingConsumptionTitle
import com.tanquecerto.app.ui.common.missingPriceTitle
import com.tanquecerto.app.ui.common.priceLevelText
import com.tanquecerto.app.ui.common.pumpPriceText
import com.tanquecerto.app.ui.common.singleFuelNote
import com.tanquecerto.app.ui.common.singleFuelTitle
import com.tanquecerto.app.ui.home.originText

/** Desenha o [ResultState]. Os toques são da tela. */
internal class ResultContent(private val views: ActivityResultBinding) {
    private val context: Context = views.root.context
    private val inflater = LayoutInflater.from(context)

    init {
        // Aqui a estimativa é o bloco principal, com o canto dos cartões; na gaveta do desvio, um detalhe.
        views.resultEstimate.root.setBackgroundResource(R.drawable.result_block_estimate)
    }

    fun show(state: ResultState) {
        views.resultEmpty.isVisible = state is ResultState.Empty
        views.resultContent.isVisible = state is ResultState.Comparing
        when (state) {
            ResultState.Empty -> Unit
            is ResultState.Comparing -> showComparison(state)
        }
    }

    private fun showComparison(state: ResultState.Comparing) {
        val comparison = state.comparison
        val hasCosts = comparison.costs.isNotEmpty()
        views.resultHeadline.isVisible = hasCosts
        views.resultEstimate.root.isVisible = comparison is Comparison.Estimate
        views.resultNotice.isVisible =
            comparison is Comparison.MissingPrice || comparison is Comparison.MissingConsumption
        views.resultHow.isVisible = hasCosts || comparison is Comparison.Estimate
        views.resultFuels.removeAllViews()

        when (comparison) {
            is Comparison.Winner -> {
                val costs = Formatters.costsPerKm(comparison.ranking.map { it.costPerKm })
                showWinner(comparison, costs.first())
                comparison.ranking.zip(costs).drop(1).forEach { (cost, text) -> addCostRow(cost, text) }
            }
            is Comparison.Tie -> {
                showPlainHeadline(
                    label = text(R.string.verdict_tie),
                    title = text(R.string.result_tie_title),
                    text = text(R.string.result_tie_text, Formatters.money(comparison.differencePerTank))
                )
                addCostRows(comparison.ranking)
            }
            is Comparison.SingleFuel -> {
                showPlainHeadline(
                    label = text(R.string.result_single_fuel_label),
                    title = context.singleFuelTitle(comparison.ranking),
                    text = singleFuelNote(comparison.ranking)?.let { text(it) }
                )
                addCostRows(comparison.ranking)
            }
            is Comparison.Estimate -> showEstimate(comparison)
            is Comparison.MissingPrice -> {
                showNotice(
                    comparison.missing.missingPriceTitle,
                    R.string.only_other_fuels.takeIf { state.prices.isEmpty }
                )
                addPriceRows(state.prices)
            }
            is Comparison.MissingConsumption -> {
                showNotice(comparison.missing.missingConsumptionTitle, R.string.home_missing_consumption_text)
                addPriceRows(state.prices)
            }
            Comparison.NoPrices -> error("Sem preço, o estado é o vazio")
        }

        // Vazia, a lista ainda contaria como linha do cartão, com divisória própria.
        views.resultFuels.isVisible = views.resultFuels.isNotEmpty()
        showPriceLevel(state)
        views.resultOrigin.text = context.originText(state.origin)
        showFooter(state)
    }

    private fun showWinner(winner: Comparison.Winner, cost: String) {
        val best = winner.ranking.first()
        val label = text(R.string.result_best_option_price, Formatters.price(best.price))
        val name = text(best.fuel.fullName)
        val against = text(
            when (winner.against) {
                Fuel.REGULAR -> R.string.result_against_regular
                Fuel.PREMIUM -> R.string.result_against_premium
                Fuel.ETHANOL -> R.string.result_against_ethanol
                Fuel.DIESEL, Fuel.DIESEL_S10 -> error("Diesel não disputa com outro tipo")
            }
        )
        val support = listOfNotNull(
            text(R.string.result_savings, Formatters.money(winner.savingsPerTank), against),
            best.cashback?.let { text(R.string.cashback_in_result, context.cashbackText(it)) }
        ).joinToString(" ")
        paintHeadline(
            R.drawable.result_block_winner,
            title = R.attr.colorOnWinner,
            label = R.attr.colorOnWinnerSoft,
            text = R.attr.colorOnWinner
        )
        views.resultHeadlineLabel.text = label
        views.resultHeadlineTitle.text = name
        views.resultHeadlineCost.isVisible = true
        views.resultHeadlineCostValue.text = cost
        views.resultHeadlineText.isVisible = true
        views.resultHeadlineText.text = support
        views.resultHeadline.contentDescription = text(R.string.result_headline_spoken, label, name, cost, support)
    }

    /** Sem a cor do vencedor, porque aqui não há um. */
    private fun showPlainHeadline(label: String, title: String, text: String?) {
        paintHeadline(
            R.drawable.result_block_plain,
            title = com.google.android.material.R.attr.colorOnSurface,
            label = com.google.android.material.R.attr.colorOnSurfaceVariant,
            text = com.google.android.material.R.attr.colorOnSurface
        )
        views.resultHeadlineLabel.text = label
        views.resultHeadlineTitle.text = title
        views.resultHeadlineCost.isVisible = false
        views.resultHeadlineText.isVisible = text != null
        views.resultHeadlineText.text = text
        views.resultHeadline.contentDescription = listOfNotNull(label, title, text).joinToString(". ")
    }

    private fun paintHeadline(
        @DrawableRes background: Int,
        @AttrRes title: Int,
        @AttrRes label: Int,
        @AttrRes text: Int
    ) {
        views.resultHeadline.setBackgroundResource(background)
        views.resultHeadlineTitle.setTextColor(color(title))
        views.resultHeadlineLabel.setTextColor(color(label))
        views.resultHeadlineText.setTextColor(color(text))
    }

    /** A regra sem carro. */
    private fun showEstimate(estimate: Comparison.Estimate) {
        val (title, support) = when (estimate.likely) {
            FuelType.ETHANOL -> R.string.verdict_estimate_ethanol to R.string.result_estimate_ethanol_text
            FuelType.GASOLINE -> R.string.verdict_estimate_gasoline to R.string.result_estimate_gasoline_text
            FuelType.DIESEL -> error("A estimativa só compara etanol e gasolina")
        }
        views.resultEstimate.estimateLabel.text =
            text(R.string.result_estimate_label, Formatters.estimateRatio(FuelRules.ETHANOL_RULE_OF_THUMB))
        views.resultEstimate.estimateTitle.setText(title)
        views.resultEstimate.estimateText.text = text(support, Formatters.estimateRatio(estimate.ratio))
    }

    private fun showNotice(@StringRes title: Int, @StringRes support: Int?) {
        views.resultNoticeTitle.setText(title)
        views.resultNoticeText.isVisible = support != null
        views.resultNoticeText.text = support?.let { text(it) }
    }

    private fun showPriceLevel(state: ResultState.Comparing) {
        val level = state.level
        views.resultPriceLevel.isVisible = level != null
        when (level) {
            is PriceAssessment.Known -> {
                views.resultPriceLevel.text = context.priceLevelText(state.comparison.costs.first().fuel, level)
                views.resultPriceLevel.setTextColor(color(com.google.android.material.R.attr.colorOnSurface))
            }
            is PriceAssessment.NotEnoughData -> {
                views.resultPriceLevel.text = context.resources.getQuantityString(
                    R.plurals.price_level_not_yet,
                    PriceHistory.MIN_READINGS,
                    PriceHistory.MIN_READINGS,
                    PriceHistory.MIN_DAYS
                )
                // Avisar que faltam leituras importa menos que a resposta.
                views.resultPriceLevel.setTextColor(color(com.google.android.material.R.attr.colorOnSurfaceVariant))
            }
            null -> Unit
        }
    }

    private fun showFooter(state: ResultState.Comparing) {
        val (label, icon) = when (state.nextStep) {
            NextStep.REFUEL -> R.string.refuel_action to R.drawable.ic_pump
            NextStep.REGISTER_CAR -> R.string.home_register_car to R.drawable.ic_plus
            NextStep.COMPLETE_PRICES -> R.string.result_complete_prices to R.drawable.ic_edit
            NextStep.FILL_CONSUMPTION -> R.string.home_fill_consumption to R.drawable.ic_edit
        }
        views.resultNext.setText(label)
        views.resultNext.setIconResource(icon)
        // Completar já abre os mesmos campos.
        views.resultChange.isVisible = state.nextStep != NextStep.COMPLETE_PRICES
        // Sem a frase, o lugar dela fica: a resposta do banco chega depois, e os botões não podem se mover.
        views.resultInHistory.isInvisible = state.inHistory != true
    }

    private fun addCostRows(ranking: List<FuelCost>) {
        val costs = Formatters.costsPerKm(ranking.map { it.costPerKm })
        ranking.zip(costs).forEach { (cost, text) -> addCostRow(cost, text) }
    }

    private fun addCostRow(cost: FuelCost, costText: String) {
        val row = addFuelRow(cost.fuel, cost.price, cost.cashback)
        val name = text(cost.fuel.fullName)
        val price = Formatters.price(cost.price)
        row.rowValue.text = text(R.string.result_cost_per_km, costText)
        // Zero só no mais barato de um empate: mostrar "+ R$ 0,00" o apontaria como vencedor.
        val extra = Formatters.money(cost.extraPerTank).takeIf { cost.extraPerTank > 0 }
        row.rowNote.isVisible = extra != null
        row.rowNote.text = extra?.let { text(R.string.result_extra_per_tank, it) }
        val spoken = if (extra == null) {
            text(R.string.home_row_spoken_cost, name, price, costText)
        } else {
            text(R.string.home_row_spoken_extra, name, price, costText, extra)
        }
        row.root.contentDescription = withCashback(spoken, cost.cashback)
    }

    private fun addPriceRows(prices: FuelPrices) {
        Fuel.entries.forEach { fuel ->
            val price = prices[fuel] ?: return@forEach
            val cashback = prices.cashback[fuel]
            val row = addFuelRow(fuel, price, cashback)
            row.rowEnd.isVisible = false
            row.root.contentDescription = withCashback(
                text(R.string.result_row_spoken_price, text(fuel.fullName), Formatters.price(price)),
                cashback
            )
        }
    }

    private fun addFuelRow(fuel: Fuel, price: PricePerLiter, cashback: PricePerLiter?): ViewFuelRowBinding {
        val row = ViewFuelRowBinding.inflate(inflater, views.resultFuels, false)
        // A linha encosta nas bordas do cartão, alinhada às outras dele.
        val side = context.resources.getDimensionPixelSize(R.dimen.ds_row_padding_horizontal)
        row.root.updatePadding(left = side, right = side)
        row.rowLetter.fuel = fuel
        row.rowName.setText(fuel.fullName)
        row.rowDetails.text = context.pumpPriceText(price, cashback)
        views.resultFuels.addView(row.root)
        return row
    }

    private fun withCashback(spoken: String, cashback: PricePerLiter?): String =
        listOfNotNull(spoken, cashback?.let(context::cashbackText)).joinToString(", ")

    private fun text(@StringRes id: Int, vararg values: Any): String = context.getString(id, *values)

    private fun color(@AttrRes attribute: Int): Int = MaterialColors.getColor(views.root, attribute)
}
