package com.tanquecerto.app.ui.common

import androidx.appcompat.app.AppCompatDelegate
import com.tanquecerto.app.domain.AppTheme

/** Vale para as telas do app. O widget monta o próprio contexto a partir do mesmo ajuste. */
fun applyTheme(theme: AppTheme) = AppCompatDelegate.setDefaultNightMode(
    when (theme) {
        AppTheme.SYSTEM -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        AppTheme.LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
        AppTheme.DARK -> AppCompatDelegate.MODE_NIGHT_YES
    }
)
