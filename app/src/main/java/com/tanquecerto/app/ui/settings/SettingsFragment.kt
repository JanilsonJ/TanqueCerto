package com.tanquecerto.app.ui.settings

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.ViewCompat
import androidx.fragment.app.Fragment
import com.tanquecerto.app.AccessibilityAccess
import com.tanquecerto.app.R
import com.tanquecerto.app.data.SettingsStore
import com.tanquecerto.app.data.Subscription
import com.tanquecerto.app.data.backup.BackupExporter
import com.tanquecerto.app.data.backup.ExportState
import com.tanquecerto.app.databinding.FragmentSettingsBinding
import com.tanquecerto.app.overlay.AUTO_CLOSE_MILLIS
import com.tanquecerto.app.ui.about.AboutActivity
import com.tanquecerto.app.ui.apps.AppsActivity
import com.tanquecerto.app.ui.backup.BackupExport
import com.tanquecerto.app.ui.backup.ImportActivity
import com.tanquecerto.app.ui.backup.OpenBackup
import com.tanquecerto.app.ui.backup.launchPicker
import com.tanquecerto.app.ui.common.AppSnackbar
import com.tanquecerto.app.ui.common.Formatters
import com.tanquecerto.app.ui.common.applySystemInsets
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** Configurações: só o que muda o uso. O cabeçalho é da [SettingsActivity]. */
class SettingsFragment : Fragment() {
    private var binding: FragmentSettingsBinding? = null

    private val store by lazy { SettingsStore.from(requireContext()) }
    private val exporter by lazy { BackupExporter.from(requireContext()) }
    private val export = BackupExport(this, this, ::requireActivity)
    private val openBackup = registerForActivityResult(OpenBackup()) { uri ->
        if (uri != null) startActivity(ImportActivity.intent(requireContext(), uri))
    }
    private val subscriptions = mutableListOf<Subscription>()

    // Nomes de apps vêm do PackageManager, fora da thread principal.
    private val executor = Executors.newSingleThreadExecutor()
    private var appNames: List<String>? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        FragmentSettingsBinding.inflate(inflater, container, false).also { binding = it }.root

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val views = requireNotNull(binding)
        views.settingsScroll.applySystemInsets(top = false, horizontal = false)
        listOf(views.widgetSection, views.comparisonSection, views.appearanceSection, views.dataSection, views.helpSection)
            .forEach { ViewCompat.setAccessibilityHeading(it, true) }
        setUpRows(views)
        // Pintar já, antes do primeiro layout, para a rolagem salva ser restaurada.
        render()
        renderExport()
    }

    override fun onStart() {
        super.onStart()
        subscriptions += store.observe(::render)
        subscriptions += AccessibilityAccess.observe(requireContext(), ::render)
        subscriptions += exporter.observe(::renderExport)
        renderExport()
    }

    override fun onResume() {
        super.onResume()
        // Apps podem ter sido escolhidos ou desinstalados.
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

    private fun setUpRows(views: FragmentSettingsBinding) {
        bindWidgetSwitch(views.widgetRow)
        views.appsRow.setOnClickListener { startActivity(Intent(requireContext(), AppsActivity::class.java)) }
        val seconds = TimeUnit.MILLISECONDS.toSeconds(AUTO_CLOSE_MILLIS).toInt()
        views.autoCloseRow.subtitle = resources.getQuantityString(R.plurals.settings_auto_close_hint, seconds, seconds)
        views.autoCloseRow.onCheckedChange = { checked -> store.autoCollapse = checked }
        views.bankRow.setOnClickListener { BankSheet.show(childFragmentManager) }
        views.premiumRow.setOnClickListener { PremiumSheet.show(childFragmentManager) }
        views.priceHistoryRow.setOnClickListener { PriceHistoryDeleteSheet.show(childFragmentManager) }
        childFragmentManager.setFragmentResultListener(
            PriceHistoryDeleteSheet.RESULT_DELETED, viewLifecycleOwner
        ) { _, _ -> AppSnackbar.show(views.root, getString(R.string.price_history_deleted)) }
        views.theme.bindTheme(store)
        views.exportRow.setOnClickListener { export.start() }
        views.restoreRow.setOnClickListener { openBackup.launchPicker(views.root) }
        views.aboutRow.setOnClickListener { startActivity(Intent(requireContext(), AboutActivity::class.java)) }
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

    private fun renderExport() {
        val row = binding?.exportRow ?: return
        val running = exporter.state == ExportState.Running
        row.isEnabled = !running
        row.subtitle = getString(if (running) R.string.backup_exporting else R.string.settings_export_hint)
    }

    private fun render() {
        val views = binding ?: return
        views.widgetRow.renderWidgetSwitch(
            AccessibilityAccess.status(views.root.context),
            onHint = getString(R.string.settings_widget_on),
            offHint = getString(R.string.settings_widget_off)
        )
        views.appsRow.subtitle = appNames?.let(::appsSubtitle)
        views.autoCloseRow.isChecked = store.autoCollapse
        views.premiumRow.subtitle = if (store.premiumWarningEnabled) {
            getString(R.string.settings_premium_up_to, Formatters.money(store.premiumGasolineTolerance))
        } else {
            getString(R.string.settings_premium_off)
        }
        views.theme.selectedIndex = store.theme.ordinal
    }

    /** "Rede Avenida e mais 1". */
    private fun appsSubtitle(names: List<String>): String {
        val first = names.firstOrNull() ?: return getString(R.string.widget_apps_none)
        val others = names.size - 1
        return if (others == 0) first else resources.getQuantityString(R.plurals.settings_apps_more, others, first, others)
    }
}
