package com.tanquecerto.app.data.history

import android.database.SQLException
import com.tanquecerto.app.data.Subscription
import java.util.concurrent.Executor

/** O que voltou do banco. A falha já foi registrada; a tela só escolhe o que dizer. */
sealed interface HistoryResult<out T> {
    data class Success<T>(val value: T) : HistoryResult<T>

    data class Failure(val cause: Exception) : HistoryResult<Nothing>
}

/** Executa no fundo e responde na thread principal, na ordem em que foi pedido. */
internal class HistoryTasks(
    private val background: Executor,
    private val main: Executor,
    private val logFailure: (String, Exception) -> Unit
) {
    /**
     * Cancelar descarta só a resposta: o que foi pedido, inclusive uma gravação, é feito. Pedido e
     * cancelamento são da thread principal, então nada chega depois do cancelamento.
     *
     * [onSuccess] roda mesmo com a resposta cancelada, depois dela.
     */
    fun <T> submit(
        onResult: (HistoryResult<T>) -> Unit,
        onSuccess: () -> Unit = {},
        operation: () -> T
    ): Subscription {
        val reply = Reply(onResult)
        background.execute {
            val result = attempt(operation)
            main.execute {
                reply.deliver(result)
                if (result is HistoryResult.Success) onSuccess()
            }
        }
        return reply
    }

    /** Só falha de banco vira resultado; defeito de programação continua aparecendo como tal. */
    private fun <T> attempt(operation: () -> T): HistoryResult<T> = try {
        HistoryResult.Success(operation())
    } catch (error: SQLException) {
        failure(error)
    } catch (error: IllegalStateException) {
        // É como o Room recusa um banco de outra versão ou alterado por fora.
        failure(error)
    }

    private fun failure(error: Exception): HistoryResult.Failure {
        logFailure("Falha no histórico", error)
        return HistoryResult.Failure(error)
    }

    /** Soltar a função no cancelamento também solta a tela que ela segura. */
    private class Reply<T>(private var onResult: ((HistoryResult<T>) -> Unit)?) : Subscription {
        fun deliver(result: HistoryResult<T>) {
            val receiver = onResult
            onResult = null
            receiver?.invoke(result)
        }

        override fun cancel() {
            onResult = null
        }
    }
}

/** Quem quer saber que algo mudou. Só para a thread principal. */
internal class ChangeListeners {
    private class Entry(val listener: () -> Unit)

    private val active = linkedSetOf<Entry>()

    fun add(listener: () -> Unit): Subscription {
        val entry = Entry(listener)
        active += entry
        return Subscription { active -= entry }
    }

    /** Quem for cancelado por outro ouvinte durante o aviso já não é chamado. */
    fun notifyChanged() = active.toList().forEach { if (it in active) it.listener() }
}
