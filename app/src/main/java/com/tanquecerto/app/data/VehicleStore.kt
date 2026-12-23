package com.tanquecerto.app.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.core.content.edit
import com.tanquecerto.app.domain.Vehicle
import java.io.File

/**
 * Carros cadastrados e o carro em uso. A ordem de gravação é a ordem da lista.
 *
 * Só a linha do carro alterado é recodificada. As demais, inclusive as ilegíveis, voltam para o
 * arquivo como estavam, para que uma falha de leitura nunca vire perda de dados.
 */
class VehicleStore(
    private val preferences: SharedPreferences,
    private val legacyTankLiters: () -> Int?,
    private val logFailure: (String) -> Unit = { Log.w(LOG_TAG, it) }
) {
    private class Row(val line: String, val vehicle: Vehicle?) {
        val id: String get() = VehicleCodec.idOf(line)
    }

    private val observers = PreferenceObservers(preferences, setOf(KEY_VEHICLES, KEY_SELECTED))

    fun getVehicles(): List<Vehicle> = readRows().mapNotNull { it.vehicle }

    /** Linhas guardadas que esta versão não entende. */
    fun countUnreadable(): Int = readRows().count { it.vehicle == null }

    /** O texto gravado, com as linhas ilegíveis; `null` se não há nada ou não deu para ler. */
    fun storedText(): String? = try {
        preferences.getString(KEY_VEHICLES, null)
    } catch (_: ClassCastException) {
        logFailure("Lista de carros gravada em formato inesperado")
        null
    }

    /** Nunca grava: sem seleção válida, o carro em uso é o primeiro. */
    fun getSelectedVehicle(): Vehicle? = selectedAmong(getVehicles())

    /**
     * Acrescenta no fim e passa a usar. Repetir o mesmo id não duplica o carro. Como [update] e
     * [delete], devolve `false` quando a gravação em disco falha.
     */
    fun add(vehicle: Vehicle): Boolean = synchronized(writing) {
        val others = readRows().filterNot { it.vehicle?.id == vehicle.id }
        write(others + rowOf(vehicle)) { putString(KEY_SELECTED, vehicle.id) }
    }

    /** Mantém a posição na lista e o carro em uso. */
    fun update(vehicle: Vehicle): Boolean = synchronized(writing) {
        val rows = readRows()
        val previous = requireNotNull(rows.firstNotNullOfOrNull { row -> row.vehicle?.takeIf { it.id == vehicle.id } }) {
            "Carro a atualizar não existe"
        }
        val updated = rows.map { if (it.vehicle?.id == vehicle.id) rowOf(vehicle) else it }
        val saved = write(updated)
        if (saved) deleteIfUnused(previous.photoPath, updated)
        saved
    }

    /** Excluir um carro que já não existe conta como feito. */
    fun delete(id: String): Boolean = synchronized(writing) {
        val rows = readRows()
        val vehicles = rows.mapNotNull { it.vehicle }
        val removed = vehicles.firstOrNull { it.id == id } ?: return@synchronized true
        val wasSelected = selectedAmong(vehicles)?.id == id
        val remaining = rows.filterNot { it.vehicle?.id == id }
        val saved = write(remaining) {
            if (wasSelected) {
                val substitute = remaining.firstNotNullOfOrNull { it.vehicle }
                if (substitute == null) remove(KEY_SELECTED) else putString(KEY_SELECTED, substitute.id)
            }
        }
        if (saved) deleteIfUnused(removed.photoPath, remaining)
        saved
    }

    /**
     * Traz veículos de um backup, com as fotos já no lugar, em uma gravação só. Devolve `false`, e
     * nada muda, quando ela falha.
     *
     * @param selectedId passa a ser o carro em uso só ao substituir ou se não houver nenhum.
     * @param pendingHistory gravado junto com os veículos, sai depois em [pendingHistory]: diz que eles já
     * são os do backup e que falta trocar o histórico.
     * @param replaceAll apaga os que havia, inclusive as linhas ilegíveis. Sem ele, quem já existe com
     * o mesmo id é trocado no lugar, mesmo que a linha dele esteja ilegível, e os outros entram no fim.
     */
    fun restore(
        vehicles: List<Vehicle>,
        selectedId: String?,
        replaceAll: Boolean,
        pendingHistory: String? = null
    ): Boolean = synchronized(writing) {
        val previous = readRows()
        val rows = if (replaceAll) vehicles.map(::rowOf) else merged(previous, vehicles)
        val keepsSelection = !replaceAll && previous.any { it.vehicle != null }
        val saved = write(rows) {
            if (!keepsSelection) putString(KEY_SELECTED, selectedId)
            if (pendingHistory != null) putString(KEY_PENDING_HISTORY, pendingHistory)
        }
        if (saved) previous.forEach { deleteIfUnused(it.vehicle?.photoPath, rows) }
        saved
    }

    fun pendingHistory(): String? = preferences.getString(KEY_PENDING_HISTORY, null)

    fun forgetPendingHistory() {
        preferences.edit { remove(KEY_PENDING_HISTORY) }
    }

    private fun merged(previous: List<Row>, vehicles: List<Vehicle>): List<Row> {
        val incomingIds = vehicles.map { it.id }.toSet()
        val missing = vehicles.associateByTo(linkedMapOf()) { it.id }
        // Cada id sai de `missing` uma vez só: nunca ficam duas linhas do mesmo carro.
        return previous.mapNotNull { row ->
            if (row.id in incomingIds) missing.remove(row.id)?.let(::rowOf) else row
        } + missing.values.map(::rowOf)
    }

    fun select(id: String) {
        preferences.edit().putString(KEY_SELECTED, id).apply()
    }

    /** O ouvinte roda na thread principal e pode ser chamado mais de uma vez por alteração. */
    fun observe(listener: () -> Unit): Subscription = observers.add(listener)

    private fun selectedAmong(vehicles: List<Vehicle>): Vehicle? {
        val selectedId = preferences.getString(KEY_SELECTED, null)
        return vehicles.firstOrNull { it.id == selectedId } ?: vehicles.firstOrNull()
    }

    private fun readRows(): List<Row> {
        val tank = legacyTankLiters()
        return preferences.getString(KEY_VEHICLES, null).orEmpty()
            .split('\n')
            .filter(String::isNotBlank)
            .mapIndexed { index, line ->
                val vehicle = VehicleCodec.decode(line, tank)
                // O conteúdo fica fora do registro: tem o nome que a pessoa deu ao carro.
                if (vehicle == null) logFailure("Carro ilegível na linha ${index + 1}; a linha foi preservada")
                Row(line, vehicle)
            }
    }

    private fun rowOf(vehicle: Vehicle) = Row(VehicleCodec.encode(vehicle), vehicle)

    /** Grava de forma síncrona: a foto antiga só pode sumir depois que o carro estiver em disco. */
    private fun write(rows: List<Row>, changeTheRest: SharedPreferences.Editor.() -> Unit = {}): Boolean {
        val previousVehicles = preferences.getString(KEY_VEHICLES, null)
        val previousSelection = preferences.getString(KEY_SELECTED, null)
        val previousPendingHistory = pendingHistory()
        val editor = preferences.edit().putString(KEY_VEHICLES, rows.joinToString("\n") { it.line })
        editor.changeTheRest()
        val saved = editor.commit()
        if (!saved) {
            logFailure("Falha ao gravar os carros")
            // O Android aplica a alteração na memória mesmo quando o disco falha: desfazer mantém
            // a tela igual ao que está gravado e permite tentar de novo.
            preferences.edit()
                .putString(KEY_VEHICLES, previousVehicles)
                .putString(KEY_SELECTED, previousSelection)
                .putString(KEY_PENDING_HISTORY, previousPendingHistory)
                .apply()
        }
        return saved
    }

    private fun deleteIfUnused(photoPath: String?, rows: List<Row>) {
        if (photoPath == null || rows.any { it.vehicle?.photoPath == photoPath }) return
        val photo = File(photoPath)
        if (!photo.delete() && photo.exists()) logFailure("Não foi possível apagar a foto de um carro")
    }

    companion object {
        internal const val PREFERENCES = "fuel_float_preferences"
        private const val KEY_VEHICLES = "vehicles"
        private const val KEY_SELECTED = "selected_vehicle"
        private const val KEY_PENDING_HISTORY = "pending_history"
        private const val LOG_TAG = "TanqueCerto"

        /**
         * Gravar é ler a lista, mudar e escrever. A exclusão vem do fundo, junto com a do histórico,
         * e cada tela tem a sua instância: a trava é uma só para nenhuma desfazer a outra.
         */
        private val writing = Any()

        fun from(context: Context): VehicleStore {
            val settings = SettingsStore.from(context)
            return VehicleStore(
                context.applicationContext.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE),
                { settings.legacyTankLiters }
            )
        }
    }
}
