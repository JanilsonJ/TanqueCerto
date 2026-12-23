package com.tanquecerto.app.data.backup

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream

enum class WriteOutcome {
    WRITTEN,

    /** O arquivo não abriu para gravação. */
    NOT_STARTED,

    /** O que havia no arquivo se perdeu, e o que ficou não é o backup. */
    BROKEN
}

/**
 * Onde o backup vai ser gravado. O arquivo já existe: o seletor do Android o cria vazio ou devolve um
 * antigo, com conteúdo, quando a pessoa escolhe gravar por cima.
 */
interface BackupDestination {
    /** `true` só com certeza: sem conseguir ler, responde que há conteúdo. */
    fun isEmpty(): Boolean

    /** Corta o que havia antes de gravar: não há como trocar o conteúdo de uma vez só. */
    fun write(bytes: ByteArray): WriteOutcome

    /** Apaga o arquivo, quando o outro app permite. */
    fun discard()
}

/**
 * Lê e grava os arquivos escolhidos pela pessoa. Quem responde pela URI é outro app, que pode falhar
 * com qualquer exceção ou mandar dados sem fim: nada disso pode derrubar este. Fora da thread principal.
 */
class BackupDocuments(private val resolver: ContentResolver) {
    sealed interface Reading {
        class Bytes(val value: ByteArray) : Reading

        data object TooLarge : Reading

        /** O arquivo sumiu, a permissão acabou ou o outro app falhou. */
        data object Unavailable : Reading
    }

    fun read(uri: Uri, maxBytes: Int): Reading {
        // Um `file:` apontaria para os arquivos do próprio app, que outro app não pode mandar abrir.
        if (uri.scheme != ContentResolver.SCHEME_CONTENT) return Reading.Unavailable
        return guarded("Falha ao ler o arquivo") {
            resolver.openInputStream(uri)?.use { input ->
                input.readUpTo(maxBytes)?.let(Reading::Bytes) ?: Reading.TooLarge
            }
        } ?: Reading.Unavailable
    }

    fun destination(uri: Uri): BackupDestination = object : BackupDestination {
        override fun isEmpty(): Boolean = guarded("Falha ao ver se o arquivo está vazio") {
            resolver.openInputStream(uri)?.use { it.read() < 0 }
        } == true

        override fun write(bytes: ByteArray): WriteOutcome {
            // Só com "w", um arquivo maior deixaria a sobra no fim.
            val output = guarded("Falha ao abrir o arquivo para gravação") { resolver.openOutputStream(uri, "wt") }
                ?: return WriteOutcome.NOT_STARTED
            val intact = guarded("Falha ao gravar o arquivo") {
                output.use { it.write(bytes) }
                // Lê de volta: a pessoa pode desinstalar o app confiando neste arquivo.
                resolver.openInputStream(uri)?.use { it.matches(bytes) }
            }
            return if (intact == true) WriteOutcome.WRITTEN else WriteOutcome.BROKEN
        }

        override fun discard() {
            guarded("Falha ao apagar o arquivo que não serve") { DocumentsContract.deleteDocument(resolver, uri) }
        }
    }

    private fun <T> guarded(message: String, operation: () -> T): T? = try {
        operation()
    } catch (error: IOException) {
        Log.w(LOG_TAG, message, error)
        null
    } catch (error: RuntimeException) {
        Log.w(LOG_TAG, message, error)
        null
    }

    private companion object {
        const val LOG_TAG = "TanqueCerto"
    }
}

/** Compara sem guardar: faltar memória com o arquivo já cortado deixaria o backup pela metade. */
internal fun InputStream.matches(expected: ByteArray): Boolean {
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    var compared = 0
    while (true) {
        val count = read(buffer)
        if (count < 0) return compared == expected.size
        if (compared + count > expected.size) return false
        if ((0 until count).any { buffer[it] != expected[compared + it] }) return false
        compared += count
    }
}

/** Tudo o que há para ler, ou `null` se passar de [maxBytes]. Nunca guarda mais que isso. */
internal fun InputStream.readUpTo(maxBytes: Int): ByteArray? {
    val content = ByteArrayOutputStream()
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    while (true) {
        val count = read(buffer)
        if (count < 0) return content.toByteArray()
        if (content.size() + count > maxBytes) return null
        content.write(buffer, 0, count)
    }
}
