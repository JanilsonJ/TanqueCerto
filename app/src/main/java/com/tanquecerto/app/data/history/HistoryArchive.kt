package com.tanquecerto.app.data.history

import androidx.annotation.MainThread
import com.tanquecerto.app.data.Subscription
import com.tanquecerto.app.domain.history.PriceComparison
import com.tanquecerto.app.domain.history.PriceReading
import com.tanquecerto.app.domain.history.Refuel

/** Tudo o que o banco guarda, para o backup. */
data class HistorySnapshot(
    val refuels: List<Refuel>,
    val priceReadings: List<PriceReading>,
    /** Da mais nova à mais antiga. */
    val comparisons: List<PriceComparison>,
    /** Linhas que esta versão não entende: continuam no banco, mas não vão no backup. */
    val unreadable: Int
)

enum class RestoreMode {
    /** Apaga tudo o que havia, inclusive as linhas que não dava para ler. */
    REPLACE,

    /** Só acrescenta o que falta: um abastecimento que já existe fica como está no aparelho. */
    MERGE
}

/**
 * Os ids do que uma restauração incluiu. O que já existia não está aqui. As leituras de preço também
 * não: são verdadeiras, não têm id e ficam mesmo quando o resto é desfeito.
 */
data class AddedRecords(val refuels: Set<String>, val comparisons: Set<String>)

/** O que o backup usa do histórico. */
@MainThread
interface HistoryArchive {
    fun loadEverything(onResult: (HistoryResult<HistorySnapshot>) -> Unit): Subscription

    /**
     * Tudo ou nada: se algo falhar, o banco fica como estava. Responde com o que não existia e
     * entrou, para que [deleteAdded] possa desfazer.
     */
    fun restore(
        refuels: List<Refuel>,
        priceReadings: List<PriceReading>,
        comparisons: List<PriceComparison>,
        mode: RestoreMode,
        onResult: (HistoryResult<AddedRecords>) -> Unit
    ): Subscription

    /** Tudo ou nada. Apagar o que já não existe conta como feito. */
    fun deleteAdded(added: AddedRecords, onResult: (HistoryResult<Unit>) -> Unit): Subscription
}
