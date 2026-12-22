package com.tanquecerto.app.ui.garage

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ScrollView
import androidx.core.view.isVisible
import com.tanquecerto.app.R
import com.tanquecerto.app.VehicleFormActivity
import com.tanquecerto.app.data.Subscription
import com.tanquecerto.app.data.VehicleStore
import com.tanquecerto.app.databinding.FragmentGarageBinding
import com.tanquecerto.app.databinding.ItemGarageVehicleBinding
import com.tanquecerto.app.domain.FuelComparator
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.ui.common.AppSnackbar
import com.tanquecerto.app.ui.common.Formatters
import com.tanquecerto.app.ui.settings.LegacyTabFragment

/** Garagem provisória: a lista de carros da tela inicial antiga. */
class GarageFragment : LegacyTabFragment() {
    private var binding: FragmentGarageBinding? = null
    override val scroll: ScrollView? get() = binding?.garageScroll

    private val store by lazy { VehicleStore.from(requireContext()) }
    private var subscription: Subscription? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        childFragmentManager.setFragmentResultListener(VehicleOptionsDialog.RESULT_DELETE_FAILED, this) { _, _ ->
            val view = view ?: return@setFragmentResultListener
            AppSnackbar.show(
                view,
                getString(R.string.vehicle_delete_failed),
                requireActivity().findViewById(R.id.tabBar)
            )
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        FragmentGarageBinding.inflate(inflater, container, false).also { binding = it }.root

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val views = requireNotNull(binding)
        setUpScreen(view, views.screenTitle)
        views.manageCarsButton.setOnClickListener { openForm() }
        views.addVehicleBottomButton.setOnClickListener { openForm() }
        views.firstVehicleButton.setOnClickListener { openForm() }
        render()
    }

    override fun onStart() {
        super.onStart()
        subscription = store.observe(::render)
        render()
    }

    override fun onStop() {
        subscription?.cancel()
        subscription = null
        super.onStop()
    }

    override fun onDestroyView() {
        binding = null
        super.onDestroyView()
    }

    private fun openForm() = startActivity(Intent(requireContext(), VehicleFormActivity::class.java))

    private fun render() {
        val views = binding ?: return
        val cars = store.getVehicles()
        val active = store.getSelectedVehicle()
        views.firstVehicleButton.isVisible = cars.isEmpty()
        views.addVehicleBottomButton.isVisible = cars.isNotEmpty()
        views.activeWidgetBadge.isVisible = active != null
        views.vehicleImage.isVisible = active != null
        views.cutoffBadge.isVisible = active != null
        views.inmetroReference.isVisible = active != null
        views.vehiclesSectionTitle.text = if (cars.isEmpty()) {
            getString(R.string.garage_list_title)
        } else {
            getString(R.string.garage_list_title_count, cars.size)
        }
        if (active == null) {
            views.vehicleTitle.setText(R.string.garage_empty_title)
            views.vehicleSubtitle.setText(R.string.garage_empty_subtitle)
        } else {
            renderActive(views, active)
        }

        views.garageList.removeAllViews()
        cars.forEach { addCar(views, it, it.id == active?.id) }
    }

    private fun renderActive(views: FragmentGarageBinding, car: Vehicle) {
        views.vehicleImage.show(car)
        views.vehicleTitle.text = car.name
        views.vehicleSubtitle.text = listOf(car.brand, car.model, car.version)
            .filter(String::isNotBlank)
            .distinct()
            .joinToString(" • ")
            .ifBlank { consumptionSummary(car) }
        views.cutoffBadge.text = FuelComparator.ethanolCutoff(car)
            ?.let { getString(R.string.main_cutoff, Formatters.cutoff(it)) }
            ?: getString(R.string.main_cutoff_unknown)
        views.inmetroReference.text = getString(R.string.main_consumption_average, consumptionSummary(car))
    }

    private fun addCar(views: FragmentGarageBinding, car: Vehicle, inUse: Boolean) {
        val item = ItemGarageVehicleBinding.inflate(
            LayoutInflater.from(views.root.context), views.garageList, false
        )
        item.root.setBackgroundResource(
            if (inUse) R.drawable.bg_vehicle_item_selected else R.drawable.bg_vehicle_item
        )
        item.itemCarThumb.show(car)
        item.itemCarName.text = car.name
        val cutoff = FuelComparator.ethanolCutoff(car)?.let { "(${Formatters.cutoff(it)})" }
        val gasoline = car.gasolineKmPerLiter?.let(::gasolineConsumption)
        item.itemCarMeta.text = listOfNotNull(cutoff, gasoline).joinToString(" • ")
            .ifBlank { consumptionSummary(car) }
        item.itemActiveCheck.isVisible = inUse
        item.root.setOnClickListener { if (!inUse) store.select(car.id) }
        item.itemMoreButton.setOnClickListener { VehicleOptionsDialog.show(childFragmentManager, car.id) }
        views.garageList.addView(item.root)
    }

    private fun gasolineConsumption(kmPerLiter: Double): String =
        getString(R.string.consumption_gasoline_short, Formatters.consumption(kmPerLiter))

    private fun consumptionSummary(car: Vehicle): String = listOfNotNull(
        car.gasolineKmPerLiter?.let(::gasolineConsumption),
        car.ethanolKmPerLiter?.let { getString(R.string.consumption_ethanol_short, Formatters.consumption(it)) }
    ).joinToString(" • ").ifEmpty { getString(R.string.consumption_missing) }
}
