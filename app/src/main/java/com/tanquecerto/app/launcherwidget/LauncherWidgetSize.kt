package com.tanquecerto.app.launcherwidget

import androidx.annotation.LayoutRes
import com.tanquecerto.app.R

/**
 * Os desenhos do widget, do menor ao maior, com o espaço mínimo de cada um em dp. O alto tem duas
 * larguras porque, do Android 12 em diante, o sistema escolhe o desenho de medida mais próxima.
 */
internal enum class LauncherWidgetSize(val minWidth: Float, val minHeight: Float, @param:LayoutRes val layout: Int) {
    COMPACT(110f, 40f, R.layout.launcher_widget_short),
    WIDE(220f, 40f, R.layout.launcher_widget_short),
    TALL(110f, 110f, R.layout.launcher_widget_tall),
    LARGE(220f, 110f, R.layout.launcher_widget_tall);

    companion object {
        /** O maior que cabe; num espaço menor que todos, o compacto, cujo texto encolhe. */
        fun fitting(width: Float, height: Float): LauncherWidgetSize =
            entries.lastOrNull { it.minWidth <= width && it.minHeight <= height } ?: COMPACT
    }
}
