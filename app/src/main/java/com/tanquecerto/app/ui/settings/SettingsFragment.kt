package com.tanquecerto.app.ui.settings

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ScrollView
import androidx.core.view.isVisible
import com.tanquecerto.app.AccessibilityAccess
import com.tanquecerto.app.AppSelectionActivity
import com.tanquecerto.app.R
import com.tanquecerto.app.WidgetStatus
import com.tanquecerto.app.data.ButtonSide
import com.tanquecerto.app.data.SettingsStore
import com.tanquecerto.app.data.Subscription
import com.tanquecerto.app.databinding.FragmentSettingsBinding
import com.tanquecerto.app.ui.common.Formatters
import com.tanquecerto.app.ui.common.ListRowView
import java.util.concurrent.Executors

/** Configurações provisórias: o que havia nos Ajustes e na tela inicial antiga. */
class SettingsFragment : LegacyTabFragment() {
    private var binding: FragmentSettingsBinding? = null
    override val scroll: ScrollView? get() = binding?.settingsScroll

    private val store by lazy { SettingsStore.from(requireContext()) }
    private val subscriptions = mutableListOf<Subscription>()
    private val executor = Executors.newSingleThreadExecutor()
    private var appNames: List<String>? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        FragmentSettingsBinding.inflate(inflater, container, false).also { binding = it }.root

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val views = requireNotNull(binding)
        setUpScreen(view, views.screenTitle)
        views.widgetRow.trailing = ListRowView.Trailing.SWITCH
        bindWidgetSwitch(views.widgetRow)
        views.selectAppsButton.setOnClickListener {
            startActivity(Intent(requireContext(), AppSelectionActivity::class.java))
        }
        views.toleranceRow.setOnClickListener { PremiumToleranceDialog.show(childFragmentManager) }
        views.positionRow.setOnClickListener { ButtonSideDialog.show(childFragmentManager) }
        views.autoCollapseSwitch.setOnCheckedChangeListener { _, checked -> store.autoCollapse = checked }
        views.diagnosticsSwitch.setOnCheckedChangeListener { _, checked -> store.detailedLogging = checked }
        val context = requireContext()
        val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
        views.appVersion.text = getString(R.string.settings_version, version)
        render()
    }

    override fun onStart() {
        super.onStart()
        subscriptions += store.observe(::render)
        subscriptions += AccessibilityAccess.observe(requireContext(), ::render)
    }

    override fun onResume() {
        super.onResume()
        loadAppNames()
        render()
    }

    override fun onStop() {
        subscriptions.forEach(Subscription::cancel)
        subscriptions.clear()
        super.onStop()
    }

    override fun onDestroyView() {
        binding = null
        super.onDestroyView()
    }

    override fun onDestroy() {
        executor.shutdown()
        super.onDestroy()
    }

    private fun loadAppNames() {
        val context = requireContext().applicationContext
        val activity = requireActivity()
        executor.execute {
            val names = MonitoredApps.names(context)
            activity.runOnUiThread {
                appNames = names
                render()
            }
        }
    }

    private fun render() {
        val views = binding ?: return
        val context = views.root.context
        val status = AccessibilityAccess.status(context)
        views.widgetRow.renderWidgetStatus(status, appNames)
        // Com o widget ligado a própria chave diz onde ele aparece.
        views.monitoredApps.isVisible = status != WidgetStatus.ON
        views.monitoredApps.text = appNames?.let { MonitoredApps.summary(context, it) }
        views.toleranceValue.text =
            getString(R.string.settings_premium_value, Formatters.money(store.premiumGasolineTolerance))
        views.positionValue.setText(labelOf(store.buttonPosition.side))
        views.autoCollapseSwitch.isChecked = store.autoCollapse
        views.diagnosticsSwitch.isChecked = store.detailedLogging
    }
}

internal fun labelOf(side: ButtonSide): Int = when (side) {
    ButtonSide.LEFT -> R.string.settings_side_left
    ButtonSide.RIGHT -> R.string.settings_side_right
}
