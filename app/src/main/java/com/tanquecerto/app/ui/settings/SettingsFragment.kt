package com.tanquecerto.app.ui.settings

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import com.tanquecerto.app.AccessibilityAccess
import com.tanquecerto.app.R
import com.tanquecerto.app.WidgetStatus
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
import com.tanquecerto.app.ui.common.Formatters
import com.tanquecerto.app.ui.common.OpenOnce
import com.tanquecerto.app.ui.common.applySystemInsets
import com.tanquecerto.app.ui.common.launchOrExplain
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
    private val opening = OpenOnce()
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
        opening.release()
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
        bindWidgetSwitch(views.widgetRow, opening)
        views.appsRow.setOnClickListener { openScreen(AppsActivity::class.java) }
        val seconds = TimeUnit.MILLISECONDS.toSeconds(AUTO_CLOSE_MILLIS).toInt()
        views.autoCloseRow.subtitle = resources.getQuantityString(R.plurals.settings_auto_close_hint, seconds, seconds)
        views.autoCloseRow.onCheckedChange = { checked -> store.autoCollapse = checked }
        views.bankRow.setOnClickListener { BankSheet.show(childFragmentManager) }
        views.premiumRow.setOnClickListener { PremiumSheet.show(childFragmentManager) }
        views.theme.bindTheme(store)
        views.exportRow.setOnClickListener { opening.openIf(export::start) }
        views.restoreRow.setOnClickListener {
            opening.openIf { launchOrExplain(views.root) { openBackup.launch(Unit) } }
        }
        views.aboutRow.setOnClickListener { openScreen(AboutActivity::class.java) }
    }

    private fun openScreen(screen: Class<out Activity>) =
        opening.open { startActivity(Intent(requireContext(), screen)) }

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
        val status = AccessibilityAccess.status(views.root.context)
        views.widgetRow.renderWidgetSwitch(
            status,
            onHint = getString(R.string.settings_widget_on),
            offHint = getString(R.string.settings_widget_off)
        )
        // Bloqueado, os ajustes dele não teriam efeito nenhum.
        listOf(views.appsRow, views.autoCloseRow, views.bankRow, views.comparisonSection, views.comparisonCard)
            .forEach { it.isVisible = status != WidgetStatus.BLOCKED }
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
