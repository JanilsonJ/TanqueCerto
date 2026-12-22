package com.tanquecerto.app.ui.vehicle

import com.tanquecerto.app.data.catalog.CatalogEntry
import com.tanquecerto.app.data.catalog.Transmission
import com.tanquecerto.app.data.catalog.VersionDetails
import com.tanquecerto.app.data.catalog.brandKey
import com.tanquecerto.app.data.catalog.fullNameKey
import com.tanquecerto.app.data.catalog.nameKey
import com.tanquecerto.app.data.catalog.versionKey
import com.tanquecerto.app.domain.CarBody
import com.tanquecerto.app.domain.CarColor
import com.tanquecerto.app.domain.ConsumptionFill
import com.tanquecerto.app.domain.ConsumptionPair
import com.tanquecerto.app.domain.NumberInput
import com.tanquecerto.app.domain.SavedVersion
import com.tanquecerto.app.domain.TankInput
import com.tanquecerto.app.domain.UsageProfile
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.ui.common.Formatters
import java.io.Serializable

internal const val MAX_NAME_LENGTH = 30

enum class PhotoProblem {
    /** A imagem escolhida não abriu. */
    UNREADABLE,

    /** A cópia sumiu antes de o carro ser salvo. */
    LOST
}

/** Onde a lista do passo 1 estava, para voltar ao mesmo lugar. */
data class ListScroll(val input: SearchInput, val position: Int, val offset: Int) : Serializable

/** Tudo que a pessoa escolheu ou digitou no cadastro. É o que sobrevive à recriação da tela. */
data class VehicleDraft(
    /** Fixo desde a abertura: repetir um salvamento que falhou não duplica o carro. */
    val id: String,
    val editing: Boolean,
    val step: FormStep,
    /** Edição de um passo só, com "Salvar" e sem progresso; nulo percorre os três. */
    val only: FormStep? = null,
    val query: String = "",
    val browseBrand: String? = null,
    val browseModel: String? = null,
    val browseYear: String? = null,
    val filter: Transmission? = null,
    /** A versão da tabela a que os consumos se referem. */
    val entry: CatalogEntry? = null,
    /** A versão foi escolhida agora: marca, modelo e versão do carro passam a ser os dela. */
    val picked: Boolean = false,
    val manual: Boolean = false,
    val usage: UsageProfile? = null,
    val fill: ConsumptionFill? = null,
    val ethanol: String = "",
    val gasoline: String = "",
    /** Consumo de estrada digitado: opcional, só para quem não tem o da tabela. */
    val roadEthanol: String = "",
    val roadGasoline: String = "",
    val tank: String = "",
    val body: CarBody = CarBody.HATCH,
    val color: CarColor = CarColor.RED,
    val photoSelected: Boolean = false,
    val photoPath: String? = null,
    /** Endereço da foto que está sendo copiada. */
    val importing: String? = null,
    val photoProblem: PhotoProblem? = null,
    val name: String = "",
    val nameTouched: Boolean = false,
    /** "Salvar carro" foi tocado com a foto ainda sendo copiada. */
    val savePending: Boolean = false,
    val listScroll: ListScroll? = null
) : Serializable

/** Carro novo. Pedir o passo do consumo é informar à mão; voltar leva à busca. */
fun newDraft(id: String, step: FormStep? = null): VehicleDraft {
    val draft = VehicleDraft(id, editing = false, step = FormStep.MODEL)
    return if (step == FormStep.CONSUMPTION) draft.chooseManual(null) else draft
}

/** Abre com os dados do carro. [step] de consumo ou aparência edita só aquela parte. */
fun editDraft(car: Vehicle, step: FormStep?): VehicleDraft {
    val gasoline = car.gasolineKmPerLiter?.let(Formatters::consumption).orEmpty()
    val ethanol = car.ethanolKmPerLiter?.let(Formatters::consumption).orEmpty()
    return VehicleDraft(
        id = car.id,
        editing = true,
        step = step ?: FormStep.CONSUMPTION,
        only = step.takeIf { it != FormStep.MODEL },
        usage = car.usage,
        fill = fillOf(gasoline, ethanol, car.usage),
        ethanol = ethanol,
        gasoline = gasoline,
        // O da tabela não entra nos campos: passaria por digitado.
        roadEthanol = car.road.takeIf { car.city == null }?.ethanolKmPerLiter?.let(Formatters::consumption).orEmpty(),
        roadGasoline = car.road.takeIf { car.city == null }?.gasolineKmPerLiter?.let(Formatters::consumption).orEmpty(),
        tank = car.tankLiters?.toString().orEmpty(),
        body = car.body,
        color = car.color,
        photoSelected = car.photoPath != null,
        photoPath = car.photoPath,
        name = car.name,
        nameTouched = true
    )
}

