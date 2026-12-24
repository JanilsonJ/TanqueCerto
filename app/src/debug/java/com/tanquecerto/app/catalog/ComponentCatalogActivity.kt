package com.tanquecerto.app.catalog

import android.graphics.Bitmap
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.graphics.drawable.toBitmap
import androidx.core.widget.TextViewCompat
import com.google.android.material.color.MaterialColors
import com.tanquecerto.app.R
import com.tanquecerto.app.databinding.ActivityComponentCatalogBinding
import com.tanquecerto.app.domain.CarColor
import com.tanquecerto.app.domain.VehicleBody
import com.tanquecerto.app.ui.common.AppSnackbar
import com.tanquecerto.app.ui.common.BusyButton
import com.tanquecerto.app.ui.common.SkeletonController
import com.tanquecerto.app.ui.common.VehicleDrawable
import com.tanquecerto.app.ui.common.VehicleSceneDrawable
import com.tanquecerto.app.ui.common.VehicleThumbnailView
import com.tanquecerto.app.ui.common.applySystemInsets
import com.tanquecerto.app.ui.common.vehicleDescription
import java.io.File

/**
 * Todos os componentes e recursos do design em todos os estados, só na versão de desenvolvimento:
 * `adb shell am start -n com.tanquecerto.app/.catalog.ComponentCatalogActivity`
 */
class ComponentCatalogActivity : AppCompatActivity() {

    private lateinit var binding: ActivityComponentCatalogBinding
    private lateinit var skeleton: SkeletonController
    private var finishLoading: Runnable? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityComponentCatalogBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.catalogRoot.applySystemInsets()

