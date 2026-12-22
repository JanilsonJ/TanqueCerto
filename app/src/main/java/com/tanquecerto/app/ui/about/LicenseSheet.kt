package com.tanquecerto.app.ui.about

import android.content.Context
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.FragmentManager
import com.tanquecerto.app.R
import com.tanquecerto.app.databinding.AboutLicenseSheetBinding
import com.tanquecerto.app.ui.common.AppSheetFragment
import java.io.IOException
import java.util.concurrent.Executors

/** A licença OFL da Figtree, lida do arquivo que vai no APK. */
class LicenseSheet : AppSheetFragment() {
    private val executor = Executors.newSingleThreadExecutor()
    private var binding: AboutLicenseSheetBinding? = null

    override fun sheetTitle(): CharSequence = getString(R.string.about_font_title)

    override fun createContent(inflater: LayoutInflater, parent: ViewGroup, state: Bundle?): View {
        val views = AboutLicenseSheetBinding.inflate(inflater, parent, false)
        binding = views
        views.licenseRetry.setOnClickListener { load(inflater.context.applicationContext) }
        load(inflater.context.applicationContext)
        return views.root
    }

    override fun onDestroyView() {
        binding = null
        super.onDestroyView()
    }

    override fun onDestroy() {
        executor.shutdown()
        super.onDestroy()
    }

    private fun load(context: Context) {
        binding?.licenseText?.setText(R.string.about_license_loading)
        binding?.licenseRetry?.isVisible = false
        executor.execute {
            val license = try {
                reflow(context.assets.open(ASSET).bufferedReader().use { it.readText() })
            } catch (error: IOException) {
                Log.w(LOG_TAG, "Falha ao ler a licença da fonte", error)
                null
            }
            // Gaveta fechada ou recriada nesse meio tempo: não há mais onde mostrar.
            activity?.runOnUiThread {
                val views = binding ?: return@runOnUiThread
                views.licenseText.text = license ?: getString(R.string.about_license_failed)
                views.licenseRetry.isVisible = license == null
            }
        }
    }

    companion object {
        private const val ASSET = "licenses/figtree_OFL.txt"
        private const val LOG_TAG = "TanqueCerto"
        private const val TAG = "font_license"

        fun show(manager: FragmentManager) {
            if (manager.findFragmentByTag(TAG) == null) LicenseSheet().show(manager, TAG)
        }
    }
}
