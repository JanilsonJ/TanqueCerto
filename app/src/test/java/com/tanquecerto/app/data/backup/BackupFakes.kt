package com.tanquecerto.app.data.backup

import com.tanquecerto.app.data.Subscription
import com.tanquecerto.app.data.history.HistoryArchive
import com.tanquecerto.app.data.history.HistoryResult
import com.tanquecerto.app.data.history.HistorySnapshot
import com.tanquecerto.app.data.history.RestoreMode
import com.tanquecerto.app.domain.history.PriceReading
import com.tanquecerto.app.domain.history.Refuel

/** O histórico em memória, com as mesmas regras do banco e falhas a pedido. */
internal class FakeHistory(
    var refuels: List<Refuel> = emptyList(),
    var priceReadings: List<PriceReading> = emptyList(),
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
        reply(onResult, failsToLoad) { HistorySnapshot(refuels, priceReadings, unreadable) }

    override fun restore(
        refuels: List<Refuel>,
        priceReadings: List<PriceReading>,
        mode: RestoreMode,
        onResult: (HistoryResult<Set<String>>) -> Unit
    ): Subscription {
        beforeRestore(mode)
        if (mode == diesOn) return Subscription {}
        return reply(onResult, mode in failsToRestore) {
            if (mode == RestoreMode.REPLACE) {
                this.refuels = emptyList()
                this.priceReadings = emptyList()
            }
            val known = this.refuels.map { it.id }.toSet()
            val added = refuels.filterNot { it.id in known }
            this.refuels += added
            this.priceReadings = (this.priceReadings + priceReadings).distinct()
            added.map { it.id }.toSet()
        }
    }

    override fun deleteRefuels(ids: Set<String>, onResult: (HistoryResult<Unit>) -> Unit): Subscription =
        reply(onResult, fails = false) { refuels = refuels.filterNot { it.id in ids } }

    private fun <T> reply(onResult: (HistoryResult<T>) -> Unit, fails: Boolean, value: () -> T): Subscription {
        onResult(
            if (fails) HistoryResult.Failure(IllegalStateException("banco indisponível")) else HistoryResult.Success(value())
        )
        return Subscription {}
    }
}