        setUpTheme()
        addTextStyles()
        addColors()
        addIcons()
        addBrand()
        setUpButtons()
        setUpFields(restored = savedInstanceState != null)
        setUpRows()
        setUpFeedback()
        setUpSkeleton()
        addCars()
        addScenes()
        addThumbnails()
        addWidgetSamples(binding.catalogWidget)
    }

    override fun onDestroy() {
        finishLoading?.let { binding.root.removeCallbacks(it) }
        skeleton.cancel()
        super.onDestroy()
    }

    private fun setUpTheme() {
        val modes = listOf(
            AppCompatDelegate.MODE_NIGHT_NO,
            AppCompatDelegate.MODE_NIGHT_YES,
            AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        )
        // Sem escolha feita, o modo é "não especificado", que equivale a seguir o sistema.
        val current = modes.indexOf(delegate.localNightMode)
        binding.catalogTheme.selectedIndex = if (current >= 0) current else modes.lastIndex
        binding.catalogTheme.onSelectionChange = { delegate.localNightMode = modes[it] }
    }

    private fun addTextStyles() {
        val surface = com.google.android.material.R.attr.colorSurface
        val inverse = com.google.android.material.R.attr.colorSurfaceInverse
        val container = com.google.android.material.R.attr.colorPrimaryContainer
        listOf(
            R.style.TextAppearance_TanqueCerto,
            R.style.TextAppearance_TanqueCerto_Display,
            R.style.TextAppearance_TanqueCerto_Title,
            R.style.TextAppearance_TanqueCerto_CardTitle,
            R.style.TextAppearance_TanqueCerto_WidgetTitle,
            R.style.TextAppearance_TanqueCerto_Heading,
            R.style.TextAppearance_TanqueCerto_ScreenTitle,
            R.style.TextAppearance_TanqueCerto_Price,
            R.style.TextAppearance_TanqueCerto_Input,
            R.style.TextAppearance_TanqueCerto_Body,
            R.style.TextAppearance_TanqueCerto_Body_Item,
            R.style.TextAppearance_TanqueCerto_Support,
            R.style.TextAppearance_TanqueCerto_Caption,
            R.style.TextAppearance_TanqueCerto_Caption_Label,
            R.style.TextAppearance_TanqueCerto_Small,
            R.style.TextAppearance_TanqueCerto_Small_Tag,
            R.style.TextAppearance_TanqueCerto_HeaderTab,
            R.style.TextAppearance_TanqueCerto_HeaderBrand,
            R.style.TextAppearance_TanqueCerto_HeaderScreen,
            R.style.TextAppearance_TanqueCerto_Segment,
            R.style.TextAppearance_TanqueCerto_Segment_Selected,
            R.style.TextAppearance_TanqueCerto_FuelLetter,
            R.style.TextAppearance_TanqueCerto_Stat,
            R.style.TextAppearance_TanqueCerto_Snackbar,
            R.style.TextAppearance_TanqueCerto_SnackbarAction,
            R.style.TextAppearance_TanqueCerto_Shortcut,
            R.style.TextAppearance_TanqueCerto_ExpensesTotal,
            R.style.TextAppearance_TanqueCerto_ExpensesMonth,
            R.style.TextAppearance_TanqueCerto_ExpensesMonth_Selected,
            R.style.TextAppearance_TanqueCerto_HistoryLastPrice,
            R.style.TextAppearance_TanqueCerto_HistoryPrice,
            R.style.TextAppearance_TanqueCerto_HistoryPrice_Best
        ).forEach { style ->
            binding.catalogType.addView(label(resources.getResourceEntryName(style)))
            val sample = TextView(this)
            TextViewCompat.setTextAppearance(sample, style)
            sample.setText(R.string.catalog_type_sample)
            // Estes quatro têm cor própria e só aparecem sobre o fundo em que são usados.
            when (style) {
                R.style.TextAppearance_TanqueCerto_FuelLetter ->
                    sample.setBackgroundResource(R.color.fuel_ethanol)
                R.style.TextAppearance_TanqueCerto_Snackbar,
                R.style.TextAppearance_TanqueCerto_SnackbarAction ->
                    sample.setBackgroundColor(MaterialColors.getColor(sample, inverse))
                R.style.TextAppearance_TanqueCerto_HistoryPrice_Best ->
                    sample.setBackgroundColor(MaterialColors.getColor(sample, container))
                else -> sample.setBackgroundColor(MaterialColors.getColor(sample, surface))
            }
            binding.catalogType.addView(sample)
        }
    }

    private fun addColors() {
        val swatches = listOf(
            R.color.background, R.color.surface, R.color.surface_alt, R.color.text_primary,
            R.color.text_secondary, R.color.outline, R.color.outline_strong, R.color.brand,
            R.color.on_brand, R.color.brand_soft, R.color.on_brand_soft, R.color.winner,
            R.color.on_winner, R.color.on_winner_soft, R.color.attention, R.color.warning,
            R.color.on_warning, R.color.error, R.color.error_soft, R.color.on_error,
            R.color.success, R.color.success_soft, R.color.snackbar_action, R.color.fuel_ethanol,
            R.color.fuel_regular, R.color.fuel_premium, R.color.fuel_diesel, R.color.fuel_diesel_s10,
            R.color.on_fuel, R.color.scrim, R.color.text_highlight, R.color.chart_bar,
            R.color.expenses_split_outline,
            R.color.car_paint_white, R.color.car_paint_silver, R.color.car_paint_gray,
            R.color.car_paint_black, R.color.car_paint_red, R.color.car_paint_blue,
            R.color.car_paint_green, R.color.car_paint_brown, R.color.car_glass,
            R.color.car_glass_on_black, R.color.car_outline, R.color.car_outline_dark_theme,
            R.color.car_lower_band, R.color.car_door, R.color.car_headlight,
            R.color.car_tail_light, R.color.car_tire, R.color.car_hub,
            R.color.motorcycle_frame, R.color.motorcycle_metal, R.color.car_scene_sky,
            R.color.car_scene_road, R.color.car_scene_building, R.color.car_scene_window,
            R.color.car_scene_tree, R.color.car_scene_trunk, R.color.car_scene_shadow
        ).map { color ->
            val swatch = View(this)
            swatch.setBackgroundColor(getColor(color))
            swatch.layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, dimen(R.dimen.touch_target))
            cell(swatch, resources.getResourceEntryName(color))
        }
        addGrid(binding.catalogColors, swatches, COLOR_COLUMNS)
    }

    private fun addIcons() {
        val icons = listOf(
            R.drawable.ic_apps, R.drawable.ic_arrow_back, R.drawable.ic_bank,
            R.drawable.ic_calendar, R.drawable.ic_chart, R.drawable.ic_check,
            R.drawable.ic_chevron_down, R.drawable.ic_chevron_right,
            R.drawable.ic_close, R.drawable.ic_database, R.drawable.ic_detour,
            R.drawable.ic_drop, R.drawable.ic_edit, R.drawable.ic_export, R.drawable.ic_garage,
            R.drawable.ic_gauge, R.drawable.ic_help,
            R.drawable.ic_home, R.drawable.ic_image, R.drawable.ic_import, R.drawable.ic_info,
            R.drawable.ic_lock, R.drawable.ic_moon, R.drawable.ic_more_vert, R.drawable.ic_phone,
            R.drawable.ic_plus, R.drawable.ic_pump, R.drawable.ic_receipt, R.drawable.ic_refresh,
            R.drawable.ic_route, R.drawable.ic_search,
            R.drawable.ic_settings, R.drawable.ic_share,
            R.drawable.ic_sun, R.drawable.ic_tap,
            R.drawable.ic_timer, R.drawable.ic_trash, R.drawable.ic_warning
        ).map { icon ->
            cell(image(icon, dimen(R.dimen.ds_icon)), resources.getResourceEntryName(icon))
        }
        addGrid(binding.catalogIcons, icons, ICON_COLUMNS)
    }

    private fun addBrand() {
        val size = dimen(R.dimen.touch_target) * 2
        val monochrome = image(R.drawable.ic_launcher_monochrome, size)
        monochrome.setColorFilter(getColor(R.color.brand))
        val brand = listOf(
            cell(image(R.drawable.ic_brand_mark, size), getString(R.string.catalog_brand_mark)),
            cell(image(R.mipmap.ic_launcher, size), getString(R.string.catalog_launcher)),
            cell(monochrome, getString(R.string.catalog_monochrome))
        )
        addGrid(binding.catalogBrand, brand, brand.size)
    }

    private fun setUpButtons() {
        with(binding) {
            listOf(
                catalogBusyPrimary, catalogBusySecondary, catalogBusyOutline,
                catalogBusyText, catalogBusyDelete,
                catalogBusyDisabledPrimary, catalogBusyDisabledSecondary, catalogBusyDisabledOutline,
                catalogBusyDisabledText, catalogBusyDisabledDelete
            ).forEach(BusyButton::work)
            catalogBusyToggle.setOnClickListener {
                catalogBusyToggle.isBusy = true
                catalogBusyToggle.postDelayed({ catalogBusyToggle.isBusy = false }, BUSY_MILLIS)
            }
            catalogIconButtonDisabled.isEnabled = false
        }
    }

    /** @param restored os campos com id já voltam sozinhos ao recriar; preencher de novo apagaria. */
    private fun setUpFields(restored: Boolean) {
        with(binding) {
            catalogFieldDisabled.isEnabled = false
            catalogSegmentDisabled.isEnabled = false
            catalogSegmentIconsDisabled.isEnabled = false
            if (restored) return
            catalogFieldPrice.text = getString(R.string.catalog_value_price)
            catalogFieldConsumption.text = getString(R.string.catalog_value_consumption)
            catalogFieldError.text = getString(R.string.catalog_value_wrong)
            catalogFieldError.error = getString(R.string.catalog_field_error_message)
            catalogFieldDisabled.text = getString(R.string.catalog_value_price)
        }
    }

    private fun setUpRows() {
        with(binding) {
            // O toque só existe com ouvinte; sem ele as linhas de seta e valor não reagem.
            listOf(catalogRowArrow, catalogRowValue, catalogRowLongValue, catalogRowDisabled)
                .forEach { row -> row.setOnClickListener { AppSnackbar.show(root, row.title) } }
            catalogRowApp.setIcon(packageManager.getApplicationIcon(applicationInfo), tinted = false)
            catalogRowDisabled.isEnabled = false
            catalogRowDisabledSwitch.isEnabled = false
        }
    }

    private fun setUpFeedback() {
        with(binding) {
            catalogNotice.show(
                getString(R.string.catalog_notice_title),
                getString(R.string.catalog_notice_text),
                getString(R.string.catalog_notice_action)
            ) { AppSnackbar.show(root, getString(R.string.catalog_notice_action)) }
            catalogNoticeTextOnly.show(
                null,
                getString(R.string.catalog_notice_text_only),
                getString(R.string.catalog_retry)
            ) { AppSnackbar.show(root, getString(R.string.catalog_retry)) }
            catalogOpenSheet.setOnClickListener { CatalogSheet().show(supportFragmentManager, null) }
            catalogSnackbar.setOnClickListener {
                AppSnackbar.show(root, getString(R.string.catalog_snackbar))
            }
            catalogSnackbarAction.setOnClickListener {
                AppSnackbar.show(
                    root,
                    getString(R.string.catalog_snackbar_action_message),
                    getString(R.string.catalog_undo)
                ) { AppSnackbar.show(root, getString(R.string.catalog_undone)) }
            }
        }
    }

    private fun setUpSkeleton() {
        with(binding) {
            skeleton = SkeletonController(
                catalogSkeleton,
                catalogSkeletonContent,
                catalogSkeletonError,
                getString(R.string.catalog_skeleton_loading)
            )
            catalogSkeletonShort.setOnClickListener { load(SHORT_LOAD_MILLIS, skeleton::showContent) }
            catalogSkeletonLong.setOnClickListener { load(LONG_LOAD_MILLIS, skeleton::showContent) }
            catalogSkeletonFailure.setOnClickListener { load(FAILED_LOAD_MILLIS, skeleton::showError) }
            catalogSkeletonError.setOnActionClickListener { load(LONG_LOAD_MILLIS, skeleton::showContent) }
        }
    }

    private fun load(millis: Long, finish: () -> Unit) {
        finishLoading?.let { binding.root.removeCallbacks(it) }
        skeleton.showLoading()
        val next = Runnable { finish() }
        finishLoading = next
        binding.root.postDelayed(next, millis)
    }

    private fun addCars() {
        val cars = VehicleBody.entries.flatMap { body ->
            CarColor.entries.map { color ->
                val view = ImageView(this)
                view.setImageDrawable(VehicleDrawable(this, body, color))
                view.layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, dimen(R.dimen.touch_target) * 2)
                cell(view, vehicleDescription(this, body, color))
            }
        }
        addGrid(binding.catalogCars, cars, CAR_COLUMNS)
    }

    private fun addScenes() {
        listOf(
            VehicleBody.HATCH to CarColor.RED,
            VehicleBody.PICKUP to CarColor.BLACK,
            VehicleBody.STREET to CarColor.WHITE,
            VehicleBody.SCOOTER to CarColor.BLUE,
            VehicleBody.TRAIL to CarColor.RED
        ).forEach { (body, color) ->
            val view = View(this)
            view.background = VehicleSceneDrawable(this, body, color)
            view.contentDescription = vehicleDescription(this, body, color)
            val params = LinearLayout.LayoutParams(MATCH_PARENT, dimen(R.dimen.touch_target) * 3)
            params.topMargin = dimen(R.dimen.block_spacing)
            binding.catalogScene.addView(view, params)
        }
    }

    /** Miniaturas com o desenho e com foto e, embaixo, a imagem grande do cartão. */
    private fun addThumbnails() {
        val drawn = listOf(catalogCars.first(), gasolineOnly, diesel)
        val withPhoto = drawn.first().copy(name = getString(R.string.catalog_thumbnail_photo), photoPath = samplePhoto())
        val thumbnails = (drawn + withPhoto).map { vehicle ->
            val view = VehicleThumbnailView(this)
            view.layoutParams =
                LinearLayout.LayoutParams(dimen(R.dimen.garage_thumb_width), dimen(R.dimen.garage_thumb_height))
            view.show(vehicle)
            cell(view, vehicle.name)
        }
        addGrid(binding.catalogThumbnails, thumbnails, thumbnails.size)
        val cover = VehicleThumbnailView(this)
        cover.isCover = true
        cover.layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, dimen(R.dimen.garage_cover_height))
        cover.show(drawn.first())
        binding.catalogThumbnails.addView(cover)
    }

    /** O componente só abre foto de arquivo: a de exemplo é a cena, gravada no cache. */
    private fun samplePhoto(): String {
        val photo = File(cacheDir, "catalog_photo.png")
        val scene = VehicleSceneDrawable(this, VehicleBody.SUV, CarColor.GREEN)
        val bitmap = scene.toBitmap(dimen(R.dimen.garage_cover_height) * 2, dimen(R.dimen.garage_cover_height))
        photo.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return photo.path
    }

    private fun label(text: CharSequence) = TextView(this).apply {
        TextViewCompat.setTextAppearance(this, R.style.TextAppearance_TanqueCerto_Small)
        this.text = text
    }

    private fun image(drawable: Int, size: Int) = ImageView(this).apply {
        setImageDrawable(AppCompatResources.getDrawable(context, drawable))
        layoutParams = LinearLayout.LayoutParams(size, size)
    }

    /** Amostra com o nome embaixo. */
    private fun cell(sample: View, name: CharSequence) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        val padding = dimen(R.dimen.block_spacing) / 2
        setPadding(padding, padding, padding, padding)
        addView(sample)
        addView(label(name).apply { gravity = Gravity.CENTER })
    }

    private fun addGrid(container: LinearLayout, cells: List<View>, columns: Int) {
        cells.chunked(columns).forEach { line ->
            val row = LinearLayout(this)
            line.forEach { row.addView(it, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)) }
            // Completa a última linha para as colunas não mudarem de largura.
            repeat(columns - line.size) { row.addView(View(this), LinearLayout.LayoutParams(0, 0, 1f)) }
            container.addView(row, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }
    }

    private fun dimen(id: Int): Int = resources.getDimensionPixelSize(id)

    private companion object {
        const val COLOR_COLUMNS = 3
        const val ICON_COLUMNS = 3
        const val CAR_COLUMNS = 2
        const val BUSY_MILLIS = 3_000L
        const val SHORT_LOAD_MILLIS = 100L
        const val LONG_LOAD_MILLIS = 3_000L
        const val FAILED_LOAD_MILLIS = 1_500L
    }
}

private fun BusyButton.work() {
    isBusy = true
}
