package com.tanquecerto.app.ui.about

import android.graphics.Rect
import android.os.Bundle
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.doOnNextLayout
import androidx.core.view.isVisible
import com.tanquecerto.app.R
import com.tanquecerto.app.data.SettingsStore
import com.tanquecerto.app.data.catalog.CatalogRepository
import com.tanquecerto.app.databinding.ActivityAboutBinding
import com.tanquecerto.app.ui.common.ListRowView
import com.tanquecerto.app.ui.common.applySystemInsets
import com.tanquecerto.app.ui.settings.isWidgetBlocked
import java.util.concurrent.Executors

/** Sobre, privacidade e dados. */
class AboutActivity : AppCompatActivity() {
    private lateinit var binding: ActivityAboutBinding
    private val settings by lazy { SettingsStore.from(this) }
    private val executor = Executors.newSingleThreadExecutor()
    private var diagnostics = Diagnostics()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ActivityAboutBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setTitle(R.string.about_title)
        binding.aboutRoot.applySystemInsets(bottom = false, drawUnderBars = false)
        binding.aboutScroll.applySystemInsets(top = false, horizontal = false)
        binding.aboutHeader.setOnBackClickListener { finish() }
        ViewCompat.setAccessibilityHeading(binding.aboutName, true)
        val version = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
        binding.aboutVersion.text = getString(R.string.about_version, version)
        if (isWidgetBlocked(this)) binding.readsRow.subtitle = getString(R.string.about_reads_text_blocked)
        binding.fontRow.setOnClickListener { LicenseSheet.show(supportFragmentManager) }

        diagnostics = Diagnostics(savedInstanceState?.getInt(KEY_TAPS) ?: 0, settings.detailedLogging)
        binding.diagnosticsCard.isVisible = diagnostics.unlocked
        binding.loggingRow.isChecked = diagnostics.loggingOn
        binding.loggingRow.onCheckedChange = { checked -> settings.detailedLogging = checked }
        binding.aboutVersion.setOnClickListener { tapVersion() }

        loadCatalog()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        // Desligar a chave não a esconde de novo ao girar a tela.
        outState.putInt(KEY_TAPS, diagnostics.taps)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        executor.shutdown()
        super.onDestroy()
    }

    private fun tapVersion() {
        val wasUnlocked = diagnostics.unlocked
        diagnostics = diagnostics.tap()
        if (wasUnlocked || !diagnostics.unlocked) return
        binding.diagnosticsCard.isVisible = true
        // A chave nasce abaixo da versão: traz para a tela e avisa o leitor de tela.
        binding.loggingRow.doOnNextLayout { row ->
            row.requestRectangleOnScreen(Rect(0, 0, row.width, row.height))
            // Obsoleto no Android 16, mas é o que fala uma vez só em todas as versões atendidas.
            @Suppress("DEPRECATION")
            row.announceForAccessibility(getString(R.string.about_logging_unlocked))
        }
    }

    private fun loadCatalog() {
        showCatalog(CatalogStatus.Loading)
        val context = applicationContext
        executor.execute {
            val status = try {
                catalogStatus(CatalogRepository.load(context).editionYears)
            } catch (error: IllegalStateException) {
                Log.e(LOG_TAG, "Falha ao carregar o catálogo", error)
                CatalogStatus.Failed
            }
            runOnUiThread { if (!isDestroyed) showCatalog(status) }
        }
    }

    private fun showCatalog(status: CatalogStatus) {
        val row = binding.catalogRow
        row.subtitle = when (status) {
            CatalogStatus.Loading -> getString(R.string.about_catalog_loading)
            is CatalogStatus.Ready -> getString(R.string.about_catalog_years, status.firstYear, status.lastYear)
            CatalogStatus.Failed -> getString(R.string.about_catalog_failed)
        }
        // Só a falha tem o que tocar.
        if (status == CatalogStatus.Failed) {
            row.trailing = ListRowView.Trailing.VALUE
            row.value = getString(R.string.retry)
            row.setOnClickListener { loadCatalog() }
        } else {
            row.trailing = ListRowView.Trailing.NONE
            row.setOnClickListener(null)
            row.isClickable = false
            row.isFocusable = false
        }
    }

    private companion object {
        const val KEY_TAPS = "version_taps"
        const val LOG_TAG = "TanqueCerto"
    }
}
