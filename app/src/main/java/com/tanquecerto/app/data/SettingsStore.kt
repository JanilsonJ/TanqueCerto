package com.tanquecerto.app.data

import android.content.Context
import android.content.SharedPreferences
import com.tanquecerto.app.domain.FuelRules
import kotlin.math.roundToInt

enum class AppTheme { SYSTEM, LIGHT, DARK }

enum class ButtonSide { LEFT, RIGHT }

/** Onde o botão flutuante ficou. [heightFraction] vai de 0 a 1 na área útil; `null` se nunca foi movido. */
data class ButtonPosition(val side: ButtonSide, val heightFraction: Float? = null)

/** Ajustes usados pelas telas e pelo widget. */
class SettingsStore(private val preferences: SharedPreferences) {
    private val observers = PreferenceObservers(preferences)

    /** Valor gravado por versões antigas fora da faixa vale como o limite mais próximo. */
    var premiumGasolineTolerance: Double
        get() {
            val stored = preferences.getFloat(KEY_PREMIUM_TOLERANCE, FuelRules.DEFAULT_PREMIUM_TOLERANCE.toFloat())
            // O Float gravado não representa o centavo exato; arredondar evita errar o limite.
            return ((stored * 1000).roundToInt() / 1000.0)
                .coerceIn(MIN_PREMIUM_TOLERANCE, MAX_PREMIUM_TOLERANCE)
        }
        set(value) = edit { putFloat(KEY_PREMIUM_TOLERANCE, value.toFloat()) }

    var premiumWarningEnabled: Boolean
        get() = preferences.getBoolean(KEY_PREMIUM_WARNING, true)
        set(value) = edit { putBoolean(KEY_PREMIUM_WARNING, value) }

    var autoCollapse: Boolean
        get() = preferences.getBoolean(KEY_AUTO_COLLAPSE, true)
        set(value) = edit { putBoolean(KEY_AUTO_COLLAPSE, value) }

    var detailedLogging: Boolean
        get() = preferences.getBoolean(KEY_DETAILED_LOGGING, false)
        set(value) = edit { putBoolean(KEY_DETAILED_LOGGING, value) }

    /** Momento em que o usuário saiu para as configurações para ativar o widget; 0 se não há pedido. */
    var activationRequestedAt: Long
        get() = preferences.getLong(KEY_ACTIVATION_REQUESTED_AT, 0L)
        set(value) = edit { putLong(KEY_ACTIVATION_REQUESTED_AT, value) }

    var theme: AppTheme
        get() {
            val stored = preferences.getString(KEY_THEME, null)
            return AppTheme.entries.firstOrNull { it.name == stored } ?: AppTheme.SYSTEM
        }
        set(value) = edit { putString(KEY_THEME, value.name) }

    /** O lado usa a chave do antigo ajuste de posição inicial, que assim é aproveitado. */
    var buttonPosition: ButtonPosition
        get() {
            val side = preferences.getString(KEY_WIDGET_POSITION, null)
            return ButtonPosition(
                side = ButtonSide.entries.firstOrNull { it.name == side } ?: ButtonSide.RIGHT,
                heightFraction = if (preferences.contains(KEY_WIDGET_HEIGHT)) {
                    preferences.getFloat(KEY_WIDGET_HEIGHT, 0f)
                } else {
                    null
                }
            )
        }
        set(value) = edit {
            putString(KEY_WIDGET_POSITION, value.side.name)
            val height = value.heightFraction
            if (height == null) remove(KEY_WIDGET_HEIGHT) else putFloat(KEY_WIDGET_HEIGHT, height.coerceIn(0f, 1f))
        }

    /** Antigo tanque global, só para migrar carros; `null` se a pessoa nunca o gravou. */
    val legacyTankLiters: Int?
        get() = if (preferences.contains(KEY_LEGACY_TANK)) {
            preferences.getInt(KEY_LEGACY_TANK, 0).takeIf { it > 0 }
        } else {
            null
        }

    /** O ouvinte roda na thread principal e pode ser chamado mais de uma vez por alteração. */
    fun observe(listener: () -> Unit): Subscription = observers.add(listener)

    private fun edit(change: SharedPreferences.Editor.() -> Unit) {
        val editor = preferences.edit()
        editor.change()
        editor.apply()
    }

    companion object {
        /** Faixa do aviso da aditivada, em reais a mais por litro. */
        const val MIN_PREMIUM_TOLERANCE = 0.05
        const val MAX_PREMIUM_TOLERANCE = 1.00

        private const val PREFERENCES = "tanquecerto_settings"
        private const val KEY_PREMIUM_TOLERANCE = "premium_gasoline_tolerance"
        private const val KEY_PREMIUM_WARNING = "premium_warning_enabled"
        private const val KEY_LEGACY_TANK = "default_tank_capacity"
        private const val KEY_WIDGET_POSITION = "widget_position"
        private const val KEY_WIDGET_HEIGHT = "widget_height_fraction"
        private const val KEY_AUTO_COLLAPSE = "auto_collapse"
        private const val KEY_DETAILED_LOGGING = "detailed_logging"
        private const val KEY_ACTIVATION_REQUESTED_AT = "activation_requested_at"
        private const val KEY_THEME = "theme"

        fun from(context: Context) =
            SettingsStore(context.applicationContext.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE))
    }
}

/** Observação ativa de uma loja. */
fun interface Subscription {
    fun cancel()
}

/** O Android guarda o ouvinte com referência fraca; este conjunto o mantém vivo até o cancelamento. */
internal class PreferenceObservers(
    private val preferences: SharedPreferences,
    /** `null` observa o arquivo inteiro. */
    private val keys: Set<String>? = null
) {
    private val active = mutableSetOf<SharedPreferences.OnSharedPreferenceChangeListener>()

    fun add(listener: () -> Unit): Subscription {
        val registered = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            // Chave nula é a limpeza do arquivo, que muda tudo.
            if (keys == null || key == null || key in keys) listener()
        }
        active += registered
        preferences.registerOnSharedPreferenceChangeListener(registered)
        return Subscription {
            preferences.unregisterOnSharedPreferenceChangeListener(registered)
            active -= registered
        }
    }
}
