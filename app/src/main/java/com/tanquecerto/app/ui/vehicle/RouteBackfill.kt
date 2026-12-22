package com.tanquecerto.app.ui.vehicle

import android.content.Context
import android.util.Log
import androidx.core.content.ContextCompat
import com.tanquecerto.app.data.VehicleStore
import com.tanquecerto.app.data.catalog.CatalogEntry
import com.tanquecerto.app.data.catalog.CatalogRepository
import com.tanquecerto.app.domain.ConsumptionPair
import com.tanquecerto.app.domain.SavedVersion
import com.tanquecerto.app.domain.UsageProfile
import com.tanquecerto.app.domain.Vehicle
import java.util.concurrent.Executors

/** Carro da tabela salvo antes de o app guardar cidade e estrada. */
private fun needsRoutes(car: Vehicle): Boolean =
    car.usage != null && car.city == null && car.road == null && SavedVersion.parse(car.version) != null

/** [car] com cidade e estrada da tabela; `null` se não precisa ou a versão não é reconhecida. */
fun withTableRoutes(car: Vehicle, entries: List<CatalogEntry>): Vehicle? {
    if (!needsRoutes(car)) return null
    val entry = findEntry(entries, car) ?: return null
    fun pair(usage: UsageProfile) = entry.consumption(usage).let {
        ConsumptionPair(it.ethanolKmPerLiter, it.gasolineKmPerLiter)
    }
    return car.copy(city = pair(UsageProfile.CITY), road = pair(UsageProfile.ROAD))
}

/**
 * Completa os carros já salvos. O catálogo é lido fora da thread principal e só quando há o que
 * completar; a gravação volta para ela, onde as telas também gravam.
 */
fun backfillRoutes(context: Context) {
    val store = VehicleStore.from(context)
    if (store.getVehicles().none(::needsRoutes)) return
    val executor = Executors.newSingleThreadExecutor()
    executor.execute {
        try {
            val entries = CatalogRepository.load(context).entries
            ContextCompat.getMainExecutor(context).execute {
                store.getVehicles().forEach { car -> withTableRoutes(car, entries)?.let(store::update) }
            }
        } catch (error: IllegalStateException) {
            Log.w("TanqueCerto", "Catálogo indisponível; cidade e estrada ficam para depois", error)
        }
    }
    executor.shutdown()
}
