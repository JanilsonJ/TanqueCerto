package com.tanquecerto.app.data.history

import android.content.Context
import android.util.Log
import androidx.annotation.MainThread
import androidx.core.content.ContextCompat
import com.tanquecerto.app.data.Subscription
import com.tanquecerto.app.domain.history.PriceHistory
import com.tanquecerto.app.domain.history.PriceReading
import com.tanquecerto.app.domain.history.Refuel
import java.time.ZoneId
import java.util.concurrent.Executors

/** Tudo o que o banco guarda, para o backup. */
data class HistorySnapshot(
    val refuels: List<Refuel>,
    val priceReadings: List<PriceReading>,
    /** Linhas que esta versão não entende: continuam no banco, mas não vão no backup. */
    val unreadable: Int
)

enum class RestoreMode {
    /** Apaga tudo o que havia, inclusive as linhas que não dava para ler. */
    REPLACE,

    /** Só acrescenta o que falta: um abastecimento que já existe fica como está no aparelho. */
    MERGE
}

/** O que o backup usa do histórico. */
@MainThread
interface HistoryArchive {
    fun loadEverything(onResult: (HistoryResult<HistorySnapshot>) -> Unit): Subscription

    /**
     * Tudo ou nada: se algo falhar, o banco fica como estava. Responde com os ids dos abastecimentos
     * que não existiam e entraram, para que [deleteRefuels] possa desfazer.
     */
    fun restore(
        refuels: List<Refuel>,
        priceReadings: List<PriceReading>,
        mode: RestoreMode,
        onResult: (HistoryResult<Set<String>>) -> Unit
    ): Subscription

    fun deleteRefuels(ids: Set<String>, onResult: (HistoryResult<Unit>) -> Unit): Subscription
}

/**
 * Única porta para o banco do histórico, uma por processo. É chamada na thread principal, responde
 * nela e faz tudo na ordem dos pedidos: quem grava e lê em seguida vê o que gravou.
 *
 * Cada pedido devolve uma [Subscription]. A tela a cancela ao ser destruída e a resposta não chega
 * mais; uma gravação em andamento é concluída mesmo assim, e quem observa fica sabendo.
 */
