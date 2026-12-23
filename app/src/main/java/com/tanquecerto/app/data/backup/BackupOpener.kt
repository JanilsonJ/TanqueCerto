package com.tanquecerto.app.data.backup

import android.content.Context
import android.net.Uri
import android.util.Log
import com.tanquecerto.app.data.VehicleImages
import com.tanquecerto.app.domain.backup.BackupDecoder
import com.tanquecerto.app.domain.backup.BackupDecoding
import com.tanquecerto.app.domain.backup.BackupFile
import com.tanquecerto.app.domain.backup.BackupKeys
import com.tanquecerto.app.domain.backup.BackupLimits
import com.tanquecerto.app.domain.backup.BackupPlace
import com.tanquecerto.app.domain.backup.BackupProblem
import com.tanquecerto.app.domain.backup.BackupSection

sealed interface OpenedBackup {
    data class Ready(val file: BackupFile) : OpenedBackup

    data class Refused(val problem: BackupProblem) : OpenedBackup

    data object Unavailable : OpenedBackup
}

/** Abre e valida um arquivo por inteiro, inclusive as fotos. Fora da thread principal. */
class BackupOpener(
    private val read: (Uri) -> BackupDocuments.Reading,
    private val opensAsPhoto: (ByteArray) -> Boolean
) {
    fun open(uri: Uri, sharedVehicleId: String): OpenedBackup = try {
        when (val reading = read(uri)) {
            BackupDocuments.Reading.Unavailable -> OpenedBackup.Unavailable
            BackupDocuments.Reading.TooLarge -> OpenedBackup.Refused(BackupProblem.TooLarge)
            is BackupDocuments.Reading.Bytes -> when (val decoding = BackupDecoder.decode(reading.value, sharedVehicleId)) {
                is BackupDecoding.Refused -> OpenedBackup.Refused(decoding.problem)
                is BackupDecoding.Success ->
                    brokenPhoto(decoding.file)?.let(OpenedBackup::Refused) ?: OpenedBackup.Ready(decoding.file)
            }
        }
    } catch (error: OutOfMemoryError) {
        Log.w(LOG_TAG, "Arquivo grande demais para a memória", error)
        OpenedBackup.Refused(BackupProblem.TooLarge)
    }

    /** O domínio só reconhece o começo de um JPEG; se a imagem abre, quem sabe é o Android. */
    private fun brokenPhoto(file: BackupFile): BackupProblem? {
        val vehicles = when (file) {
            is BackupFile.Full -> file.content.vehicles
            is BackupFile.SharedVehicle -> return null
        }
        val index = vehicles.indexOfFirst { item -> item.photo?.let { !opensAsPhoto(it.bytes()) } == true }
        if (index < 0) return null
        return BackupProblem.InvalidValue(BackupPlace(BackupSection.VEHICLE, index + 1, BackupKeys.PHOTO))
    }

    companion object {
        private const val LOG_TAG = "TanqueCerto"

        fun from(context: Context): BackupOpener {
            val documents = BackupDocuments(context.applicationContext.contentResolver)
            return BackupOpener(
                read = { documents.read(it, BackupLimits.MAX_FILE_BYTES) },
                opensAsPhoto = VehicleImages.from(context)::isStandard
            )
        }
    }
}
