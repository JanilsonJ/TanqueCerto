package com.tanquecerto.app.ui.trip

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import com.tanquecerto.app.R
import com.tanquecerto.app.data.LastReading
import com.tanquecerto.app.data.LastReadingStore
import com.tanquecerto.app.data.Subscription
import com.tanquecerto.app.data.VehicleStore
import com.tanquecerto.app.databinding.ActivityTripBinding
import com.tanquecerto.app.databinding.TripLineBinding
import com.tanquecerto.app.domain.Comparison
import com.tanquecerto.app.domain.CostSplit
import com.tanquecerto.app.domain.Fuel
import com.tanquecerto.app.domain.FuelComparator
import com.tanquecerto.app.domain.NumberInput
import com.tanquecerto.app.domain.TripCost
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.ui.common.AppSnackbar
import com.tanquecerto.app.ui.common.FieldView
import com.tanquecerto.app.ui.common.Formatters
import com.tanquecerto.app.ui.common.applySystemInsets
import com.tanquecerto.app.ui.home.ReadingOrigin
import com.tanquecerto.app.ui.home.SwitchCarSheet
import com.tanquecerto.app.ui.home.originText
import com.tanquecerto.app.ui.home.readingMoment
import com.tanquecerto.app.ui.settings.MonitoredApps
import java.time.ZoneId

/** Custo de uma viagem com o carro em uso e os preços da última leitura. Nada é guardado. */
class TripActivity : AppCompatActivity() {
    private lateinit var binding: ActivityTripBinding
    private val vehicles by lazy { VehicleStore.from(this) }
    private val reading: LastReading? by lazy { LastReadingStore.from(this).get() }
    private var subscription: Subscription? = null

    private var car: Vehicle? = null

    /** O que a pessoa escreveu de preço em cada combustível, para trocar e voltar sem perder. */
    private val prices = mutableMapOf<Fuel, String>()
    private var fuel = Fuel.REGULAR
    private var road = true

    // Evita que preencher o campo pelo código conte como digitação no meio de uma pintura.
    private var rendering = false

    /** O que está pintado, para o resumo dizer o mesmo que a tela. */
    private var shown: TripState? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ActivityTripBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setTitle(R.string.trip_title)
        binding.tripRoot.applySystemInsets(bottom = false, drawUnderBars = false)
        binding.tripScroll.applySystemInsets(top = false, horizontal = false)
        binding.tripHeader.setOnBackClickListener { finish() }