private fun fillOf(gasoline: String, ethanol: String, usage: UsageProfile?): ConsumptionFill? {
    val gasolineValue = NumberInput.parseConsumption(gasoline) ?: return null
    val ethanolValue = NumberInput.parseConsumption(ethanol) ?: return null
    return ConsumptionFill(gasolineValue, ethanolValue, usage)
}

/** "Onix 1.0". */
fun suggestedName(entry: CatalogEntry): String {
    val engine = VersionDetails.parse(entry.version).engineLiters
    return listOfNotNull(entry.model, engine?.toString()).joinToString(" ").take(MAX_NAME_LENGTH)
}

fun VehicleDraft.pickEntry(chosen: CatalogEntry): VehicleDraft {
    // Tocar de novo na mesma versão não desfaz o que a pessoa corrigiu.
    if (picked && chosen == entry) return copy(step = FormStep.CONSUMPTION)
    return copy(
        step = FormStep.CONSUMPTION,
        entry = chosen,
        picked = true,
        manual = false,
        name = if (nameTouched) name else suggestedName(chosen)
    ).applyUsage(usage ?: UsageProfile.CITY)
}

/** "Não achei, informar à mão". O que a pessoa digitou fica; o que veio da versão escolhida sai. */
fun VehicleDraft.chooseManual(original: Vehicle?): VehicleDraft {
    val manualDraft = copy(step = FormStep.CONSUMPTION, manual = true, entry = null, picked = false)
    if (!picked) return if (editing) manualDraft else manualDraft.copy(usage = null)
    val untouched = matchesFill()
    val before = original?.let { editDraft(it, null) }
    return manualDraft.copy(
        usage = before?.usage,
        fill = before?.fill,
        ethanol = if (untouched) before?.ethanol.orEmpty() else ethanol,
        gasoline = if (untouched) before?.gasoline.orEmpty() else gasoline,
        name = if (nameTouched) name else ""
    )
}

private fun VehicleDraft.matchesFill(): Boolean =
    fill != null &&
        NumberInput.parseConsumption(gasoline) == fill.gasolineKmPerLiter &&
        NumberInput.parseConsumption(ethanol) == fill.ethanolKmPerLiter

/**
 * Verdadeiro quando trocar o tipo de uso para [chosen] apagaria um consumo que o app não escreveu:
 * é preciso perguntar antes.
 */
fun VehicleDraft.wouldOverwrite(chosen: UsageProfile): Boolean {
    val values = entry?.consumption(chosen) ?: return false
    if (ethanol.isBlank() && gasoline.isBlank()) return false
    if (fill?.usage != null && matchesFill()) return false
    return NumberInput.parseConsumption(ethanol) != rounded(values.ethanolKmPerLiter) ||
        NumberInput.parseConsumption(gasoline) != rounded(values.gasolineKmPerLiter)
}

private fun rounded(kmPerLiter: Double): Double? = NumberInput.parseConsumption(Formatters.consumption(kmPerLiter))

/** Escreve os consumos da tabela para o tipo de uso. */
fun VehicleDraft.applyUsage(chosen: UsageProfile): VehicleDraft {
    val values = entry?.consumption(chosen) ?: return this
    val gasolineText = Formatters.consumption(values.gasolineKmPerLiter)
    val ethanolText = Formatters.consumption(values.ethanolKmPerLiter)
    return copy(
        usage = chosen,
        gasoline = gasolineText,
        ethanol = ethanolText,
        fill = fillOf(gasolineText, ethanolText, chosen)
    )
}

/** Ninguém escreveu nestes consumos desde que o carro foi aberto, e não se sabe de onde vieram. */
val VehicleDraft.overwritesUntouchedValues: Boolean
    get() = fill?.usage == null && matchesFill()

/** O consumo é de quem digitou, sem tabela: carro informado à mão, agora ou quando foi salvo. */
fun VehicleDraft.isTyped(original: Vehicle?): Boolean =
    manual || (!picked && original != null && SavedVersion.parse(original.version) == null)

/**
 * A versão da tabela de um carro já salvo, para oferecer a troca do tipo de uso. `null` quando não
 * dá para saber qual é: carro digitado à mão ou candidatas com consumos diferentes entre si.
 */
fun findEntry(entries: List<CatalogEntry>, car: Vehicle): CatalogEntry? {
    val saved = SavedVersion.parse(car.version) ?: return null
    val edition = entries.filter { it.year == saved.year && brandKey(it.brand) == brandKey(car.brand) }
    return sameName(edition, car, saved.name) ?: renamed(edition, car, saved.name)
}

