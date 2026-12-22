package com.tanquecerto.app.data.history

import android.database.SQLException
import com.tanquecerto.app.data.Subscription
import java.util.concurrent.Executor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryTasksTest {
    /** Guarda o que foi pedido para o teste escolher quando roda. */
    private class Queue : Executor {
        private val pending = ArrayDeque<Runnable>()

        override fun execute(command: Runnable) {
            pending += command
        }

        fun runAll() {
            while (pending.isNotEmpty()) pending.removeFirst().run()
        }
    }

    private val background = Queue()
    private val main = Queue()
    private val failures = mutableListOf<Exception>()
    private val tasks = HistoryTasks(background, main) { _, error -> failures += error }
    private val events = mutableListOf<String>()

    private fun submit(operation: () -> Int) = tasks.submit(
        onResult = { events += "resposta $it" },
        onSuccess = { events += "aviso" },
        operation = operation
    )

    @Test
    fun answersOnTheMainThreadAndThenNotifies() {
        submit { 7 }

        background.runAll()
        assertTrue(events.isEmpty())

        main.runAll()
        assertEquals(listOf("resposta ${HistoryResult.Success(7)}", "aviso"), events)
    }

    @Test
    fun databaseFailureIsLoggedAndDeliveredWithoutNotifying() {
        for (error in listOf(SQLException(), IllegalStateException("migração"))) {
            events.clear()
            failures.clear()

            submit { throw error }
            background.runAll()
            main.runAll()

            assertEquals(listOf("resposta ${HistoryResult.Failure(error)}"), events)
            assertSame(error, failures.single())
        }
    }

    @Test
    fun programmingErrorIsNotHidden() {
        submit { throw IllegalArgumentException("defeito") }

        assertThrows(IllegalArgumentException::class.java) { background.runAll() }
    }

    @Test
    fun cancellingBeforeTheOperationStillRunsItAndNotifies() {
        var ran = false
        submit { ran = true; 1 }.cancel()

        background.runAll()
        main.runAll()

        assertTrue(ran)
        assertEquals(listOf("aviso"), events)
    }

    @Test
    fun cancellingWithTheAnswerOnTheWayDropsIt() {
        val request = submit { 1 }

        background.runAll()
        request.cancel()
        main.runAll()

        assertEquals(listOf("aviso"), events)
    }

    @Test
    fun listenersHearUntilCancelled() {
        val listeners = ChangeListeners()
        var calls = 0
        val listener: () -> Unit = { calls++ }
        val first = listeners.add(listener)
        listeners.add(listener)

        listeners.notifyChanged()
        assertEquals(2, calls)

        first.cancel()
        listeners.notifyChanged()
        assertEquals(3, calls)
    }

    @Test
    fun listenerCancelledDuringTheNotificationIsNotCalled() {
        val listeners = ChangeListeners()
        var calls = 0
        lateinit var second: Subscription
        listeners.add { second.cancel() }
        second = listeners.add { calls++ }

        listeners.notifyChanged()

        assertEquals(0, calls)
    }
}
