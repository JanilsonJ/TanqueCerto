package com.tanquecerto.app.ui.vehicle

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.Log
import android.view.View
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.Filter
import android.widget.Toast
import androidx.core.view.WindowCompat
import com.tanquecerto.app.R
import com.google.android.material.textfield.TextInputLayout
import com.tanquecerto.app.data.PhotoDraft
import com.tanquecerto.app.data.VehicleImages
import com.tanquecerto.app.data.VehicleStore
import com.tanquecerto.app.data.catalog.Catalog
import com.tanquecerto.app.data.catalog.CatalogEntry
import com.tanquecerto.app.data.catalog.CatalogRepository
import com.tanquecerto.app.databinding.ActivityVehicleFormBinding
import com.tanquecerto.app.domain.CarBody
import com.tanquecerto.app.domain.ConsumptionFill
import com.tanquecerto.app.domain.FuelComparator
import com.tanquecerto.app.domain.NumberInput
import com.tanquecerto.app.domain.TankInput
import com.tanquecerto.app.domain.UsageProfile
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.ui.common.Formatters
import com.tanquecerto.app.ui.common.applySystemInsets
import java.util.UUID
import java.util.concurrent.Executors

class VehicleFormActivity : Activity() {
    private lateinit var binding: ActivityVehicleFormBinding
    private val store by lazy { VehicleStore.from(this) }
    private val images by lazy { VehicleImages(applicationContext) }
    private val imageExecutor = Executors.newSingleThreadExecutor()
    private var existing: Vehicle? = null
    private var photo: PhotoDraft? = null

    /** Fixo desde a abertura: repetir um salvamento que falhou não duplica o carro. */
    private var draftId = ""
    private var importingUri: Uri? = null
    private var importVersion = 0
    private var body = CarBody.HATCH
    private var fill: ConsumptionFill? = null
    private var catalog: Catalog? = null
    private var catalogBrand: String? = null
    private var catalogModel: String? = null
    private var catalogYear: String? = null
    private var catalogVersion = NO_VERSION

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.getStringExtra(EXTRA_ID)
        existing = id?.let { wanted -> store.getVehicles().firstOrNull { it.id == wanted } }
        if (id != null && existing == null) {
            finish()
            return
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ActivityVehicleFormBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.applySystemInsets()
        restoreDraft(savedInstanceState)
        setupDropdowns()

        binding.formTitle.text = if (existing == null) "Novo Veículo" else "Editar Veículo"
        if (savedInstanceState == null) {
            existing?.let {
                populate(it)
                binding.modeToggle.check(binding.manualMode.id)
            }
        }
        loadCatalog()

        binding.catalogRetryButton.setOnClickListener { loadCatalog() }
        binding.saveVehicleButton.setOnClickListener { save() }
        binding.backButton.setOnClickListener { finish() }
        binding.resetButton.setOnClickListener { resetForm() }
        binding.choosePhotoButton.setOnClickListener { chooseImage() }
        binding.defaultImageButton.setOnClickListener { useDefaultImage() }
        importingUri?.let(::importPhoto)
    }

    /** Ouvintes de campo entram depois da restauração, para que ela não reescreva o que foi digitado. */
    override fun onPostCreate(savedInstanceState: Bundle?) {
        super.onPostCreate(savedInstanceState)
        if (isFinishing) return
        updateModeVisibility()
        binding.bodyInput.setText(getString(labelOf(body)), false)
        binding.modeToggle.addOnButtonCheckedListener { _, _, checked -> if (checked) updateModeVisibility() }
        binding.cycleToggle.addOnButtonCheckedListener { _, _, checked ->
            if (checked) selectedEntry()?.let(::applyConsumption)
        }
        onTextChange(binding.gasolineInput, binding.gasolineLayout) { updateFactor() }
        onTextChange(binding.ethanolInput, binding.ethanolLayout) { updateFactor() }
        onTextChange(binding.nameField, binding.nameLayout)
        onTextChange(binding.tankInput, binding.tankLayout)
        updateFactor()
        // Só agora marca e modelo, usados no rótulo, já foram restaurados.
        if (importingUri == null) showPhoto()
    }

