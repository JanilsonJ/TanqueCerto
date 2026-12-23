package com.tanquecerto.app.data.backup

import android.content.Context
import android.util.Log
import com.tanquecerto.app.domain.backup.BackupContent
import com.tanquecerto.app.domain.backup.BackupDecoder
import com.tanquecerto.app.domain.backup.BackupDecoding
import com.tanquecerto.app.domain.backup.BackupEncoder
import com.tanquecerto.app.domain.backup.BackupFile
import com.tanquecerto.app.domain.backup.BackupOrigin
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID

/**
 * O histórico que vai ficar depois de "Substituir tudo", guardado enquanto o antigo não é apagado. Só
 * é lido se o processo morrer nesse intervalo. Usa o formato do backup, sem as fotos.
 */
class PendingHistory(filesDir: File, private val logFailure: (String) -> Unit = { Log.w(LOG_TAG, it) }) {
    private val directory = File(filesDir, DIRECTORY)

    /** Devolve o nome para [read], ou `null` se não gravou. Fora da thread principal. */
    fun save(content: BackupContent): String? {
        // De uma restauração que parou antes de trocar os veículos.
        delete()
        directory.mkdirs()
        val name = UUID.randomUUID().toString()
        val origin = BackupOrigin(System.currentTimeMillis(), appVersion = "")
        val file = BackupFile.Full(origin, content.copy(vehicles = content.vehicles.map { it.copy(photo = null) }))
        return try {
            FileOutputStream(File(directory, name)).use { output ->
                output.write(BackupEncoder.encode(file).toByteArray())
                // Tem de estar no disco antes da marca que aponta para ele.
                output.fd.sync()
            }
            name
        } catch (error: IOException) {
            logFailure("Não foi possível guardar o histórico a restaurar: ${error.message}")
            delete()
            null
        }
    }

    /** `null` se o arquivo sumiu ou não abre. */
    fun read(name: String): BackupContent? {
        val decoding = try {
            BackupDecoder.decode(File(directory, name).readBytes(), sharedVehicleId = "")
        } catch (error: IOException) {
            logFailure("Não foi possível ler o histórico a restaurar: ${error.message}")
            return null
        }
        val content = ((decoding as? BackupDecoding.Success)?.file as? BackupFile.Full)?.content
        if (content == null) logFailure("O histórico a restaurar está ilegível")
        return content
    }

    fun delete() {
        directory.listFiles()?.forEach { file ->
            if (!file.delete() && file.exists()) logFailure("Não foi possível apagar o histórico já restaurado")
        }
    }

    companion object {
        private const val DIRECTORY = "pending_history"
        private const val LOG_TAG = "TanqueCerto"

        fun from(context: Context) = PendingHistory(context.applicationContext.filesDir)
    }
}