@MainThread
class HistoryRepository internal constructor(
    private val database: HistoryDatabase,
    private val tasks: HistoryTasks,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
    private val now: () -> Long = System::currentTimeMillis,
    private val logUnreadable: (String) -> Unit = { Log.w(LOG_TAG, it) }
) : HistoryArchive {
    private val refuelListeners = ChangeListeners()
    private val priceListeners = ChangeListeners()

    /** Avisa que os abastecimentos mudaram. O ouvinte roda na thread principal. */
    fun observeRefuels(listener: () -> Unit): Subscription = refuelListeners.add(listener)

    /** Separado dos abastecimentos porque o serviço grava preços a cada leitura da tela. */
    fun observePriceReadings(listener: () -> Unit): Subscription = priceListeners.add(listener)

    /** Inclui ou substitui, pelo id. Salvar de novo um registro apagado desfaz a exclusão. */
    fun saveRefuel(refuel: Refuel, onResult: (HistoryResult<Unit>) -> Unit): Subscription =
        tasks.submit(onResult, refuelListeners::notifyChanged) { database.refuels().save(refuel.toEntity()) }

    /** Apagar o que já não existe conta como feito. */
    fun deleteRefuel(id: String, onResult: (HistoryResult<Unit>) -> Unit): Subscription =
        tasks.submit(onResult, refuelListeners::notifyChanged) { database.refuels().delete(id) }

    override fun deleteRefuels(ids: Set<String>, onResult: (HistoryResult<Unit>) -> Unit): Subscription =
        tasks.submit(onResult, refuelListeners::notifyChanged) {
            database.runInTransaction { ids.forEach(database.refuels()::delete) }
        }

    /**
     * Apaga um veículo com os abastecimentos dele. O veículo fica em outro arquivo, então
     * [deleteVehicle] roda dentro da transação, no fundo: se ele devolver falso ou o processo morrer
     * no meio, os abastecimentos voltam. Se só a confirmação do banco falhar, o veículo já saiu e eles
     * sobram. Nenhum abastecimento se perde sem o veículo ter sido excluído.
     */
    fun deleteVehicleWithRefuels(
        vehicleId: String,
        deleteVehicle: () -> Boolean,
        onResult: (HistoryResult<Unit>) -> Unit
    ): Subscription = tasks.submit(onResult, refuelListeners::notifyChanged) {
        database.runInTransaction {
            database.refuels().deleteOfVehicle(vehicleId)
            check(deleteVehicle()) { "O veículo não foi excluído; os abastecimentos dele ficam" }
        }
    }

    /** Sucesso com `null` quando o registro não existe ou não dá para ler. */
    fun findRefuel(id: String, onResult: (HistoryResult<Refuel?>) -> Unit): Subscription =
        tasks.submit(onResult) {
            readable(listOfNotNull(database.refuels().find(id)).decode(RefuelEntity::toDomain)).singleOrNull()
        }

    /** Do mais novo ao mais antigo. [vehicleId] nulo traz os de todos os veículos. */
    fun loadRefuels(vehicleId: String?, onResult: (HistoryResult<List<Refuel>>) -> Unit): Subscription =
        tasks.submit(onResult) {
            val dao = database.refuels()
            val rows = if (vehicleId == null) dao.all() else dao.ofVehicle(vehicleId)
            readable(rows.decode(RefuelEntity::toDomain))
        }

    /** Conta também as linhas que não dá para ler: excluir o veículo apaga todas. */
    fun countRefuelsOf(vehicleId: String, onResult: (HistoryResult<Int>) -> Unit): Subscription =
        tasks.submit(onResult) { database.refuels().countOfVehicle(vehicleId) }

    /**
     * Guarda preços recém-lidos da tela, nunca os digitados. O mesmo preço no mesmo dia fica uma
     * vez, e o que passou do prazo é apagado. O serviço não tem o que fazer com a falha, que já é
     * registrada: por isso [onResult] é opcional.
     */
    fun savePriceReadings(
        readings: List<PriceReading>,
        onResult: (HistoryResult<Unit>) -> Unit = {}
    ): Subscription = tasks.submit(onResult, priceListeners::notifyChanged) {
        if (readings.isEmpty()) return@submit
        val expired = readings.maxOf { it.atMillis } - PriceHistory.RETENTION.toMillis()
        database.runInTransaction {
            database.priceReadings().addMissing(readings.map { it.toEntity(zone()) })
            database.priceReadings().deleteBefore(expired)
        }
    }

    /** O prazo vale também para quem não leu mais nada: quem liga o widget ou abre o app chama. */
    fun deleteExpiredPriceReadings(nowMillis: Long): Subscription = tasks.submit(onResult = {}) {
        database.priceReadings().deleteBefore(nowMillis - PriceHistory.RETENTION.toMillis())
    }

    /** Da mais antiga à mais nova, como `PriceHistory.assess` recebe. */
    fun loadPriceReadings(appPackage: String, onResult: (HistoryResult<List<PriceReading>>) -> Unit): Subscription =
        tasks.submit(onResult) {
            readable(database.priceReadings().ofApp(appPackage).decode(PriceReadingEntity::toDomain))
        }

    fun deletePriceReadings(onResult: (HistoryResult<Unit>) -> Unit): Subscription =
        tasks.submit(onResult, priceListeners::notifyChanged) { database.priceReadings().deleteAll() }

    override fun loadEverything(onResult: (HistoryResult<HistorySnapshot>) -> Unit): Subscription =
        tasks.submit(onResult) {
            val refuels = database.refuels().all().decode(RefuelEntity::toDomain)
            val readings = database.priceReadings().all().decode(PriceReadingEntity::toDomain)
            HistorySnapshot(readable(refuels), readable(readings), refuels.unreadable + readings.unreadable)
        }

    override fun restore(
        refuels: List<Refuel>,
        priceReadings: List<PriceReading>,
        mode: RestoreMode,
        onResult: (HistoryResult<Set<String>>) -> Unit
    ): Subscription = tasks.submit(onResult, ::notifyEverything) {
        database.runInTransaction<Set<String>> {
            when (mode) {
                RestoreMode.REPLACE -> {
                    database.refuels().deleteAll()
                    database.priceReadings().deleteAll()
                }
                RestoreMode.MERGE -> Unit
            }
            val rows = database.refuels().addMissing(refuels.map { it.toEntity() })
            database.priceReadings().addMissing(priceReadings.map { it.toEntity(zone()) })
            // Um backup antigo traz preços que o app já teria apagado.
            database.priceReadings().deleteBefore(now() - PriceHistory.RETENTION.toMillis())
            refuels.zip(rows).filter { (_, row) -> row != RefuelDao.NOT_INSERTED }.map { (refuel, _) -> refuel.id }.toSet()
        }
    }

    private fun notifyEverything() {
        refuelListeners.notifyChanged()
        priceListeners.notifyChanged()
    }

    private fun <T> readable(decoded: Decoded<T>): List<T> {
        // O conteúdo fica fora do registro, que pode ser lido por outras ferramentas.
        if (decoded.unreadable > 0) {
            logUnreadable("${decoded.unreadable} registros ilegíveis no histórico; foram ignorados e preservados")
        }
        return decoded.values
    }

    companion object {
        private const val LOG_TAG = "TanqueCerto"

        private var shared: HistoryRepository? = null

        /** Sempre a mesma: é ela que põe os pedidos em ordem e avisa quem observa. */
        @MainThread
        fun from(context: Context): HistoryRepository = shared ?: create(context).also { shared = it }

        private fun create(context: Context) = HistoryRepository(
            HistoryDatabase.open(context),
            HistoryTasks(
                background = Executors.newSingleThreadExecutor(),
                main = ContextCompat.getMainExecutor(context.applicationContext),
                logFailure = { message, error -> Log.w(LOG_TAG, message, error) }
            )
        )
    }
}
