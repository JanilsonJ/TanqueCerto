package com.tanquecerto.app.data

import android.content.SharedPreferences
import java.util.WeakHashMap

/**
 * [SharedPreferences] em memória para teste JVM. Como no Android, guarda os ouvintes com
 * referência fraca e só avisa as chaves que mudaram.
 */
class InMemoryPreferences : SharedPreferences {
    private val values = mutableMapOf<String, Any>()
    private val listeners = WeakHashMap<SharedPreferences.OnSharedPreferenceChangeListener, Unit>()

    /** Quantas gravações foram pedidas, para provar que uma leitura não grava. */
    var writes = 0
        private set

    /** Roda antes de cada gravação síncrona, para conferir o que ainda existe naquele momento. */
    var beforeCommit: () -> Unit = {}

    /** `false` simula disco cheio: como no Android, a memória muda, mas `commit` falha. */
    var commitSucceeds = true

    override fun getAll(): Map<String, Any> = values.toMap()
    override fun getString(key: String, defValue: String?): String? = values[key] as String? ?: defValue

    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(key: String, defValues: Set<String>?): Set<String>? =
        values[key] as Set<String>? ?: defValues

    override fun getInt(key: String, defValue: Int): Int = values[key] as Int? ?: defValue
    override fun getLong(key: String, defValue: Long): Long = values[key] as Long? ?: defValue
    override fun getFloat(key: String, defValue: Float): Float = values[key] as Float? ?: defValue
    override fun getBoolean(key: String, defValue: Boolean): Boolean = values[key] as Boolean? ?: defValue
    override fun contains(key: String): Boolean = key in values
    override fun edit(): SharedPreferences.Editor = MemoryEditor()

    override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        listeners[listener] = Unit
    }

    override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        listeners.remove(listener)
    }

    private inner class MemoryEditor : SharedPreferences.Editor {
        /** Valor nulo marca remoção. */
        private val changes = linkedMapOf<String, Any?>()

        private fun change(key: String, value: Any?) = apply { changes[key] = value }

        override fun putString(key: String, value: String?) = change(key, value)
        override fun putStringSet(key: String, values: Set<String>?) = change(key, values?.toSet())
        override fun putInt(key: String, value: Int) = change(key, value)
        override fun putLong(key: String, value: Long) = change(key, value)
        override fun putFloat(key: String, value: Float) = change(key, value)
        override fun putBoolean(key: String, value: Boolean) = change(key, value)
        override fun remove(key: String) = change(key, null)
        override fun clear(): SharedPreferences.Editor = throw UnsupportedOperationException("Não usado pelas lojas")

        override fun commit(): Boolean {
            beforeCommit()
            write()
            return commitSucceeds
        }

        override fun apply() = write()

        private fun write() {
            writes++
            val changed = changes.filter { (key, value) -> values[key] != value }.keys
            changes.forEach { (key, value) -> if (value == null) values.remove(key) else values[key] = value }
            changed.forEach { key ->
                listeners.keys.toList().forEach { it.onSharedPreferenceChanged(this@InMemoryPreferences, key) }
            }
        }
    }
}
