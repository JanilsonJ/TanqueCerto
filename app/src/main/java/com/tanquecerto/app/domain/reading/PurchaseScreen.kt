package com.tanquecerto.app.domain.reading

/**
 * Reconhece extrato, comprovante e fechamento de compra. Neles o valor ao lado do combustível é o que
 * foi pago, e um abastecimento pequeno cabe na faixa do preço por litro: a tela inteira é descartada.
 */
internal object PurchaseScreen {
    private val expressions = listOf(
        "creditos gerados", "credito gerado", "sua compra", "comprovante", "cupom fiscal", "finalizar pagamento", "valor pago"
    )
    private val expression = Regex("\\b(${expressions.joinToString("|")})\\b")

    val words: Set<String> = expressions.flatMap { it.split(' ') }.toSet()

    fun isShownBy(tokens: List<Token>, position: PositionReading?): Boolean =
        tokens.any { expression.containsMatchIn(it.text) } || position?.showsPaidAmounts == true ||
            hasLabelFollowedByPaidAmount(tokens)

    /** O preço do litro nunca passa da faixa: um valor maior no lugar dele é o total da compra. */
    private fun hasLabelFollowedByPaidAmount(tokens: List<Token>): Boolean {
        val relevant = tokens.filter { it.kind != TokenKind.PRICE_WORDS }
        return relevant.any { it.kind == TokenKind.LABEL && it.exceedsPriceRange } ||
            relevant.zipWithNext().any { (label, value) ->
                label.kind == TokenKind.LABEL && value.kind == TokenKind.AMOUNT && value.exceedsPriceRange
            }
    }
}
