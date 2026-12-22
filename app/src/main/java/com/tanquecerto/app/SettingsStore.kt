package com.tanquecerto.app

import android.content.Context

/** Centraliza as preferências usadas pela tela de ajustes e pelo widget. */
class SettingsStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    var premiumGasolineTolerance: Double
        get() = preferences.getFloat(KEY_PREMIUM_TOLERANCE, DEFAULT_PREMIUM_GASOLINE_TOLERANCE.toFloat()).toDouble()
        set(value) { preferences.edit().putFloat(KEY_PREMIUM_TOLERANCE, value.toFloat()).apply() }

    var defaultTankCapacity: Int
        get() = preferences.getInt(KEY_TANK_CAPACITY, DEFAULT_TANK_CAPACITY)
        set(value) { preferences.edit().putInt(KEY_TANK_CAPACITY, value).apply() }

    var initialPosition: InitialWidgetPosition
        get() = InitialWidgetPosition.entries.firstOrNull {
            it.name == preferences.getString(KEY_WIDGET_POSITION, InitialWidgetPosition.RIGHT.name)
        } ?: InitialWidgetPosition.RIGHT
        set(value) { preferences.edit().putString(KEY_WIDGET_POSITION, value.name).apply() }

    var autoCollapse: Boolean
        get() = preferences.getBoolean(KEY_AUTO_COLLAPSE, true)
        set(value) { preferences.edit().putBoolean(KEY_AUTO_COLLAPSE, value).apply() }

    var detailedLogging: Boolean
        get() = preferences.getBoolean(KEY_DETAILED_LOGGING, false)
        set(value) { preferences.edit().putBoolean(KEY_DETAILED_LOGGING, value).apply() }

    var onboardingShown: Boolean
        get() = preferences.getBoolean(KEY_ONBOARDING_SHOWN, false)
        set(value) { preferences.edit().putBoolean(KEY_ONBOARDING_SHOWN, value).apply() }

    /** Momento em que o usuário saiu para as configurações para ativar o widget; 0 se não há pedido. */
    var activationRequestedAt: Long
        get() = preferences.getLong(KEY_ACTIVATION_REQUESTED_AT, 0L)
        set(value) { preferences.edit().putLong(KEY_ACTIVATION_REQUESTED_AT, value).apply() }

    companion object {
        const val PREFERENCES = "tanquecerto_settings"
        const val DEFAULT_PREMIUM_GASOLINE_TOLERANCE = 0.15
        const val DEFAULT_TANK_CAPACITY = 50
        private const val KEY_PREMIUM_TOLERANCE = "premium_gasoline_tolerance"
        private const val KEY_TANK_CAPACITY = "default_tank_capacity"
        private const val KEY_WIDGET_POSITION = "widget_position"
        private const val KEY_AUTO_COLLAPSE = "auto_collapse"
        private const val KEY_DETAILED_LOGGING = "detailed_logging"
        private const val KEY_ONBOARDING_SHOWN = "onboarding_shown"
        private const val KEY_ACTIVATION_REQUESTED_AT = "activation_requested_at"
    }
}

enum class InitialWidgetPosition { LEFT, RIGHT }
