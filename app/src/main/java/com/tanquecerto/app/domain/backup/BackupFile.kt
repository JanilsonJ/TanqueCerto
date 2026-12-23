package com.tanquecerto.app.domain.backup

import com.tanquecerto.app.domain.UserSettings
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.history.PriceComparison
import com.tanquecerto.app.domain.history.PriceReading
import com.tanquecerto.app.domain.history.Refuel
import java.util.Base64

data class BackupOrigin(val createdAtMillis: Long, val appVersion: String)

/** Um arquivo do TanqueCerto. Os veículos nunca trazem `photoPath`: caminho só vale no aparelho de origem. */
sealed interface BackupFile {
    val origin: BackupOrigin

    data class Full(override val origin: BackupOrigin, val content: BackupContent) : BackupFile

    /** Para mandar a outra pessoa: vai sem foto, sem histórico e sem o id. */
    data class SharedVehicle(override val origin: BackupOrigin, val vehicle: Vehicle) : BackupFile
}

data class BackupContent(
    val vehicles: List<BackupVehicle>,
    val selectedVehicleId: String?,
    val settings: UserSettings,
    val monitoredApps: Set<String>,
    /** Todos de algum veículo de [vehicles]. */
    val refuels: List<Refuel>,
    val priceReadings: List<PriceReading>,
    val comparisons: List<PriceComparison>
)

data class BackupVehicle(val vehicle: Vehicle, val photo: BackupPhoto? = null)

/** JPEG em base64, como fica no arquivo. Só existe com base64 válido, começo de JPEG e tamanho aceito. */
@JvmInline
value class BackupPhoto private constructor(val base64: String) {
    fun bytes(): ByteArray = Base64.getDecoder().decode(base64)

    companion object {
        private val JPEG_START = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte())

        /** `null` se não for um JPEG ou passar do tamanho aceito. */
        fun of(bytes: ByteArray): BackupPhoto? =
            if (isAccepted(bytes)) BackupPhoto(Base64.getEncoder().encodeToString(bytes)) else null

        internal fun parse(base64: String): BackupPhoto? = try {
            if (isAccepted(Base64.getDecoder().decode(base64))) BackupPhoto(base64) else null
        } catch (_: IllegalArgumentException) {
            // Não é base64.
            null
        }

        private fun isAccepted(bytes: ByteArray): Boolean =
            bytes.size in JPEG_START.size..BackupLimits.MAX_PHOTO_BYTES &&
                JPEG_START.indices.all { bytes[it] == JPEG_START[it] }
    }
}
