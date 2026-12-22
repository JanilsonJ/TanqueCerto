package com.tanquecerto.app.domain.backup

import org.json.JSONArray
import org.json.JSONObject

/** Um valor ausente, de outro tipo ou fora da faixa. Só circula dentro da leitura do arquivo. */
internal class InvalidField(val place: BackupPlace) : Exception()

/**
 * Lê os campos de um objeto sem aceitar conversão: no `org.json` do Android, um texto passa por número
 * e o que não couber vira outro valor. [prefix] é o caminho até aqui, para o erro dizer o lugar exato.
 */
internal class JsonFields(
    private val json: JSONObject,
    private val place: BackupPlace,
    private val prefix: String = ""
) {
    fun text(key: String): String =
        optionalText(key, BackupLimits.MAX_TEXT_LENGTH) ?: refuse(key)

    /** Sem quebra de linha nem `|`, que separam campos na lista de veículos do app. */
    fun identifier(key: String): String = optionalIdentifier(key) ?: refuse(key)

    fun optionalIdentifier(key: String): String? = optionalText(key, BackupLimits.MAX_ID_LENGTH)?.also { id ->
        if (id.isBlank() || id.any { it.isISOControl() || it == '|' }) refuse(key)
    }

    fun optionalText(key: String, maxLength: Int): String? = value(key)?.let { value ->
        (value as? String)?.takeIf { it.length <= maxLength } ?: refuse(key)
    }

    fun flag(key: String): Boolean = value(key) as? Boolean ?: refuse(key)

    fun long(key: String, range: LongRange): Long = optionalLong(key, range) ?: refuse(key)

    fun int(key: String, range: IntRange): Int = optionalInt(key, range) ?: refuse(key)

    fun optionalInt(key: String, range: IntRange): Int? =
        optionalLong(key, range.first.toLong()..range.last.toLong())?.toInt()

    fun number(key: String, range: ClosedFloatingPointRange<Double>): Double =
        optionalNumber(key, range) ?: refuse(key)

    fun optionalNumber(key: String, range: ClosedFloatingPointRange<Double>): Double? = value(key)?.let { value ->
        (value as? Number)?.toDouble()?.takeIf { it in range } ?: refuse(key)
    }

    fun <E : Enum<E>> one(key: String, options: List<E>): E = optionalOne(key, options) ?: refuse(key)

    fun <E : Enum<E>> optionalOne(key: String, options: List<E>): E? = value(key)?.let { value ->
        options.firstOrNull { it.name == value } ?: refuse(key)
    }

    fun child(key: String): JsonFields = optionalChild(key) ?: refuse(key)

    fun optionalChild(key: String): JsonFields? = value(key)?.let { value ->
        JsonFields(value as? JSONObject ?: refuse(key), place, "$prefix$key.")
    }

    /** O objeto [key] como uma seção própria do arquivo. */
    fun section(key: String, section: BackupSection): JsonFields =
        JsonFields(value(key) as? JSONObject ?: refuse(key), BackupPlace(section))

    fun items(key: String, section: BackupSection): List<JsonFields> = elements(key) { value, position ->
        val itemPlace = BackupPlace(section, position)
        JsonFields(value as? JSONObject ?: throw InvalidField(itemPlace), itemPlace)
    }

    fun texts(key: String, section: BackupSection, isValid: (String) -> Boolean): List<String> =
        elements(key) { value, position ->
            (value as? String)?.takeIf(isValid) ?: throw InvalidField(BackupPlace(section, position))
        }

    /** O que os construtores do domínio recusam por não combinar vira erro deste objeto. */
    fun <T> coherent(build: () -> T): T = try {
        build()
    } catch (_: IllegalArgumentException) {
        throw InvalidField(place.copy(field = prefix.removeSuffix(".").ifEmpty { null }))
    }

    fun refuse(key: String): Nothing = throw InvalidField(place.copy(field = prefix + key))

    private fun optionalLong(key: String, range: LongRange): Long? = value(key)?.let { value ->
        when (value) {
            is Int -> value.toLong()
            is Long -> value
            else -> null
        }?.takeIf { it in range } ?: refuse(key)
    }

    private fun <T> elements(key: String, read: (Any?, Int) -> T): List<T> {
        val array = value(key) as? JSONArray ?: refuse(key)
        return List(array.length()) { read(array.opt(it), it + 1) }
    }

    /** `null` explícito é o mesmo que ausente. */
    private fun value(key: String): Any? = json.opt(key).takeUnless { it == JSONObject.NULL }
}
