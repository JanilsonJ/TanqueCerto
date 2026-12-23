package com.tanquecerto.app.ui.common

import android.os.Bundle
import android.view.View
import com.tanquecerto.app.R
import com.tanquecerto.app.data.VehicleStore
import java.io.Serializable

/** Aviso da troca do carro em uso, com Desfazer. */
class CarSwitchUndo(savedState: Bundle?) {
    private data class Switch(val previous: String, val current: String) : Serializable

    private val notice = UndoNotice(savedState, KEY, Switch::class.java)

    fun save(outState: Bundle) = notice.save(outState)

    fun announce(host: View, above: View, store: VehicleStore, previous: String, current: String) =
        notice.announce(host, above, Switch(previous, current), message(host, store)) { store.select(it.previous) }

    fun restore(host: View, above: View, store: VehicleStore) =
        notice.restore(host, above, message(host, store)) { store.select(it.previous) }

    private fun message(host: View, store: VehicleStore): (Switch) -> String? = { switch ->
        store.getVehicles().firstOrNull { it.id == switch.current }
            ?.let { host.context.getString(R.string.switch_car_done, it.name) }
    }

    private companion object {
        const val KEY = "carSwitch"
    }
}
