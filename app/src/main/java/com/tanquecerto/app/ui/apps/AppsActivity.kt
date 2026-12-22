package com.tanquecerto.app.ui.apps

import android.graphics.drawable.Drawable
import android.os.Bundle
import android.util.Log
import android.view.inputmethod.EditorInfo
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.RecyclerView
import com.tanquecerto.app.R
import com.tanquecerto.app.data.MonitoredAppsStore
import com.tanquecerto.app.databinding.AppsActivityBinding
import com.tanquecerto.app.ui.common.SkeletonController
import com.tanquecerto.app.ui.common.applySystemInsets
import com.tanquecerto.app.ui.settings.MonitoredApps
import java.util.concurrent.Executors

/** "Onde o widget aparece": os apps instalados, cada um com a sua chave. */
class AppsActivity : AppCompatActivity() {
    private lateinit var binding: AppsActivityBinding
    private lateinit var skeleton: SkeletonController
    private val executor = Executors.newSingleThreadExecutor()
    private val monitoredApps by lazy { MonitoredAppsStore.from(this) }
    private val adapter = AppsAdapter(::toggle)

    /** Nulo até a primeira carga dar certo. */
    private var apps: List<InstalledApp>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = AppsActivityBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setTitle(R.string.apps_title)
        applyInsets()

        binding.header.setOnBackClickListener { finish() }
        // A rolagem salva só é aplicada quando a lista tiver chegado.
        adapter.stateRestorationPolicy = RecyclerView.Adapter.StateRestorationPolicy.PREVENT_WHEN_EMPTY
        binding.appsList.adapter = adapter
        binding.appsList.itemAnimator = null
        setUpSearch()
        binding.appsEmpty.setOnActionClickListener { binding.appsSearch.text = "" }
        skeleton = SkeletonController(
            binding.appsSkeleton, binding.appsContent, binding.appsErrorArea, getString(R.string.apps_loading)
        )
        binding.appsError.setOnActionClickListener(::load)
    }

    // Ao voltar, um app pode ter sido instalado ou removido.
    override fun onStart() {
        super.onStart()
        load()
    }

    override fun onDestroy() {
        skeleton.cancel()
        executor.shutdown()
        super.onDestroy()
    }

    private fun applyInsets() {
        binding.root.applySystemInsets(bottom = false, drawUnderBars = false)
        listOf(binding.appsList, binding.appsEmptyArea, binding.appsErrorArea)
            .forEach { it.applySystemInsets(top = false, horizontal = false) }
    }

    private fun setUpSearch() {
        binding.appsSearch.editText.doAfterTextChanged {
            // Outra busca, outra lista: começa do alto. Na restauração, a lista ainda não chegou.
            render { binding.appsList.scrollToPosition(0) }
        }
        binding.appsSearch.editText.setOnEditorActionListener { view, action, _ ->
            if (action != EditorInfo.IME_ACTION_SEARCH) return@setOnEditorActionListener false
            WindowCompat.getInsetsController(window, view).hide(WindowInsetsCompat.Type.ime())
            true
        }
    }

    private fun load() {
        if (apps == null) skeleton.showLoading()
        executor.execute {
            val loaded = try {
                installedApps()
            } catch (error: RuntimeException) {
                // O sistema pode falhar ao listar (processo dele reiniciando, resposta grande demais).
                Log.w(TAG, "Falha ao listar os apps", error)
                emptyList()
            }
            runOnUiThread { if (!isDestroyed) show(loaded) }
        }
    }

    /** Roda fora da thread principal: nomes e ícones são lidos de cada APK. */
    private fun installedApps(): List<Pair<InstalledApp, Drawable>> =
        MonitoredApps.launcherActivities(packageManager)
            // O nome e o ícone do app, não os da tela de abertura.
            .map { it.activityInfo.applicationInfo }
            .distinctBy { it.packageName }
            .filterNot { it.packageName == packageName }
            .map {
                InstalledApp(it.packageName, it.loadLabel(packageManager).toString()) to it.loadIcon(packageManager)
            }

    private fun show(loaded: List<Pair<InstalledApp, Drawable>>) {
        // Nenhum outro app com tela de abertura é falha, não um celular vazio. Uma recarga que falha
        // mantém a lista que já está na tela.
        if (loaded.isEmpty()) {
            if (apps == null) skeleton.showError()
            return
        }
        val first = apps == null
        apps = loaded.map { it.first }
        adapter.icons = loaded.associate { (app, icon) -> app.packageName to icon }
        render()
        if (first) skeleton.showContent()
    }

    private fun render(onShown: Runnable? = null) {
        val installed = apps ?: return
        val query = binding.appsSearch.text.trim()
        val rows = appRows(installed, monitoredApps.selected(), query)
        binding.appsEmptyArea.isVisible = rows.isEmpty()
        binding.appsList.isVisible = rows.isNotEmpty()
        if (rows.isEmpty()) {
            binding.appsEmpty.setContent(
                getString(R.string.apps_empty_title, query),
                getString(R.string.apps_empty_text)
            )
        }
        adapter.submitList(rows, onShown)
    }

    private fun toggle(packageName: String, checked: Boolean) {
        monitoredApps.setMonitored(packageName, checked)
        render()
    }

    private companion object {
        const val TAG = "TanqueCerto"
    }
}
