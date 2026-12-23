package com.tanquecerto.app.data.backup

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream

/** Onde o backup vai ser gravado. O arquivo já existe, vazio: quem o cria é o seletor do Android. */
interface BackupDestination {
    /** `false` se o que ficou gravado não é igual a [bytes]. */
    fun write(bytes: ByteArray): Boolean

    /** Apaga o arquivo que não serve, quando o outro app permite. */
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
        /** Lê de volta: a pessoa pode desinstalar o app confiando neste arquivo. */
        override fun write(bytes: ByteArray): Boolean = guarded("Falha ao gravar o arquivo") {
            // "wt" corta o que havia: só com "w", um arquivo maior deixaria a sobra no fim.
            resolver.openOutputStream(uri, "wt")?.use { it.write(bytes) } ?: return@guarded false
            resolver.openInputStream(uri)?.use { it.readUpTo(bytes.size) }.contentEquals(bytes)
        } == true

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
