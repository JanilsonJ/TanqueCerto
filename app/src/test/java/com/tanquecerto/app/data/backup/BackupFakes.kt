package com.tanquecerto.app.data.backup

import com.tanquecerto.app.data.Subscription
import com.tanquecerto.app.data.history.AddedRecords
import com.tanquecerto.app.data.history.HistoryArchive
import com.tanquecerto.app.data.history.HistoryResult
import com.tanquecerto.app.data.history.HistorySnapshot
import com.tanquecerto.app.data.history.RestoreMode
import com.tanquecerto.app.domain.history.PriceComparison
import com.tanquecerto.app.domain.history.PriceReading
import com.tanquecerto.app.domain.history.Refuel

/** O histórico em memória, com as mesmas regras do banco e falhas a pedido. */
internal class FakeHistory(
    var refuels: List<Refuel> = emptyList(),
    var priceReadings: List<PriceReading> = emptyList(),
    var comparisons: List<PriceComparison> = emptyList(),
    private val unreadable: Int = 0
) : HistoryArchive {
    var failsToLoad = false

    /** Os modos em que [restore] falha, sem mudar nada. */
    val failsToRestore = mutableSetOf<RestoreMode>()

    /** O modo em que o processo morre: nada é gravado e ninguém responde. */
    var diesOn: RestoreMode? = null

    /** Roda antes de cada gravação, para conferir a ordem. */
    var beforeRestore: (RestoreMode) -> Unit = {}

    override fun loadEverything(onResult: (HistoryResult<HistorySnapshot>) -> Unit): Subscription =
        reply(onResult, failsToLoad) { HistorySnapshot(refuels, priceReadings, comparisons, unreadable) }

    override fun restore(
        refuels: List<Refuel>,
        priceReadings: List<PriceReading>,
        comparisons: List<PriceComparison>,
        mode: RestoreMode,
        onResult: (HistoryResult<AddedRecords>) -> Unit
    ): Subscription {
        beforeRestore(mode)
        if (mode == diesOn) return Subscription {}
        return reply(onResult, mode in failsToRestore) {
            if (mode == RestoreMode.REPLACE) {
                this.refuels = emptyList()
                this.priceReadings = emptyList()
                this.comparisons = emptyList()
            }
            val newRefuels = refuels.filterNot { new -> this.refuels.any { it.id == new.id } }
            val newComparisons = comparisons.filterNot { new -> this.comparisons.any { it.id == new.id } }
            this.refuels += newRefuels
            this.priceReadings = (this.priceReadings + priceReadings).distinct()
            this.comparisons += newComparisons
            AddedRecords(newRefuels.map { it.id }.toSet(), newComparisons.map { it.id }.toSet())
        }
    }

    override fun deleteAdded(added: AddedRecords, onResult: (HistoryResult<Unit>) -> Unit): Subscription =
        reply(onResult, fails = false) {
            refuels = refuels.filterNot { it.id in added.refuels }
            comparisons = comparisons.filterNot { it.id in added.comparisons }
        }

    private fun <T> reply(onResult: (HistoryResult<T>) -> Unit, fails: Boolean, value: () -> T): Subscription {
        onResult(
            if (fails) HistoryResult.Failure(IllegalStateException("banco indisponível")) else HistoryResult.Success(value())
        )
        return Subscription {}
    }
}
