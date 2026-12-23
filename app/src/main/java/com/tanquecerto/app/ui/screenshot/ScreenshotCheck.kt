package com.tanquecerto.app.ui.screenshot

import com.tanquecerto.app.domain.EngineType
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.ReadingSource
import com.tanquecerto.app.domain.ScreenReading
import com.tanquecerto.app.overlay.CardEvent
import com.tanquecerto.app.overlay.CardSession
import com.tanquecerto.app.overlay.PriceChoice
import com.tanquecerto.app.overlay.PriceForm
import com.tanquecerto.app.overlay.RememberedPrices
import java.io.Serializable

/** O que o print tinha, para a tela explicar os campos que mostra. */
enum class Finding { PRICES, PROMO_PRICES, OTHER_FUELS, NOTHING }

/** O que aparece depois de lido o print. Sem texto: quem escolhe as palavras é a tela. */
sealed interface ScreenshotState {
    /** Há mais de um preço do mesmo combustível: qual vale? */
    data class SeveralPrices(val choices: List<PriceChoice>) : ScreenshotState

    /** [missingPrice] aponta que a pessoa quis comparar com todos os campos vazios. */
    data class Checking(
        val fuels: List<Fuel>,
        val form: PriceForm,
        val finding: Finding,
        val missingPrice: Boolean
    ) : ScreenshotState
}

/**
 * A conferência de um print. É a sessão do cartão do posto, com uma diferença: os preços sempre
 * passam pelos campos, e nenhum vale antes de a pessoa os confirmar.
 */
class ScreenshotCheck private constructor(
    private val session: CardSession,
    private val engine: EngineType,
    private val missingPrice: Boolean
) : Serializable {

    constructor(reading: ScreenReading, engine: EngineType) : this(CardSession(reading).opened(engine), engine, false)

    /** Os preços conferidos, só do motor em uso, que são os que a tela mostrou; `null` até a confirmação. */
    val approved: RememberedPrices?
        get() {
            if (session.asksWhichPrice(engine) || session.correction != null) return null
            val source = if (session.hasTypedPrices) ReadingSource.TYPED else ReadingSource.SCREENSHOT
            return RememberedPrices(session.prices.acceptedBy(engine), source)
        }

    val state: ScreenshotState?
        get() {
            val form = session.correction
            return when {
                session.asksWhichPrice(engine) -> ScreenshotState.SeveralPrices(
                    engine.fuels.filter { session.options(it).isNotEmpty() }
                        .map { PriceChoice(it, session.options(it), session.chosenIndex(it)) }
                )
                form != null -> ScreenshotState.Checking(engine.fuels, form, finding, missingPrice)
                else -> null
            }
        }

    private val finding: Finding
        get() = when {
            session.prices.isEmpty -> Finding.NOTHING
            session.prices.acceptedBy(engine).isEmpty -> Finding.OTHER_FUELS
            session.hasPromo(engine) -> Finding.PROMO_PRICES
            else -> Finding.PRICES
        }

    fun reduce(event: CardEvent): ScreenshotCheck {
        val form = session.correction
        val refused = event == CardEvent.PricesSubmitted && form != null && engine.fuels.all { form.text(it).isBlank() }
        if (refused) return ScreenshotCheck(session, engine, missingPrice = true)
        val reduced = session.reduce(event, engine)
        val next = if (event == CardEvent.PriceOptionsConfirmed) reduced.opened(engine) else reduced
        return ScreenshotCheck(next, engine, missingPrice && event !is CardEvent.FieldChanged)
    }

    private companion object {
        /** Abre os campos assim que não há mais o que perguntar. */
        fun CardSession.opened(engine: EngineType): CardSession =
            if (asksWhichPrice(engine)) this else reduce(CardEvent.CorrectionStarted(), engine)
    }
}
