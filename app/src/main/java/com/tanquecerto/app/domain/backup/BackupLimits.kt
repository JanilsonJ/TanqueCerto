package com.tanquecerto.app.domain.backup

/**
 * Até onde um arquivo é aceito. Protegem de arquivo hostil sem recusar o que o próprio app grava: por
 * isso são mais largos que as faixas do cadastro, que já foram outras em versões antigas.
 */
object BackupLimits {
    private const val MIB = 1024 * 1024

    /**
     * O arquivo inteiro. As fotos ocupam no máximo dois terços; no resto cabem anos de abastecimentos e
     * mais de cem comparações por dia durante todo o prazo delas.
     */
    const val MAX_FILE_BYTES = 24 * MIB

    /** Uma foto de 1.280 px não chega perto disto. */
    const val MAX_PHOTO_BYTES = 2 * MIB

    /** Soma das fotos na exportação; em base64 elas crescem um terço. */
    const val MAX_PHOTOS_BYTES = 12 * MIB

    /** O formato usa quatro níveis. */
    internal const val MAX_DEPTH = 8

    /** Valores do arquivo inteiro: cada um vira um objeto na memória, por menor que seja o texto. */
    internal const val MAX_VALUES = 500_000

    internal const val MAX_VEHICLES = 200
    internal const val MAX_TEXT_LENGTH = 500
    internal const val MAX_ID_LENGTH = 100
    internal val KM_PER_LITER = 0.01..1_000.0
    internal val TANK_LITERS = 1..10_000
    internal val REMINDER_KM = 1..1_000_000
    internal val PRICE_THOUSANDTHS = 1..1_000_000

    /** De 1970 ao fim de 2099. */
    internal val MOMENTS = 1L..4_102_444_799_999L
}