/** Mesmo modelo e versão. Sendo uma só, vale mesmo com o consumo diferente: a pessoa o corrigiu. */
private fun sameName(edition: List<CatalogEntry>, car: Vehicle, version: String): CatalogEntry? {
    val sameModel = edition.filter { nameKey(it.model) == nameKey(car.model) }
    // A grafia exata vale mais; a tolerante cobre o que a tabela antiga escrevia diferente.
    val namesakes = sameModel.filter { it.version.equals(version, true) }
        .ifEmpty { sameModel.filter { versionKey(it.version) == versionKey(version) } }
    val matching = namesakes.filter { it.hasConsumptionOf(car) }
    return if (matching.isEmpty()) namesakes.singleOrNull() else matching.sameTable()
}

/**
 * O texto passou de um campo para o outro: a marca de ano saiu do modelo, ou a versão estava no
 * lugar dele. Só vale se o consumo do carro também for o da tabela.
 */
private fun renamed(edition: List<CatalogEntry>, car: Vehicle, version: String): CatalogEntry? {
    val wanted = fullNameKey(car.model + " " + version)
    return edition.filter { fullNameKey(it.model + " " + it.version) == wanted }
        .ifEmpty { edition.filter { fullNameKey(it.version) == wanted } }
        .filter { it.hasConsumptionOf(car) }
        .sameTable()
}

private fun CatalogEntry.hasConsumptionOf(car: Vehicle): Boolean {
    val usages = car.usage?.let(::listOf) ?: UsageProfile.entries
    return usages.any {
        val values = consumption(it)
        rounded(values.ethanolKmPerLiter) == car.ethanolKmPerLiter?.let(::rounded) &&
            rounded(values.gasolineKmPerLiter) == car.gasolineKmPerLiter?.let(::rounded)
    }
}

/** Qualquer uma serve se todas têm os mesmos consumos; senão não há como escolher. */
private fun List<CatalogEntry>.sameTable(): CatalogEntry? =
    firstOrNull()?.takeIf { distinctBy { entry -> UsageProfile.entries.map(entry::consumption) }.size == 1 }

enum class FieldIssue { MISSING, OUT_OF_RANGE }

fun consumptionIssue(text: String): FieldIssue? = when {
    text.isBlank() -> FieldIssue.MISSING
    NumberInput.parseConsumption(text) == null -> FieldIssue.OUT_OF_RANGE
    else -> null
}

fun tankIssue(text: String): FieldIssue? =
    if (NumberInput.parseTank(text) == TankInput.Invalid) FieldIssue.OUT_OF_RANGE else null

fun nameIssue(text: String): FieldIssue? = if (text.isBlank()) FieldIssue.MISSING else null

/**
 * O carro a gravar. Sobre um carro já salvo, só muda o que os passos visitados mostram, e o número
 * que continua escrito como estava volta exatamente como foi salvo, sem arredondar.
 *
 * @param photo caminho definitivo da foto escolhida, ou `null` para o desenho.
 */
fun VehicleDraft.toVehicle(original: Vehicle?, photo: String?): Vehicle {
    val base = original ?: Vehicle(id, name.trim(), null, null)
    return when (only) {
        FormStep.CONSUMPTION -> withConsumption(base, original)
        FormStep.APPEARANCE -> withAppearance(base, original, photo)
        FormStep.MODEL, null -> withIdentity(withAppearance(withConsumption(base, original), original, photo))
    }
}

private fun VehicleDraft.withIdentity(car: Vehicle): Vehicle {
    val chosen = entry
    if (!picked || chosen == null) return car
    return car.copy(
        brand = chosen.brand,
        model = chosen.model,
        version = SavedVersion(chosen.version, chosen.year).stored()
    )
}

private fun VehicleDraft.withAppearance(car: Vehicle, original: Vehicle?, photo: String?): Vehicle = car.copy(
    name = if (original != null && name == original.name) original.name else name.trim(),
    body = body,
    color = color,
    photoPath = photo
)

/** O tipo de uso que o salvamento vai gravar: `null` quando o consumo é de quem digitou. */
private fun VehicleDraft.resultingUsage(original: Vehicle?): UsageProfile? {
    val typedGasoline = NumberInput.parseConsumption(gasoline)
    val typedEthanol = NumberInput.parseConsumption(ethanol)
    return when {
        fill != null && typedGasoline != null && typedEthanol != null -> fill.usageFor(typedGasoline, typedEthanol)
        original != null && gasoline == original.gasolineKmPerLiter?.let(Formatters::consumption).orEmpty() &&
            ethanol == original.ethanolKmPerLiter?.let(Formatters::consumption).orEmpty() -> original.usage
        else -> null
    }
}

