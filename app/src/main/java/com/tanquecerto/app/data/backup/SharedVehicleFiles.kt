package com.tanquecerto.app.data.backup

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.backup.BackupEncoder
import com.tanquecerto.app.domain.backup.BackupFile
import com.tanquecerto.app.domain.backup.BackupOrigin
import java.io.File
import java.io.IOException
import java.text.Normalizer
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Arquivos de veículo a caminho de outro app, no cache. Quem recebe lê quando quiser, então nenhum
 * envio mexe no arquivo do anterior; o que passou de um dia é apagado no envio seguinte.
 */
class SharedVehicleFiles(
    private val directory: File,
    private val origin: () -> BackupOrigin,
    private val now: () -> Long = System::currentTimeMillis,
    private val logFailure: (String) -> Unit = { Log.w(LOG_TAG, it) }
) {
    /** `null` se não gravou. Fora da thread principal. */
    fun create(vehicle: Vehicle): File? {
        deleteOld()
        val folder = File(directory, UUID.randomUUID().toString())
        folder.mkdirs()
        val file = File(folder, sharedFileName(vehicle.name))
        return try {
            file.writeText(BackupEncoder.encode(BackupFile.SharedVehicle(origin(), vehicle)))
            file
        } catch (error: IOException) {
            logFailure("Não foi possível gravar o veículo para compartilhar: ${error.message}")
            folder.deleteRecursively()
            null
        }
    }

    private fun deleteOld() {
        val limit = now() - TimeUnit.DAYS.toMillis(1)
        directory.listFiles()?.filter { it.lastModified() < limit }?.forEach { it.deleteRecursively() }
    }

    companion object {
        private const val LOG_TAG = "TanqueCerto"

        /** O mesmo caminho de `res/xml/shared_files.xml`. */
        private const val DIRECTORY = "shared_vehicles"

        fun from(context: Context): SharedVehicleFiles {
            val app = context.applicationContext
            return SharedVehicleFiles(File(app.cacheDir, DIRECTORY), { currentOrigin(app) })
        }

        /** O endereço que outro app consegue abrir, com a permissão dada no envio. */
        fun uriOf(context: Context, file: File): Uri =
            FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    }
}

private const val MAX_NAME_LENGTH = 40
private val accents = Regex("\\p{Mn}+")
private val unsafe = Regex("[^a-z0-9]+")

/** "Onix da Bia" vira "tanquecerto-onix-da-bia.json". O nome é livre e pode trazer até barra. */
internal fun sharedFileName(vehicleName: String): String {
    val plain = Normalizer.normalize(vehicleName, Normalizer.Form.NFD).replace(accents, "").lowercase()
    val name = plain.replace(unsafe, "-").take(MAX_NAME_LENGTH).trim('-')
    return listOf("tanquecerto", name.ifEmpty { "veiculo" }).joinToString("-", postfix = ".json")
}
