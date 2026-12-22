package com.tanquecerto.app.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.util.Log
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import com.tanquecerto.app.R
import com.tanquecerto.app.domain.AppTheme

/** Uma janela do serviço sobre outros apps. Pode ser removida mais de uma vez sem efeito. */
internal class OverlayWindow(
    private val windowManager: WindowManager,
    private val view: View,
    val params: WindowManager.LayoutParams
) {
    private var attached = false

    fun add(): Boolean = try {
        windowManager.addView(view, params)
        attached = true
        true
    } catch (error: RuntimeException) {
        // BadTokenException, entre outras: o Android recusa a janela com o serviço sendo desligado.
        Log.e(LOG_TAG, "Falha ao exibir janela do widget", error)
        false
    }

    fun update() {
        if (!attached) return
        try {
            windowManager.updateViewLayout(view, params)
        } catch (error: IllegalArgumentException) {
            Log.w(LOG_TAG, "Janela do widget já removida", error)
        }
    }

    fun remove() {
        if (!attached) return
        attached = false
        try {
            windowManager.removeView(view)
        } catch (error: IllegalArgumentException) {
            Log.w(LOG_TAG, "Janela do widget já removida", error)
        }
    }

    private companion object {
        const val LOG_TAG = "TanqueCerto"
    }
}

/**
 * Parâmetros com a origem no canto superior esquerdo, nas mesmas coordenadas de [usableArea].
 * A posição é física, por isso LEFT e não START.
 */
@SuppressLint("RtlHardcoded")
internal fun overlayParams(width: Int, height: Int, flags: Int): WindowManager.LayoutParams {
    val params = WindowManager.LayoutParams(
        width,
        height,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        flags,
        PixelFormat.TRANSLUCENT
    )
    params.gravity = Gravity.TOP or Gravity.LEFT
    if (Build.VERSION.SDK_INT >= 30) {
        // Os insets são descontados por usableArea; o sistema não pode descontar de novo.
        params.flags = params.flags or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        params.fitInsetsTypes = 0
        params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
    }
    return params
}

/** A tela sem barras do sistema e recorte da câmera. */
internal fun WindowManager.usableArea(context: Context): ScreenArea {
    if (Build.VERSION.SDK_INT >= 30) {
        val metrics = currentWindowMetrics
        val insets = metrics.windowInsets.getInsetsIgnoringVisibility(
            WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
        )
        val bounds = metrics.bounds
        return ScreenArea(
            insets.left,
            insets.top,
            bounds.width() - insets.left - insets.right,
            bounds.height() - insets.top - insets.bottom
        )
    }
    // Antes do Android 11 a origem da janela já fica abaixo da barra de status.
    val metrics = context.resources.displayMetrics
    return ScreenArea(0, 0, metrics.widthPixels, metrics.heightPixels - statusBarHeight(context))
}

@SuppressLint("DiscouragedApi", "InternalInsetResource") // Sem API pública antes do Android 11.
private fun statusBarHeight(context: Context): Int {
    val id = context.resources.getIdentifier("status_bar_height", "dimen", "android")
    return if (id == 0) 0 else context.resources.getDimensionPixelSize(id)
}

/**
 * O serviço não é uma Activity e não herda o tema escolhido no app. O contexto vale para a
 * configuração do momento: quando ela ou o ajuste mudam, as views são refeitas.
 */
internal fun Context.themedForOverlay(theme: AppTheme): Context {
    val configuration = Configuration(resources.configuration)
    val night = when (theme) {
        AppTheme.LIGHT -> Configuration.UI_MODE_NIGHT_NO
        AppTheme.DARK -> Configuration.UI_MODE_NIGHT_YES
        AppTheme.SYSTEM -> configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
    }
    configuration.uiMode = configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv() or night
    return ContextThemeWrapper(createConfigurationContext(configuration), R.style.Theme_TanqueCerto)
}