/** Os dois pares virão da tabela, pela versão conhecida agora ou já gravados no carro. */
private fun VehicleDraft.hasTableRoutes(original: Vehicle?): Boolean =
    resultingUsage(original) != null && (entry != null || original?.city != null)

/** O campo de estrada só aparece quando a tabela não responde e o consumo salvo não é o de estrada. */
fun VehicleDraft.asksRoad(original: Vehicle?): Boolean =
    !hasTableRoutes(original) && resultingUsage(original) != UsageProfile.ROAD

/** Os dois vazios valem; preenchido um, o outro passa a ser obrigatório. */
fun VehicleDraft.roadIssue(text: String): FieldIssue? =
    if (roadEthanol.isBlank() && roadGasoline.isBlank()) null else consumptionIssue(text)

private fun VehicleDraft.routes(original: Vehicle?): Pair<ConsumptionPair?, ConsumptionPair?> {
    if (hasTableRoutes(original)) {
        val chosen = entry ?: return original?.city to original?.road
        fun pair(usage: UsageProfile) = chosen.consumption(usage).let {
            ConsumptionPair(it.ethanolKmPerLiter, it.gasolineKmPerLiter)
        }
        return pair(UsageProfile.CITY) to pair(UsageProfile.ROAD)
    }
    if (!asksRoad(original)) return null to null
    val saved = original?.road.takeIf { original?.city == null }
    fun value(text: String, before: Double?): Double? =
        if (before != null && text == Formatters.consumption(before)) before else NumberInput.parseConsumption(text)
    val ethanolValue = value(roadEthanol, saved?.ethanolKmPerLiter)
    val gasolineValue = value(roadGasoline, saved?.gasolineKmPerLiter)
    if (ethanolValue == null || gasolineValue == null) return null to null
    return null to ConsumptionPair(ethanolValue, gasolineValue)
}

private fun VehicleDraft.withConsumption(car: Vehicle, original: Vehicle?): Vehicle {
    fun consumption(text: String, saved: Double?): Double? =
        if (saved != null && text == Formatters.consumption(saved)) {
            saved
        } else {
            requireNotNull(NumberInput.parseConsumption(text)) { "Consumo não validado" }
        }

    val gasolineValue = consumption(gasoline, original?.gasolineKmPerLiter)
    val ethanolValue = consumption(ethanol, original?.ethanolKmPerLiter)
    val (city, road) = routes(original)
    return car.copy(
        city = city,
        road = road,
        gasolineKmPerLiter = gasolineValue,
        ethanolKmPerLiter = ethanolValue,
        tankLiters = if (original != null && tank == original.tankLiters?.toString().orEmpty()) {
            original.tankLiters
        } else {
            (NumberInput.parseTank(tank) as? TankInput.Liters)?.value
        },
        usage = resultingUsage(original)
    )
}

/** O que seria perdido ao sair. Navegar e buscar não contam. */
private fun VehicleDraft.content() = listOf(
    ethanol, gasoline, roadEthanol, roadGasoline, tank, name, body, color, usage, picked, entry.takeIf { picked },
    // Só olhar a aba da foto, sem escolher nada, não muda o carro.
    photoPath.takeIf { photoSelected }, importing
)

/** Há algo que a pessoa escolheu ou digitou e ainda não salvou. */
fun VehicleDraft.hasChanges(original: Vehicle?): Boolean {
    val start = original?.let { editDraft(it, only) } ?: newDraft(id)
    return content() != start.content()
}

/** Um nível acima: na busca, depois no passo anterior. `null` quando é hora de sair da tela. */
fun VehicleDraft.back(): VehicleDraft? {
    if (only != null) return null
    return when (step) {
        FormStep.APPEARANCE -> copy(step = FormStep.CONSUMPTION, savePending = false)
        FormStep.CONSUMPTION -> copy(step = FormStep.MODEL)
        FormStep.MODEL -> when {
            // Lista aberta a partir da busca: volta aos resultados.
            query.isNotBlank() && browseBrand != null -> copy(browseBrand = null, browseModel = null, browseYear = null)
            browseYear != null -> copy(browseYear = null)
            browseModel != null -> copy(browseModel = null)
            browseBrand != null -> copy(browseBrand = null)
            query.isNotEmpty() -> copy(query = "")
            else -> null
        }
    }
}