    private fun restoreDraft(state: Bundle?) {
        draftId = existing?.id ?: state?.getString(KEY_DRAFT_ID) ?: UUID.randomUUID().toString()
        val original = existing?.photoPath
        val current = if (state == null) original else state.getString(KEY_PHOTO)
        // Um salvamento que falhou pode ter deixado a foto em um carro: nunca apagar a que está em uso.
        photo = PhotoDraft(original, current) { path ->
            if (store.getVehicles().none { it.photoPath == path }) images.delete(path)
        }
        body = state?.getString(KEY_BODY)?.let(CarBody::valueOf) ?: existing?.body ?: CarBody.HATCH
        if (state == null) return
        importingUri = state.getString(KEY_IMPORTING)?.let(Uri::parse)
        catalogBrand = state.getString(KEY_BRAND)
        catalogModel = state.getString(KEY_MODEL)
        catalogYear = state.getString(KEY_YEAR)
        catalogVersion = state.getInt(KEY_VERSION, NO_VERSION)
        if (state.containsKey(KEY_FILL_GASOLINE)) {
            fill = ConsumptionFill(
                state.getDouble(KEY_FILL_GASOLINE),
                state.getDouble(KEY_FILL_ETHANOL),
                state.getString(KEY_FILL_USAGE)?.let(UsageProfile::valueOf)
            )
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_DRAFT_ID, draftId)
        outState.putString(KEY_PHOTO, photo?.current)
        outState.putString(KEY_BODY, body.name)
        outState.putString(KEY_IMPORTING, importingUri?.toString())
        outState.putString(KEY_BRAND, catalogBrand)
        outState.putString(KEY_MODEL, catalogModel)
        outState.putString(KEY_YEAR, catalogYear)
        outState.putInt(KEY_VERSION, catalogVersion)
        fill?.let {
            outState.putDouble(KEY_FILL_GASOLINE, it.gasolineKmPerLiter)
            outState.putDouble(KEY_FILL_ETHANOL, it.ethanolKmPerLiter)
            outState.putString(KEY_FILL_USAGE, it.usage?.name)
        }
    }

    private fun updateModeVisibility() {
        val isCatalog = binding.modeToggle.checkedButtonId == binding.catalogMode.id
        binding.catalogPanel.visibility = if (isCatalog) View.VISIBLE else View.GONE
        binding.manualFieldsPanel.visibility = if (isCatalog) View.GONE else View.VISIBLE
    }

    private fun populate(car: Vehicle) {
        binding.brandField.setText(car.brand)
        binding.modelField.setText(car.model)
        binding.nameField.setText(car.name)
        binding.versionField.setText(car.version)
        val gasoline = car.gasolineKmPerLiter?.let(Formatters::consumption).orEmpty()
        val ethanol = car.ethanolKmPerLiter?.let(Formatters::consumption).orEmpty()
        binding.gasolineInput.setText(gasoline)
        binding.ethanolInput.setText(ethanol)
        binding.tankInput.setText(car.tankLiters?.toString().orEmpty())
        fill = fillOf(gasoline, ethanol, car.usage)
        car.usage?.let { binding.cycleToggle.check(buttonOf(it)) }
    }

    private fun buttonOf(usage: UsageProfile): Int = when (usage) {
        UsageProfile.CITY -> binding.cityCycle.id
        UsageProfile.MIXED -> binding.mixedCycle.id
        UsageProfile.ROAD -> binding.roadCycle.id
    }

    /** Guarda o que o app escreveu nos campos, já no arredondamento em que aparece. */
    private fun fillOf(gasoline: String, ethanol: String, usage: UsageProfile?): ConsumptionFill? {
        val gasolineValue = NumberInput.parseConsumption(gasoline) ?: return null
        val ethanolValue = NumberInput.parseConsumption(ethanol) ?: return null
        return ConsumptionFill(gasolineValue, ethanolValue, usage)
    }

    private fun resetForm() {
        catalogBrand = null
        catalogModel = null
        catalogYear = null
        catalogVersion = NO_VERSION
        fill = null
        body = CarBody.HATCH
        listOf(binding.catalogBrand, binding.catalogModel, binding.catalogYear, binding.catalogVersion)
            .forEach { it.setText("", false) }
        listOf(
            binding.brandField, binding.modelField, binding.nameField, binding.versionField,
            binding.gasolineInput, binding.ethanolInput, binding.tankInput
        ).forEach { it.setText("") }
        listOf(binding.nameLayout, binding.gasolineLayout, binding.ethanolLayout, binding.tankLayout)
            .forEach { it.error = null }
        binding.bodyInput.setText(getString(labelOf(body)), false)
        bindCatalog()
        useDefaultImage()
    }

