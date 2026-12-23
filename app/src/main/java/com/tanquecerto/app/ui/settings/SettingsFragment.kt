package com.tanquecerto.app.ui.settings

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.view.ViewCompat
import androidx.fragment.app.Fragment
import com.tanquecerto.app.AccessibilityAccess
import com.tanquecerto.app.R
import com.tanquecerto.app.data.SettingsStore
import com.tanquecerto.app.data.Subscription
import com.tanquecerto.app.data.backup.BackupDocuments
import com.tanquecerto.app.data.backup.BackupExporter
import com.tanquecerto.app.data.backup.ExportState
import com.tanquecerto.app.databinding.FragmentSettingsBinding
import com.tanquecerto.app.domain.AppTheme
import com.tanquecerto.app.overlay.AUTO_CLOSE_MILLIS
import com.tanquecerto.app.ui.about.AboutActivity
import com.tanquecerto.app.ui.apps.AppsActivity
import com.tanquecerto.app.ui.backup.BACKUP_MIME_TYPE
import com.tanquecerto.app.ui.backup.ExportNoticeSheet
import com.tanquecerto.app.ui.backup.ImportActivity
import com.tanquecerto.app.ui.backup.OpenBackup
import com.tanquecerto.app.ui.backup.launchCreator
import com.tanquecerto.app.ui.backup.launchPicker
import com.tanquecerto.app.ui.common.AppSnackbar
import com.tanquecerto.app.ui.common.Formatters
import com.tanquecerto.app.ui.common.applySystemInsets
import com.tanquecerto.app.ui.common.applyTheme
import com.tanquecerto.app.ui.main.ScrollMemory
import com.tanquecerto.app.ui.main.TabScreen
import com.tanquecerto.app.ui.main.applyTabInsets
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** Configurações: só o que muda o uso. */
class SettingsFragment : Fragment(), TabScreen {
    private var binding: FragmentSettingsBinding? = null
    private var scrollMemory: ScrollMemory? = null

    private val store by lazy { SettingsStore.from(requireContext()) }
    private val exporter by lazy { BackupExporter.from(requireContext()) }
    private val createBackup = registerForActivityResult(ActivityResultContracts.CreateDocument(BACKUP_MIME_TYPE)) { uri ->
        if (uri != null) exporter.export(BackupDocuments(requireContext().contentResolver).destination(uri))
    }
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
        view.applySystemInsets(horizontal = false, bottom = false, drawUnderBars = false)
        views.settingsScroll.applyTabInsets(top = false)
        listOf(views.widgetSection, views.comparisonSection, views.appearanceSection, views.backupSection, views.helpSection)
            .forEach { ViewCompat.setAccessibilityHeading(it, true) }
        // Recorta o ripple das linhas nos cantos (o atributo XML só existe no Android 12).
        listOf(views.widgetCard, views.comparisonCard, views.backupCard, views.helpCard).forEach { it.clipToOutline = true }
        setUpRows(views)
        // Pintar já, antes do primeiro layout, para a rolagem salva ser restaurada.
        render()
    }

    override fun onViewStateRestored(savedInstanceState: Bundle?) {
        super.onViewStateRestored(savedInstanceState)
        scrollMemory = ScrollMemory(requireNotNull(binding).settingsScroll, savedInstanceState)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        scrollMemory?.save(outState)
        super.onSaveInstanceState(outState)
    }

    override fun onStart() {
        super.onStart()
        subscriptions += store.observe(::render)
        subscriptions += AccessibilityAccess.observe(requireContext(), ::render)
        subscriptions += exporter.observe(::onExportChanged)
        onExportChanged()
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
        scrollMemory = null
        super.onDestroyView()
    }

    override fun onDestroy() {
        executor.shutdown()
        super.onDestroy()
    }

    override fun scrollToTop() {
        binding?.settingsScroll?.smoothScrollTo(0, 0)
    }

    private fun setUpRows(views: FragmentSettingsBinding) {
        views.widgetRow.setIcon(AppCompatResources.getDrawable(views.root.context, R.drawable.ic_tap))
        bindWidgetSwitch(views.widgetRow)
        views.appsRow.setOnClickListener { startActivity(Intent(requireContext(), AppsActivity::class.java)) }
        val seconds = TimeUnit.MILLISECONDS.toSeconds(AUTO_CLOSE_MILLIS).toInt()
        views.autoCloseRow.subtitle = resources.getQuantityString(R.plurals.settings_auto_close_hint, seconds, seconds)
        views.autoCloseRow.onCheckedChange = { checked -> store.autoCollapse = checked }
        views.premiumRow.setOnClickListener { PremiumSheet.show(childFragmentManager) }
        views.priceHistoryRow.setOnClickListener { PriceHistoryDeleteSheet.show(childFragmentManager) }
        childFragmentManager.setFragmentResultListener(
            PriceHistoryDeleteSheet.RESULT_DELETED, viewLifecycleOwner
        ) { _, _ ->
            AppSnackbar.show(
                views.root, getString(R.string.price_history_deleted), requireActivity().findViewById(R.id.tabBar)
            )
        }
        views.theme.onSelectionChange = { index ->
            // As opções seguem a ordem do enum. O widget observa o mesmo ajuste.
            val theme = AppTheme.entries[index]
            store.theme = theme
            applyTheme(theme)
        }
        views.exportRow.setOnClickListener { createBackup.launchCreator(views.root, tabBar()) }
        views.restoreRow.setOnClickListener { openBackup.launchPicker(views.root, tabBar()) }
        views.bankRow.setOnClickListener { BankSheet.show(childFragmentManager) }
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

    private fun tabBar(): View = requireActivity().findViewById(R.id.tabBar)

    private fun onExportChanged() {
        renderExport()
        val finished = exporter.state as? ExportState.Finished ?: return
        // Com o estado já salvo a gaveta não pode abrir; o resultado espera a volta da tela.
        if (childFragmentManager.isStateSaved) return
        exporter.acknowledge()
        if (!ExportNoticeSheet.show(requireContext(), childFragmentManager, finished.result)) {
            AppSnackbar.show(requireView(), getString(R.string.backup_exported), tabBar())
        }
    }

    private fun renderExport() {
        val row = binding?.exportRow ?: return
        val running = exporter.state == ExportState.Running
        row.isEnabled = !running
        row.subtitle = getString(if (running) R.string.backup_exporting else R.string.backup_export_hint)
    }

    private fun render() {
        val views = binding ?: return
        views.widgetRow.renderWidgetSwitch(
            AccessibilityAccess.status(views.root.context),
            getString(R.string.settings_widget_on_hint)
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
