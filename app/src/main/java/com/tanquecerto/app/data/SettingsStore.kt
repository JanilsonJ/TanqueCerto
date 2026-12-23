package com.tanquecerto.app.data

import android.content.Context
import android.content.SharedPreferences
import com.tanquecerto.app.domain.AppTheme
import com.tanquecerto.app.domain.ButtonPosition
import com.tanquecerto.app.domain.ButtonSide
import com.tanquecerto.app.domain.FuelRules
import com.tanquecerto.app.domain.UserSettings
import com.tanquecerto.app.domain.history.ReminderDismissal
import kotlin.math.roundToInt

/** Ajustes usados pelas telas e pelo widget. */
class SettingsStore(private val preferences: SharedPreferences) {
    private val observers = PreferenceObservers(preferences)

    /** Valor gravado por versões antigas fora da faixa vale como o limite mais próximo. */
    var premiumGasolineTolerance: Double
        get() {
            val stored = preferences.getFloat(KEY_PREMIUM_TOLERANCE, FuelRules.DEFAULT_PREMIUM_TOLERANCE.toFloat())
            // O Float gravado não representa o centavo exato; arredondar evita errar o limite.
            return ((stored * 1000).roundToInt() / 1000.0)
                .coerceIn(FuelRules.PREMIUM_TOLERANCE_RANGE)
        }
        set(value) = edit { putPremiumTolerance(value) }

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
        set(value) = edit { putButtonPosition(value) }

    /** Antigo tanque global, só para migrar carros; `null` se a pessoa nunca o gravou. */
    val legacyTankLiters: Int?
        get() = if (preferences.contains(KEY_LEGACY_TANK)) {
            preferences.getInt(KEY_LEGACY_TANK, 0).takeIf { it > 0 }
        } else {
            null
        }

    /**
     * Os ajustes que vão no backup. O registro detalhado fica fora: é diagnóstico deste aparelho. O
     * lembrete dispensado também: só vale até o próximo abastecimento, e voltar a avisar depois de
     * uma restauração é melhor que calar por engano.
     */
    fun userSettings() = UserSettings(
        theme = theme,
        autoCollapse = autoCollapse,
        premiumWarningEnabled = premiumWarningEnabled,
        premiumGasolineTolerance = premiumGasolineTolerance,
        buttonPosition = buttonPosition
    )

    /** Grava todos de uma vez, de forma síncrona; `false` quando a gravação em disco falha. */
    fun restore(settings: UserSettings): Boolean = preferences.edit()
        .putString(KEY_THEME, settings.theme.name)
        .putBoolean(KEY_AUTO_COLLAPSE, settings.autoCollapse)
        .putBoolean(KEY_PREMIUM_WARNING, settings.premiumWarningEnabled)
        .putPremiumTolerance(settings.premiumGasolineTolerance)
        .putButtonPosition(settings.buttonPosition)
        .commit()

    /** O lembrete do tanque de gasolina dispensado para o veículo; `null` se nenhum foi. */
    fun dismissedReminder(vehicleId: String): ReminderDismissal? {
        val stored = preferences.getString(KEY_DISMISSED_REMINDER + vehicleId, null) ?: return null
        val intervalKm = stored.substringBefore(REMINDER_SEPARATOR).toIntOrNull() ?: return null
        return ReminderDismissal(stored.substringAfter(REMINDER_SEPARATOR), intervalKm)
    }

    fun dismissReminder(vehicleId: String, dismissal: ReminderDismissal) = edit {
        putString(
            KEY_DISMISSED_REMINDER + vehicleId, "${dismissal.intervalKm}$REMINDER_SEPARATOR${dismissal.lastRefuelId}"
        )
    }

    /** O ouvinte roda na thread principal e pode ser chamado mais de uma vez por alteração. */
    fun observe(listener: () -> Unit): Subscription = observers.add(listener)

    private fun SharedPreferences.Editor.putPremiumTolerance(reais: Double) =
        putFloat(KEY_PREMIUM_TOLERANCE, reais.toFloat())

    private fun SharedPreferences.Editor.putButtonPosition(position: ButtonPosition): SharedPreferences.Editor {
        putString(KEY_WIDGET_POSITION, position.side.name)
        val height = position.heightFraction ?: return remove(KEY_WIDGET_HEIGHT)
        return putFloat(KEY_WIDGET_HEIGHT, height.coerceIn(0f, 1f))
    }

    private fun edit(change: SharedPreferences.Editor.() -> Unit) {
        val editor = preferences.edit()
        editor.change()
        editor.apply()
    }

    companion object {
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

        /** Seguida do id do veículo. */
        private const val KEY_DISMISSED_REMINDER = "dismissed_reminder_"
        private const val REMINDER_SEPARATOR = '|'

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