    private fun setupDropdowns() {
        listOf(
            binding.catalogBrand, binding.catalogModel, binding.catalogYear, binding.catalogVersion,
            binding.bodyInput
        ).forEach { view ->
            view.inputType = InputType.TYPE_NULL
            view.isFocusable = false
            view.isClickable = true
            view.setOnClickListener { view.showDropDown() }
        }
        fill(binding.bodyInput, CarBody.entries.map { getString(labelOf(it)) }) { body = CarBody.entries[it] }
        bindCatalog()
    }

    private fun fill(view: AutoCompleteTextView, options: List<String>, selected: (Int) -> Unit) {
        view.setAdapter(UnfilteredAdapter(options))
        view.isEnabled = options.isNotEmpty()
        view.setOnItemClickListener { _, _, position, _ -> selected(position) }
    }

    private fun loadCatalog() {
        binding.catalogStatus.visibility = View.VISIBLE
        binding.catalogStatus.setText(R.string.catalog_loading)
        binding.catalogRetryButton.visibility = View.GONE
        val appContext = applicationContext
        catalogExecutor.execute {
            val loaded = try {
                CatalogRepository.load(appContext)
            } catch (error: IllegalStateException) {
                Log.e(LOG_TAG, "Falha ao carregar o catálogo", error)
                null
            }
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                if (loaded == null) {
                    binding.catalogStatus.setText(R.string.catalog_failed)
                    binding.catalogRetryButton.visibility = View.VISIBLE
                } else {
                    binding.catalogStatus.visibility = View.GONE
                    catalog = loaded
                    bindCatalog()
                }
            }
        }
    }

    /** Preenche as quatro listas conforme o que já foi escolhido; sem catálogo, ficam desabilitadas. */
    private fun bindCatalog() {
        val brand = catalogBrand
        val model = catalogModel
        val brands = catalog?.brands().orEmpty()
        val models = brand?.let { catalog?.models(it) }.orEmpty()
        val years = if (brand != null && model != null) catalog?.years(brand, model).orEmpty() else emptyList()
        val versions = selectedVersions()

        fill(binding.catalogBrand, brands) { position ->
            catalogBrand = brands[position]
            catalogModel = null
            catalogYear = null
            clearVersion()
            binding.catalogModel.setText("", false)
            binding.catalogYear.setText("", false)
            bindCatalog()
        }
        fill(binding.catalogModel, models) { position ->
            catalogModel = models[position]
            catalogYear = null
            clearVersion()
            binding.catalogYear.setText("", false)
            bindCatalog()
        }
        fill(binding.catalogYear, years) { position ->
            catalogYear = years[position]
            clearVersion()
            bindCatalog()
        }
        fill(binding.catalogVersion, versionLabels(versions)) { position ->
            catalogVersion = position
            applyVersion(versions[position])
        }
    }

    private fun clearVersion() {
        catalogVersion = NO_VERSION
        binding.catalogVersion.setText("", false)
    }

    private fun selectedVersions(): List<CatalogEntry> {
        val brand = catalogBrand ?: return emptyList()
        val model = catalogModel ?: return emptyList()
        val year = catalogYear ?: return emptyList()
        return catalog?.versions(brand, model, year).orEmpty()
    }

    private fun selectedEntry(): CatalogEntry? = selectedVersions().getOrNull(catalogVersion)

    /** Todas as versões aparecem; as de mesmo nome levam o consumo na linha para serem distinguidas. */
    private fun versionLabels(versions: List<CatalogEntry>): List<String> {
        val namesakes = versions.groupingBy { it.version }.eachCount()
        return versions.map { entry ->
            if (namesakes.getValue(entry.version) == 1) {
                entry.version
            } else {
                getString(
                    R.string.version_with_consumption,
                    entry.version,
                    Formatters.consumption(entry.ethanolCity),
                    Formatters.consumption(entry.ethanolRoad),
                    Formatters.consumption(entry.gasolineCity),
                    Formatters.consumption(entry.gasolineRoad)
                )
            }
        }
    }

    private fun applyVersion(entry: CatalogEntry) {
        binding.brandField.setText(entry.brand)
        binding.modelField.setText(entry.model)
        binding.versionField.setText("${entry.version} • ${entry.year}")
        // Editando, o apelido que a pessoa deu não é trocado pela sugestão do catálogo.
        if (existing == null) {
            binding.nameField.setText("${entry.model} ${entry.version}".take(SUGGESTED_NAME_LENGTH))
        }
        applyConsumption(entry)
        showPhoto()
    }

    private fun applyConsumption(entry: CatalogEntry) {
        val usage = UsageProfile.entries.first { buttonOf(it) == binding.cycleToggle.checkedButtonId }
        val consumption = entry.consumption(usage)
        val gasoline = Formatters.consumption(consumption.gasolineKmPerLiter)
        val ethanol = Formatters.consumption(consumption.ethanolKmPerLiter)
        binding.gasolineInput.setText(gasoline)
        binding.ethanolInput.setText(ethanol)
        fill = fillOf(gasoline, ethanol, usage)
    }

    private fun updateFactor() {
        val gasoline = NumberInput.parseConsumption(binding.gasolineInput.text.toString())
        val ethanol = NumberInput.parseConsumption(binding.ethanolInput.text.toString())
        val cutoff = FuelComparator.ethanolCutoff(Vehicle(draftId, "", gasoline, ethanol))
        if (cutoff != null) {
            binding.factorPreview.text = getString(R.string.factor_preview, Formatters.cutoff(cutoff))
            binding.factorPreview.setTextColor(getColor(R.color.legacy_primary))
        } else {
            binding.factorPreview.setText(R.string.factor_missing)
            binding.factorPreview.setTextColor(getColor(R.color.legacy_textSecondary))
        }
    }

    private fun onTextChange(
        view: android.widget.EditText,
        layout: TextInputLayout,
        changed: () -> Unit = {}
    ) {
        view.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                layout.error = null
                changed()
            }
            override fun afterTextChanged(s: Editable?) = Unit
        })
    }

    private fun chooseImage() {
        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
        }, REQUEST_IMAGE)
    }

    @Deprecated("Uses the platform document picker for broad Android compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_IMAGE && resultCode == RESULT_OK) data?.data?.let(::importPhoto)
    }

    private fun importPhoto(uri: Uri) {
        val version = ++importVersion
        importingUri = uri
        binding.saveVehicleButton.isEnabled = false
        binding.photoModelLabel.setText(R.string.photo_saving)
        imageExecutor.execute {
            val path = images.import(uri)
            runOnUiThread {
                // Tela encerrada ou recriada, ou escolha substituída: a cópia não tem dono.
                if (isFinishing || isDestroyed || version != importVersion) {
                    path?.let(images::delete)
                    return@runOnUiThread
                }
                importingUri = null
                binding.saveVehicleButton.isEnabled = true
                if (path != null) {
                    photo?.choose(path)
                } else {
                    Toast.makeText(this, R.string.photo_failed, Toast.LENGTH_LONG).show()
                }
                showPhoto()
            }
        }
    }

    private fun useDefaultImage() {
        importVersion++
        importingUri = null
        binding.saveVehicleButton.isEnabled = true
        photo?.choose(null)
        showPhoto()
    }

    private fun showPhoto() {
        val bitmap = photo?.current?.let(BitmapFactory::decodeFile)
        if (bitmap != null) {
            binding.vehicleImage.setImageBitmap(bitmap)
            binding.photoModelLabel.setText(R.string.photo_device)
        } else {
            binding.vehicleImage.setImageResource(R.drawable.ic_directions_car)
            val car = listOf(binding.brandField, binding.modelField)
                .map { it.text.toString().trim() }
                .filter(String::isNotBlank)
                .joinToString(" ")
            binding.photoModelLabel.text = car.ifBlank { getString(R.string.photo_default) }
        }
    }

    private fun save() {
        val name = binding.nameField.text.toString().trim()
        val gasoline = NumberInput.parseConsumption(binding.gasolineInput.text.toString())
        val ethanol = NumberInput.parseConsumption(binding.ethanolInput.text.toString())
        val tank = NumberInput.parseTank(binding.tankInput.text.toString())

        val consumptionError = getString(
            R.string.error_consumption_range,
            NumberInput.CONSUMPTION_RANGE.start.toInt(),
            NumberInput.CONSUMPTION_RANGE.endInclusive.toInt()
        )
        binding.nameLayout.error = if (name.isEmpty()) getString(R.string.error_name_required) else null
        binding.gasolineLayout.error = if (gasoline == null) consumptionError else null
        binding.ethanolLayout.error = if (ethanol == null) consumptionError else null
        binding.tankLayout.error = if (tank == TankInput.Invalid) {
            getString(R.string.error_tank_range, NumberInput.TANK_RANGE.first, NumberInput.TANK_RANGE.last)
        } else {
            null
        }
        val firstInvalid = listOf(binding.nameLayout, binding.gasolineLayout, binding.ethanolLayout, binding.tankLayout)
            .firstOrNull { it.error != null }
        if (firstInvalid != null || gasoline == null || ethanol == null) {
            firstInvalid?.editText?.requestFocus()
            return
        }

        val current = existing
        val base = current ?: Vehicle(draftId, name, gasoline, ethanol)
        val vehicle = base.copy(
            name = name,
            gasolineKmPerLiter = gasoline,
            ethanolKmPerLiter = ethanol,
            brand = binding.brandField.text.toString().trim(),
            model = binding.modelField.text.toString().trim(),
            version = binding.versionField.text.toString().trim(),
            tankLiters = (tank as? TankInput.Liters)?.value,
            usage = fill?.usageFor(gasoline, ethanol),
            body = body,
            photoPath = photo?.current
        )
        val saved = if (current == null) store.add(vehicle) else store.update(vehicle)
        if (saved) finish() else Toast.makeText(this, R.string.vehicle_save_failed, Toast.LENGTH_LONG).show()
    }

    override fun onDestroy() {
        if (isFinishing) photo?.abandon()
        // shutdown, e não shutdownNow: a cópia em andamento termina e é apagada por quem a pediu.
        imageExecutor.shutdown()
        super.onDestroy()
    }

    private fun labelOf(body: CarBody): Int = when (body) {
        CarBody.HATCH -> R.string.body_hatch
        CarBody.SEDAN -> R.string.body_sedan
        CarBody.SUV -> R.string.body_suv
        CarBody.PICKUP -> R.string.body_pickup
        CarBody.WAGON -> R.string.body_wagon
        CarBody.MINIVAN -> R.string.body_minivan
    }

    /** O filtro padrão esconderia as outras opções depois da primeira escolha. */
    private inner class UnfilteredAdapter(private val options: List<String>) :
        ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, options) {
        private val keepAll = object : Filter() {
            override fun performFiltering(constraint: CharSequence?) = FilterResults().apply {
                values = options
                count = options.size
            }

            override fun publishResults(constraint: CharSequence?, results: FilterResults?) = notifyDataSetChanged()
        }

        override fun getFilter(): Filter = keepAll
    }

    companion object {
        private const val EXTRA_STEP = "step"

        /**
         * Sem [vehicleId], cadastra um carro novo. Com ele, edita; [step] abre direto na parte que
         * a pessoa quer mudar.
         */
        fun intent(context: Context, vehicleId: String? = null, step: FormStep? = null): Intent =
            Intent(context, VehicleFormActivity::class.java)
                .putExtra(EXTRA_ID, vehicleId)
                .putExtra(EXTRA_STEP, step?.name)

        private const val EXTRA_ID = "vehicle_id"
        private const val REQUEST_IMAGE = 1001
        private const val NO_VERSION = -1
        private const val SUGGESTED_NAME_LENGTH = 30
        private const val LOG_TAG = "TanqueCerto"
        private const val KEY_DRAFT_ID = "draft_id"
        private const val KEY_PHOTO = "photo"
        private const val KEY_BODY = "body"
        private const val KEY_IMPORTING = "importing"
        private const val KEY_BRAND = "brand"
        private const val KEY_MODEL = "model"
        private const val KEY_YEAR = "year"
        private const val KEY_VERSION = "version"
        private const val KEY_FILL_GASOLINE = "fill_gasoline"
        private const val KEY_FILL_ETHANOL = "fill_ethanol"
        private const val KEY_FILL_USAGE = "fill_usage"

        /** Do processo: o catálogo é lido uma vez e sobrevive à tela. */
        private val catalogExecutor = Executors.newSingleThreadExecutor()
    }
}