        car = vehicles.getSelectedVehicle()
        if (car == null) {
            finish()
            return
        }
        restore(savedInstanceState)
        setUpSelectors()
        binding.tripCar.setOnClickListener { SwitchCarSheet.show(supportFragmentManager) }
        binding.tripShareButton.setOnClickListener { share() }
        binding.tripCopyButton.setOnClickListener { copy() }
    }

    // Os campos só recebem o texto salvo depois do onCreate: só então se ouve a digitação.
    override fun onPostCreate(savedInstanceState: Bundle?) {
        super.onPostCreate(savedInstanceState)
        if (car == null) return
        if (savedInstanceState == null) binding.tripPrice.text = prices[fuel].orEmpty()
        fields().forEach { field -> field.editText.doAfterTextChanged { render() } }
        binding.tripRoundTrip.onCheckedChange = { render() }
        binding.tripDriverPays.onCheckedChange = { render() }
        render()
    }

    override fun onStart() {
        super.onStart()
        subscription = vehicles.observe(::onCarChanged)
        onCarChanged()
    }

    override fun onStop() {
        subscription?.cancel()
        subscription = null
        super.onStop()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        prices[fuel] = binding.tripPrice.text
        outState.putString(KEY_FUEL, fuel.name)
        outState.putBoolean(KEY_ROAD, road)
        outState.putBoolean(KEY_ROUND_TRIP, binding.tripRoundTrip.isChecked)
        outState.putBoolean(KEY_DRIVER_PAYS, binding.tripDriverPays.isChecked)
        Fuel.entries.forEach { outState.putString(KEY_PRICE + it.name, prices[it]) }
        super.onSaveInstanceState(outState)
    }

    private fun restore(state: Bundle?) {
        binding.tripDriverPays.isChecked = state?.getBoolean(KEY_DRIVER_PAYS) ?: true
        if (state == null) {
            reading?.prices?.byFuel?.forEach { (fuel, price) -> prices[fuel] = Formatters.priceValue(price) }
            fuel = bestFuel()
            return
        }
        fuel = Fuel.valueOf(state.getString(KEY_FUEL, Fuel.REGULAR.name))
        road = state.getBoolean(KEY_ROAD, true)
        binding.tripRoundTrip.isChecked = state.getBoolean(KEY_ROUND_TRIP)
        Fuel.entries.forEach { fuel -> state.getString(KEY_PRICE + fuel.name)?.let { prices[fuel] = it } }
    }

    /** O que o Início recomenda; sem recomendação, a primeira gasolina lida. */
    private fun bestFuel(): Fuel {
        val read = reading?.prices ?: return Fuel.REGULAR
        return when (val comparison = FuelComparator.compare(read, car)) {
            is Comparison.Winner -> comparison.ranking.first().fuel
            is Comparison.Tie -> comparison.ranking.first().fuel
            else -> listOf(Fuel.REGULAR, Fuel.PREMIUM, Fuel.ETHANOL).firstOrNull { read[it] != null }
                ?: Fuel.REGULAR
        }
    }

    private fun setUpSelectors() {
        binding.tripFuel.setOptions(
            listOf(
                getString(R.string.fuel_ethanol),
                getString(R.string.widget_fuel_regular),
                getString(R.string.widget_fuel_premium)
            )
        )
        binding.tripFuel.selectedIndex = fuel.ordinal
        binding.tripFuel.onSelectionChange = { index ->
            prices[fuel] = binding.tripPrice.text
            fuel = Fuel.entries[index]
            rendering = true
            binding.tripPrice.text = prices[fuel].orEmpty()
            binding.tripConsumption.text = ""
            rendering = false
            render()
        }
        binding.tripRoute.setOptions(
            listOf(getString(R.string.switch_car_road), getString(R.string.switch_car_city))
        )
        binding.tripRoute.selectedIndex = if (road) 0 else 1
        binding.tripRoute.onSelectionChange = { index ->
            road = index == 0
            rendering = true
            binding.tripConsumption.text = ""
            rendering = false
            render()
        }
    }

    private fun onCarChanged() {
        val selected = vehicles.getSelectedVehicle()
        if (selected == null) {
            finish()
            return
        }
        // O consumo digitado era do carro anterior.
        if (selected.id != car?.id) binding.tripConsumption.text = ""
        car = selected
        render()
    }

    private fun fields(): List<FieldView> = listOf(
        binding.tripDistance,
        binding.tripPrice,
        binding.tripConsumption,
        binding.tripToll,
        binding.tripParking,
        binding.tripPeople
    )

    private fun render() {
        val car = car ?: return
        if (rendering) return
        val input = TripInput(
            car = car,
            distance = binding.tripDistance.text,
            roundTrip = binding.tripRoundTrip.isChecked,
            fuel = fuel,
            price = binding.tripPrice.text,
            road = road,
            typedConsumption = binding.tripConsumption.text,
            toll = binding.tripToll.text,
            parking = binding.tripParking.text,
            people = binding.tripPeople.text,
            driverPays = binding.tripDriverPays.isChecked
        )
        val state = tripState(input)
        shown = state
        binding.tripCar.title = car.name
        renderPriceOrigin()
        renderConsumption(state.carKmPerLiter)
        renderErrors(state.invalid)
        renderResult(state.cost)
        renderSplit(state.split)
        renderCars(input, state.cost != null)
    }

    private fun renderConsumption(carKmPerLiter: Double?) {
        binding.tripConsumption.isVisible = carKmPerLiter == null
        binding.tripConsumptionUsed.text = carKmPerLiter
            ?.let { getString(R.string.trip_consumption_used, Formatters.consumption(it)) }
            ?: getString(R.string.trip_consumption_missing)
    }

    /** A procedência só aparece enquanto o campo mostra o preço lido. */
    private fun renderPriceOrigin() {
        val last = reading
        val read = last?.prices?.get(fuel)?.let(Formatters::priceValue)
        val showing = last != null && read == binding.tripPrice.text
        binding.tripPriceOrigin.isVisible = showing
        if (!showing || last == null) return
        binding.tripPriceOrigin.text = originText(
            ReadingOrigin(
                source = last.source,
                moment = readingMoment(last.readAtMillis, System.currentTimeMillis(), ZoneId.systemDefault()),
                appName = last.appPackage?.let { MonitoredApps.label(this, it) }
            )
        )
    }

    private fun renderErrors(invalid: Set<TripField>) {
        fun show(view: FieldView, field: TripField, message: () -> String) {
            view.error = if (field in invalid) message() else null
        }
        show(binding.tripDistance, TripField.DISTANCE) { getString(R.string.trip_distance_error) }
        show(binding.tripPrice, TripField.PRICE) { priceRangeError() }
        show(binding.tripConsumption, TripField.CONSUMPTION) { consumptionRangeError() }
        show(binding.tripToll, TripField.TOLL) { getString(R.string.trip_fee_error) }
        show(binding.tripParking, TripField.PARKING) { getString(R.string.trip_fee_error) }
        show(binding.tripPeople, TripField.PEOPLE) { peopleRangeError() }
    }

    private fun renderResult(cost: TripCost?) {
        binding.tripIncomplete.isVisible = cost == null
        binding.tripResult.isVisible = cost != null
        binding.tripShare.isVisible = cost != null
        if (cost == null) return
        binding.tripTotal.text = Formatters.cents(cost.totalCents)
        val lines = binding.tripLines
        lines.removeAllViews()
        costLines(cost).forEach { (label, value) -> addLine(lines, label, value) }
        binding.tripRefuels.text = refuelsText(cost)
    }

    private fun costLines(cost: TripCost): List<Pair<String, String>> = buildList {
        add(getString(R.string.trip_line_distance) to Formatters.distance(cost.totalKm))
        val fuelLabel = getString(R.string.trip_line_fuel, Formatters.liters(cost.liters))
        add(fuelLabel to Formatters.cents(cost.fuelCents))
        if (cost.tollCents > 0) add(getString(R.string.trip_line_toll) to Formatters.cents(cost.tollCents))
        if (cost.parkingCents > 0) {
            add(getString(R.string.trip_line_parking) to Formatters.cents(cost.parkingCents))
        }
    }

    private fun refuelsText(cost: TripCost): String = listOfNotNull(
        if (cost.refuels == 0) {
            getString(R.string.trip_refuels_none, cost.tankLiters)
        } else {
            resources.getQuantityString(R.plurals.trip_refuels, cost.refuels, cost.refuels, cost.tankLiters)
        },
        getString(R.string.trip_refuels_assumption),
        getString(R.string.trip_tank_default).takeIf { !cost.tankInformed }
    ).joinToString(" ")

    private fun renderSplit(split: CostSplit?) {
        binding.tripSplit.isVisible = split != null
        if (split != null) binding.tripSplit.text = splitText(split)
    }

    private fun splitText(split: CostSplit): String {
        fun group(payers: Int, cents: Long) =
            resources.getQuantityString(R.plurals.trip_payers, payers, payers, Formatters.cents(cents))
        val shares = if (split.higherPayers == 0) {
            group(split.payers, split.baseCents)
        } else {
            getString(
                R.string.trip_split_uneven,
                group(split.higherPayers, split.higherCents),
                group(split.basePayers, split.baseCents)
            )
        }
        return listOfNotNull(
            getString(R.string.trip_split_sentence, shares),
            getString(R.string.trip_driver_free).takeIf { !binding.tripDriverPays.isChecked }
        ).joinToString(" ")
    }

    /** Só com total na tela e mais de um carro na garagem. */
    private fun renderCars(input: TripInput, hasCost: Boolean) {
        val cars = if (hasCost) vehicles.getVehicles() else emptyList()
        binding.tripCars.isVisible = cars.size > 1
        if (cars.size <= 1) return
        val missing = getString(if (input.road) R.string.trip_car_no_road else R.string.trip_car_no_city)
        val lines = binding.tripCarLines
        lines.removeAllViews()
        carCosts(input, cars).forEach { (car, totalCents) ->
            val name = if (car.id == input.car.id) getString(R.string.trip_car_in_use, car.name) else car.name
            val total = totalCents?.let(Formatters::cents) ?: missing
            addLine(lines, name, total)
        }
    }

    /** O que se manda para quem vai dividir; nulo sem total na tela. */
    private fun summary(): String? {
        val state = shown ?: return null
        val cost = state.cost ?: return null
        val price = NumberInput.parsePrice(binding.tripPrice.text) ?: return null
        val fuelName = when (fuel) {
            Fuel.ETHANOL -> R.string.fuel_ethanol
            Fuel.REGULAR -> R.string.fuel_regular
            Fuel.PREMIUM -> R.string.fuel_premium
        }
        return buildList {
            add(getString(R.string.trip_summary_total, Formatters.cents(cost.totalCents)))
            costLines(cost).forEach { (label, value) ->
                add(getString(R.string.trip_summary_line, label, value))
            }
            add(getString(R.string.trip_summary_price, getString(fuelName), Formatters.price(price)))
            state.split?.let { add(splitText(it)) }
        }.joinToString("\n")
    }

    private fun share() {
        val text = summary() ?: return
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        startActivity(Intent.createChooser(send, getString(R.string.trip_share)))
    }

    private fun copy() {
        val text = summary() ?: return
        getSystemService(ClipboardManager::class.java)
            .setPrimaryClip(ClipData.newPlainText(getString(R.string.trip_title), text))
        // A partir do Android 13 o próprio sistema avisa que copiou.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            AppSnackbar.show(binding.tripRoot, getString(R.string.trip_copied))
        }
    }

    private fun addLine(parent: LinearLayout, label: String, value: String) {
        val line = TripLineBinding.inflate(layoutInflater, parent, true)
        line.lineLabel.text = label
        line.lineValue.text = value
    }

    private fun priceRangeError(): String = getString(
        R.string.error_price_range,
        Formatters.price(NumberInput.PRICE_RANGE.start),
        Formatters.price(NumberInput.PRICE_RANGE.endInclusive)
    )

    private fun peopleRangeError(): String = getString(
        R.string.trip_people_error,
        NumberInput.PEOPLE_RANGE.first,
        NumberInput.PEOPLE_RANGE.last
    )

    private fun consumptionRangeError(): String = getString(
        R.string.vehicle_error_consumption,
        NumberInput.CONSUMPTION_RANGE.start.toInt(),
        NumberInput.CONSUMPTION_RANGE.endInclusive.toInt()
    )

    companion object {
        private const val KEY_FUEL = "fuel"
        private const val KEY_ROAD = "road"
        private const val KEY_ROUND_TRIP = "round_trip"
        private const val KEY_DRIVER_PAYS = "driver_pays"
        private const val KEY_PRICE = "price_"

        fun intent(context: Context) = Intent(context, TripActivity::class.java)
    }
}
