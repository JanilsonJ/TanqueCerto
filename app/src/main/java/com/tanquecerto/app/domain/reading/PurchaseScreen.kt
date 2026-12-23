package com.tanquecerto.app.domain.reading

/**
 * Reconhece extrato, comprovante e fechamento de compra. Neles o valor ao lado do combustível é o que
 * foi pago, e um abastecimento pequeno cabe na faixa do preço por litro: a tela inteira é descartada.
 */
internal object PurchaseScreen {
    /** Só aparecem ao lado do que já foi pago. */
    private val payments = listOf("creditos gerados", "credito gerado", "valor pago")

    /** Também estão em anúncios e botões da tela do posto ("Enviar comprovante"): só valem com um total. */
    private val documents = listOf("sua compra", "comprovante", "cupom fiscal", "finalizar pagamento")

    private val payment = anyOf(payments)
    private val document = anyOf(documents)
    private val total = Regex("^(sub)?total\\b")

    val words: Set<String> = (payments + documents).flatMap { it.split(' ') }.toSet()

    fun isShownBy(tokens: List<Token>, position: PositionReading?): Boolean =
        tokens.any { payment.containsMatchIn(it.text) } || isDocument(tokens) ||
            position?.showsPaidAmounts == true || hasFuelFollowedByPaidAmount(tokens)

    private fun isDocument(tokens: List<Token>): Boolean =
        tokens.any { document.containsMatchIn(it.text) } && tokens.any { total.containsMatchIn(it.text) }

    /**
     * O preço do litro nunca passa da faixa: um valor maior no lugar dele é o total da compra. Arla e
     * outros produtos não contam, porque são vendidos por embalagem.
     */
    private fun hasFuelFollowedByPaidAmount(tokens: List<Token>): Boolean {
        val relevant = tokens.filter { it.kind != TokenKind.PRICE_WORDS }
        return relevant.any { it.isKnownFuel && it.exceedsPriceRange } ||
            relevant.zipWithNext().any { (label, value) ->
                label.isKnownFuel && value.kind == TokenKind.AMOUNT && value.exceedsPriceRange
            }
    }

    private fun anyOf(expressions: List<String>) = Regex("\\b(${expressions.joinToString("|")})\\b")
}
