package com.tanquecerto.app.ui.settings

import android.content.Context
import android.content.Intent
import androidx.appcompat.content.res.AppCompatResources
import androidx.fragment.app.Fragment
import com.tanquecerto.app.AccessibilityAccess
import com.tanquecerto.app.FuelCalculatorAccessibilityService
import com.tanquecerto.app.R
import com.tanquecerto.app.WidgetStatus
import com.tanquecerto.app.ui.common.ListRowView
import com.tanquecerto.app.ui.onboarding.OnboardingActivity

/**
 * A chave do widget. Ela só mostra o estado real: tocar não a move, só avisa [onRequest] do que a
 * pessoa quer. Quem muda a chave é a observação do serviço.
 */
fun ListRowView.onWidgetSwitch(onRequest: (wantsOn: Boolean) -> Unit) {
    onCheckedChange = { wantsOn ->
        isChecked = !wantsOn
        onRequest(wantsOn)
    }
}

/** Desligar passa pela gaveta de explicação e ligar, pela ativação. */
fun Fragment.bindWidgetSwitch(row: ListRowView) = row.onWidgetSwitch { wantsOn ->
    if (wantsOn) openOnboarding() else WidgetOffSheet.show(childFragmentManager)
}

fun Fragment.openOnboarding() = requireContext().openOnboarding()

fun Context.openOnboarding() = startActivity(Intent(this, OnboardingActivity::class.java))

/** Desliga o serviço. Sem a instância dele, só as configurações do Android desligam. */
fun turnWidgetOff(context: Context) {
    if (!FuelCalculatorAccessibilityService.disable()) AccessibilityAccess.openSystemSettings(context)
}

/** Apoio e posição da chave. Cada tela tem os seus textos de ligado e desligado; parado, todas pedem o toque. */
fun ListRowView.renderWidgetSwitch(status: WidgetStatus, onHint: CharSequence?, offHint: CharSequence) {
    subtitle = when (status) {
        WidgetStatus.ON -> onHint
        WidgetStatus.OFF -> offHint
        WidgetStatus.STALLED -> context.getString(R.string.widget_row_stalled_hint)
    }
    isChecked = status == WidgetStatus.ON
}

/** A chave com o desenho do Início, onde o apoio diz em que apps ela aparece. [apps] nulo ainda carrega. */
fun ListRowView.renderWidgetStatus(status: WidgetStatus, apps: List<String>?) {
    title = context.getString(if (status == WidgetStatus.ON) R.string.widget_row_on else R.string.widget_row_off)
    renderWidgetSwitch(
        status,
        onHint = apps?.let { MonitoredApps.summary(context, it) },
        offHint = context.getString(R.string.widget_row_off_hint)
    )
    val icon = if (status == WidgetStatus.ON) R.drawable.home_widget_on else R.drawable.home_widget_off
    setIcon(AppCompatResources.getDrawable(context, icon), tinted = false)
}
