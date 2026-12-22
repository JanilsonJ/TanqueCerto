package com.tanquecerto.app

import android.app.Activity
import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AlertDialog
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.tanquecerto.app.databinding.ActivityMainBinding
import com.tanquecerto.app.databinding.ItemGarageVehicleBinding
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private lateinit var binding: ActivityMainBinding
    private val images = Executors.newSingleThreadExecutor()
    private val store by lazy { VehicleStore(this) }

    private companion object {
        const val SERVICE_RECHECK_MS = 2_000L
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applySystemBarInsets(binding.root)

        binding.activateButton.setOnClickListener { openOnboarding() }
        binding.selectAppsButton.setOnClickListener { startActivity(Intent(this, AppSelectionActivity::class.java)) }
        binding.manageCarsButton.setOnClickListener { openForm(null) }
        binding.addVehicleBottomButton.setOnClickListener { openForm(null) }
        binding.firstVehicleButton.setOnClickListener { openForm(null) }
        binding.settingsButton.setOnClickListener { startActivity(Intent(this, SettingsActivity::class.java)) }
        binding.serviceStatus.setOnClickListener {
            if (AccessibilityAccess.isEnabled(this)) startActivity(Intent(this, SettingsActivity::class.java))
            else openOnboarding()
        }

        val firstRun = savedInstanceState == null && !SettingsStore(this).onboardingShown
        if (firstRun && !AccessibilityAccess.isEnabled(this)) openOnboarding()
    }

    private fun openOnboarding() = startActivity(Intent(this, OnboardingActivity::class.java))

    override fun onResume() {
        super.onResume()
        updateStatuses()
        // O Android pode levar um instante para religar o serviço, por exemplo após atualizar o app.
        binding.root.postDelayed(::updateStatuses, SERVICE_RECHECK_MS)
        renderGarage()
        updateSelectedApps()
    }

    override fun onDestroy() {
        images.shutdownNow()
        super.onDestroy()
    }

    private fun renderGarage() {
        val cars = store.getVehicles()
        val active = store.getSelectedVehicle()
        binding.garageList.removeAllViews()
        binding.firstVehicleButton.visibility = if (cars.isEmpty()) View.VISIBLE else View.GONE
        binding.addVehicleBottomButton.visibility = if (cars.isNotEmpty()) View.VISIBLE else View.GONE
        binding.activeWidgetBadge.visibility = if (active != null) View.VISIBLE else View.GONE
        binding.vehiclesSectionTitle.text = if (cars.isEmpty()) "Meus Veículos" else "Meus Veículos (${cars.size})"

        if (active == null) {
            binding.vehicleTitle.text = "Sua garagem começa aqui"
            binding.vehicleSubtitle.text = "Cadastre um veículo para comparar combustíveis"
            binding.cutoffBadge.text = "Corte: —"
            binding.inmetroReference.text = ""
            binding.vehicleImage.setImageResource(R.drawable.ic_directions_car)
        } else {
            binding.vehicleTitle.text = active.name
            binding.vehicleSubtitle.text = listOf(active.brand, active.model, active.version)
                .filter(String::isNotBlank)
                .distinct()
                .joinToString(" • ")
                .ifBlank { active.consumptionLabel() }
            val cutoff = cutoffPercent(active)
            binding.cutoffBadge.text = cutoff?.let {
                "Corte: ${formatPtPercent(it)} (Etanol compensa)"
            } ?: "Corte etanol não informado"
            binding.inmetroReference.text = formatConsumptionSummary(active)
            loadVehicleImage(active)
        }

        cars.forEach { car ->
            val isSelected = car.id == active?.id
            val itemBinding = ItemGarageVehicleBinding.inflate(layoutInflater, binding.garageList, false)
            itemBinding.root.setBackgroundResource(
                if (isSelected) R.drawable.bg_vehicle_item_selected else R.drawable.bg_vehicle_item
            )
            itemBinding.itemCarName.text = car.name
            val cutoffText = cutoffPercent(car)?.let { "(${formatPtPercent(it)})" }
            val gasText = car.gasolineKmPerLiter?.let { "${formatConsumption(it)} km/l (G)" }
            itemBinding.itemCarMeta.text = listOfNotNull(cutoffText, gasText).joinToString(" • ")
                .ifBlank { car.consumptionLabel() }
            itemBinding.itemActiveCheck.visibility = if (isSelected) View.VISIBLE else View.GONE
            val thumbnail = car.localImagePath?.let(BitmapFactory::decodeFile)
            if (thumbnail != null) {
                itemBinding.itemCarThumb.setImageBitmap(thumbnail)
                itemBinding.itemCarThumb.setPadding(0, 0, 0, 0)
                itemBinding.itemCarThumb.imageTintList = null
            } else {
                itemBinding.itemCarThumb.setImageResource(R.drawable.ic_directions_car)
                itemBinding.itemCarThumb.setPadding(5, 5, 5, 5)
                itemBinding.itemCarThumb.imageTintList = android.content.res.ColorStateList.valueOf(getColor(R.color.textSecondary))
            }

            itemBinding.root.setOnClickListener {
                if (!isSelected) {
                    store.select(car)
                    renderGarage()
                }
            }
            itemBinding.itemMoreButton.setOnClickListener {
                val options = if (isSelected) arrayOf("Editar", "Excluir") else arrayOf("Tornar ativo", "Editar", "Excluir")
                AlertDialog.Builder(this@MainActivity)
                    .setTitle(car.name)
                    .setItems(options) { _, which ->
                        val choice = options[which]
                        when (choice) {
                            "Tornar ativo" -> {
                                store.select(car)
                                renderGarage()
                            }
                            "Editar" -> openForm(car)
                            "Excluir" -> {
                                store.deleteVehicle(car.id)
                                renderGarage()
                            }
                        }
                    }
                    .show()
            }
            binding.garageList.addView(itemBinding.root)
        }
    }

    private fun cutoffPercent(car: Vehicle): Double? =
        if (car.gasolineKmPerLiter != null && car.ethanolKmPerLiter != null && car.gasolineKmPerLiter > 0) {
            car.ethanolKmPerLiter / car.gasolineKmPerLiter * 100.0
        } else {
            null
        }

    private fun formatPtPercent(value: Double): String =
        String.format(Locale("pt", "BR"), "%.1f%%", value)

    private fun formatConsumptionSummary(car: Vehicle): String {
        val g = car.gasolineKmPerLiter?.let { "${formatConsumption(it)} km/l (G)" }
        val e = car.ethanolKmPerLiter?.let { "${formatConsumption(it)} km/l (E)" }
        return listOfNotNull(g, e).joinToString(" • ").ifBlank { car.consumptionLabel() }
            .let { "Média: $it" }
    }

    private fun loadVehicleImage(car: Vehicle) {
        val bitmap = car.localImagePath?.let(BitmapFactory::decodeFile)
        if (bitmap != null) binding.vehicleImage.setImageBitmap(bitmap)
        else binding.vehicleImage.setImageResource(R.drawable.ic_directions_car)
    }

    private fun openForm(car: Vehicle?) {
        startActivity(Intent(this, VehicleFormActivity::class.java).apply {
            car?.let { putExtra(VehicleFormActivity.EXTRA_ID, it.id) }
        })
    }

    private fun updateSelectedApps() {
        val selected = getSharedPreferences(FuelCalculatorAccessibilityService.PREFERENCES, MODE_PRIVATE)
            .getStringSet(FuelCalculatorAccessibilityService.TARGET_PACKAGES_KEY, emptySet())
            .orEmpty()
        if (selected.isEmpty()) {
            binding.selectedAppsStatus.text = "Apps Ativos: PostoAki (detecção automática)"
        } else {
            val names = selected.map { pkg ->
                runCatching {
                    val appInfo = packageManager.getApplicationInfo(pkg, 0)
                    packageManager.getApplicationLabel(appInfo).toString()
                }.getOrElse { pkg }
            }.sorted()
            binding.selectedAppsStatus.text = "Apps Ativos: ${names.joinToString(", ")}"
        }
    }

    private fun updateStatuses() {
        val ready = AccessibilityAccess.isEnabled(this)
        binding.permissionsBanner.visibility = if (ready) View.GONE else View.VISIBLE
        val stalled = !ready && AccessibilityAccess.isStalled(this)
        binding.permissionsTitle.text =
            if (stalled) "O widget parou de funcionar" else "O widget ainda não está ativo"
        binding.activateButton.text = if (stalled) "Reativar widget" else "Ativar widget"

        if (ready) {
            binding.serviceStatus.text = "● SERVIÇO ATIVO"
            binding.serviceStatus.setTextColor(getColor(R.color.primary))
            binding.serviceStatus.setBackgroundResource(R.drawable.bg_status_pill_active)
            binding.widgetReadyStatus.text = "Widget pronto para uso"
        } else {
            binding.serviceStatus.text = "● INATIVO"
            binding.serviceStatus.setTextColor(getColor(R.color.secondary))
            binding.serviceStatus.setBackgroundResource(R.drawable.bg_status_pill_warning)
            binding.widgetReadyStatus.text = "Ative o widget para usar nos postos"
        }
    }
}

