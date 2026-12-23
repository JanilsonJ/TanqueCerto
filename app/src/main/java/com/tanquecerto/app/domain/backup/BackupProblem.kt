package com.tanquecerto.app.domain.backup

sealed interface BackupDecoding {
    data class Success(val file: BackupFile) : BackupDecoding

    data class Refused(val problem: BackupProblem) : BackupDecoding
}

/** Por que um arquivo não serve. Basta um problema para nada dele ser usado. */
sealed interface BackupProblem {
    /** Não foi feito pelo TanqueCerto. */
    data object NotABackup : BackupProblem

    /** Feito por uma versão que grava coisas que esta não conhece. */
    data object NewerVersion : BackupProblem

    /** Cortado no meio ou alterado a ponto de não dar para ler. */
    data object Damaged : BackupProblem

    data object TooLarge : BackupProblem

    data class InvalidValue(val place: BackupPlace) : BackupProblem
}

enum class BackupSection { HEADER, VEHICLE, SETTINGS, MONITORED_APP, REFUEL, PRICE_READING, COMPARISON }

data class BackupPlace(
    val section: BackupSection,
    /** Contando de 1; `null` quando a seção não é uma lista. */
    val position: Int? = null,
    /** O nome no arquivo; `null` quando os valores não combinam entre si. */
    val field: String? = null
)