internal fun applySystemBarInsets(target: View) {
    val initialLeft = target.paddingLeft
    val initialTop = target.paddingTop
    val initialRight = target.paddingRight
    val initialBottom = target.paddingBottom
    if (target is android.view.ViewGroup) target.clipToPadding = false
    ViewCompat.setOnApplyWindowInsetsListener(target) { view, insets ->
        val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
        view.setPadding(
            initialLeft + bars.left,
            initialTop + bars.top,
            initialRight + bars.right,
            initialBottom + bars.bottom
        )
        insets
    }
    ViewCompat.requestApplyInsets(target)
}

object WikimediaImages {
    fun search(brand: String, model: String): String? = runCatching {
        val query = listOf(brand, model).filter(String::isNotBlank).joinToString(" ").trim()
        val encoded = java.net.URLEncoder.encode(query, "UTF-8")
        val url = URL("https://commons.wikimedia.org/w/api.php?action=query&generator=search&gsrsearch=filetype%3Abitmap%20$encoded&gsrnamespace=6&gsrlimit=1&prop=imageinfo&iiprop=url&iiurlwidth=900&format=json")
        val connection = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 7000
            readTimeout = 7000
            setRequestProperty("User-Agent", "TanqueCertoAndroidApp/1.0 (https://github.com)")
        }
        connection.inputStream.bufferedReader().use { reader ->
            val root = org.json.JSONObject(reader.readText()).optJSONObject("query")?.optJSONObject("pages") ?: return null
            val page = root.keys().asSequence().mapNotNull(root::optJSONObject).firstOrNull() ?: return null
            page.optJSONArray("imageinfo")?.optJSONObject(0)?.optString("thumburl")?.takeIf(String::isNotBlank)
        }
    }.getOrNull()

    fun download(url: String): android.graphics.Bitmap? = runCatching {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 7000
            readTimeout = 7000
            setRequestProperty("User-Agent", "TanqueCertoAndroidApp/1.0 (https://github.com)")
        }
        connection.inputStream.use(android.graphics.BitmapFactory::decodeStream)
    }.getOrNull()
}
