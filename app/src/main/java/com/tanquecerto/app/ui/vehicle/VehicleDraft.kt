package com.tanquecerto.app.ui.vehicle

import com.tanquecerto.app.data.catalog.CatalogEntry
import com.tanquecerto.app.data.catalog.Transmission
import com.tanquecerto.app.data.catalog.VersionDetails
import com.tanquecerto.app.data.catalog.brandKey
import com.tanquecerto.app.data.catalog.fullNameKey
import com.tanquecerto.app.data.catalog.nameKey
import com.tanquecerto.app.data.catalog.versionKey
import com.tanquecerto.app.domain.CarColor
import com.tanquecerto.app.domain.Consumption
import com.tanquecerto.app.domain.ConsumptionFill
import com.tanquecerto.app.domain.EngineType
import com.tanquecerto.app.domain.FuelType
import com.tanquecerto.app.domain.NumberInput
import com.tanquecerto.app.domain.SavedVersion
import com.tanquecerto.app.domain.TankInput
import com.tanquecerto.app.domain.UsageProfile
import com.tanquecerto.app.domain.Vehicle
import com.tanquecerto.app.domain.VehicleBody
import com.tanquecerto.app.domain.VehicleKind
import com.tanquecerto.app.domain.history.GasolineReminder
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

/**
 * Tudo que a pessoa escolheu ou digitou no cadastro. É o que sobrevive à recriação da tela.
 *
 * O Android pode devolver um rascunho gravado pela versão anterior do app. Por isso a identidade da
 * classe é fixa e um campo novo precisa valer com o que a leitura põe no lugar do que falta: `false`,
 * `0` ou `null`, nunca o padrão escrito aqui.
 */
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
    val engine: EngineType = EngineType.FLEX,
    /** O texto de cada campo de consumo; campo vazio fica de fora. */
    val consumption: Map<FuelType, String> = emptyMap(),
    /** Consumo de estrada digitado: opcional, só para quem não tem o da tabela. */
    val roadConsumption: Map<FuelType, String> = emptyMap(),
    val tank: String = "",
    /** Lembrar do tanque de gasolina que alguns manuais pedem. Só vale em flex. */
    val remindsGasoline: Boolean = false,
    /** O intervalo digitado; `null` enquanto for o sugerido. */
    val reminderText: String? = null,
    val body: VehicleBody = VehicleBody.HATCH,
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
) : Serializable {
    private companion object {
        const val serialVersionUID = 4356398723254536366L
    }
}

/** O que está no campo do intervalo do lembrete. */
val VehicleDraft.reminderInterval: String
    get() = reminderText ?: GasolineReminder.DEFAULT_INTERVAL_KM.toString()

/** Carro novo. Pedir o passo do consumo é informar à mão; voltar leva à busca. */
fun newDraft(id: String, step: FormStep? = null): VehicleDraft {
    val draft = VehicleDraft(id, editing = false, step = FormStep.MODEL)
    return if (step == FormStep.CONSUMPTION) draft.chooseManual(null) else draft
}

/** Abre com os dados do carro. [step] de consumo ou aparência edita só aquela parte. */
fun editDraft(car: Vehicle, step: FormStep?): VehicleDraft {
    val consumption = textsOf(car.consumption, car.engine)
    return VehicleDraft(
        id = car.id,
        editing = true,
        step = step ?: FormStep.CONSUMPTION,
        only = step.takeIf { it != FormStep.MODEL },
        usage = car.usage,
        fill = parse(consumption, car.engine, car.kind)?.let { ConsumptionFill(it, car.usage) },
        engine = car.engine,
        consumption = consumption,
        // O da tabela não entra nos campos: passaria por digitado.
        roadConsumption = textsOf(car.road.takeIf { car.city == null }, car.engine),
        tank = car.tankLiters?.toString().orEmpty(),
        remindsGasoline = car.gasolineReminderKm != null,
        reminderText = car.gasolineReminderKm?.toString(),
        body = car.body,
        color = car.color,
        photoSelected = car.photoPath != null,
        photoPath = car.photoPath,
        name = car.name,
        nameTouched = true
    )
}

private fun textsOf(consumption: Consumption?, engine: EngineType): Map<FuelType, String> =
    engine.fuelTypes.mapNotNull { type -> consumption?.get(type)?.let { type to Formatters.consumption(it) } }.toMap()

/** `null` enquanto faltar, ou não servir, o consumo de algum combustível do motor. */
private fun parse(texts: Map<FuelType, String>, engine: EngineType, kind: VehicleKind): Consumption? = Consumption(
    engine.fuelTypes.associateWith { NumberInput.parseConsumption(texts[it].orEmpty(), kind) ?: return null }
)

/** O consumo que está nos campos; `null` enquanto estiver incompleto. */
val VehicleDraft.typedConsumption: Consumption? get() = parse(consumption, engine, body.kind)

fun VehicleDraft.withConsumption(type: FuelType, text: String): VehicleDraft =
    copy(consumption = consumption.with(type, text))

fun VehicleDraft.withRoadConsumption(type: FuelType, text: String): VehicleDraft =
    copy(roadConsumption = roadConsumption.with(type, text))

private fun Map<FuelType, String>.with(type: FuelType, text: String): Map<FuelType, String> =
    if (text.isEmpty()) this - type else this + (type to text)

/** O tipo só se escolhe em um cadastro novo: ao informar à mão ou antes da busca. */
val VehicleDraft.choosesKind: Boolean get() = !editing && (manual || step == FormStep.MODEL)

/**
 * Passa para carro ou moto. O que foi digitado continua nos campos; uma versão da tabela não serve
 * para o outro tipo e sai, com os valores que vieram dela.
 */
fun VehicleDraft.withKind(kind: VehicleKind): VehicleDraft {
    if (kind == body.kind) return this
    val base = if (picked) chooseManual(null).copy(step = step, manual = manual) else this
    return base.copy(
        body = kind.defaultBody,
        engine = if (engine in kind.engines) engine else kind.engines.first()
    )
}

/**
 * Há consumo digitado de um combustível que o motor escolhido não usa. Ele continua no rascunho, para
 * quem voltar atrás, mas não é gravado.
 */
val VehicleDraft.leavesConsumptionOut: Boolean
    get() = (consumption.keys + roadConsumption.keys).any { it !in engine.fuelTypes }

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
        // A tabela só tem carros flex.
        engine = EngineType.FLEX,
        body = if (body.kind == VehicleKind.CAR) body else VehicleKind.CAR.defaultBody,
        name = if (nameTouched) name else suggestedName(chosen)
    ).applyUsage(usage ?: UsageProfile.CITY)
}

/** "Não achei, informar à mão". O que a pessoa digitou fica; o que veio da versão escolhida sai. */
fun VehicleDraft.chooseManual(original: Vehicle?): VehicleDraft {
    val manualDraft = copy(step = FormStep.CONSUMPTION, manual = true, entry = null, picked = false)
    if (!picked) return if (editing) manualDraft else manualDraft.copy(usage = null)
    val untouched = matchesFill()
    val before = original?.let { editDraft(it, null) }
    val sameEngine = before == null || before.engine == engine
    return manualDraft.copy(
        usage = before?.usage,
        fill = before?.fill,
        engine = before?.engine ?: engine,
        body = if (before == null || before.body.kind == body.kind) body else before.body,
        consumption = if (untouched || !sameEngine) before?.consumption.orEmpty() else consumption,
        name = if (nameTouched) name else ""
    )
}

private fun VehicleDraft.matchesFill(): Boolean = fill != null && typedConsumption == fill.consumption

/**
 * Verdadeiro quando trocar o tipo de uso para [chosen] apagaria um consumo que o app não escreveu:
 * é preciso perguntar antes.
 */
fun VehicleDraft.wouldOverwrite(chosen: UsageProfile): Boolean {
    val values = entry?.consumption(chosen) ?: return false
    if (consumption.values.all(String::isBlank)) return false
    if (fill?.usage != null && matchesFill()) return false
    return typedConsumption != rounded(values)
}

/** Como o consumo fica depois de passar pelos campos. As versões da tabela são de carros flex. */
private fun rounded(consumption: Consumption): Consumption? =
    parse(textsOf(consumption, EngineType.FLEX), EngineType.FLEX, VehicleKind.CAR)

/** Escreve os consumos da tabela para o tipo de uso. */
fun VehicleDraft.applyUsage(chosen: UsageProfile): VehicleDraft {
    val values = entry?.consumption(chosen) ?: return this
    return copy(
        usage = chosen,
        consumption = textsOf(values, engine),
        fill = rounded(values)?.let { ConsumptionFill(it, chosen) }
    )
}

/** Ninguém escreveu nestes consumos desde que o carro foi aberto, e não se sabe de onde vieram. */
val VehicleDraft.overwritesUntouchedValues: Boolean
    get() = fill?.usage == null && matchesFill()

/**
 * O consumo é de quem digitou, sem tabela: informado à mão, agora ou quando foi salvo. Um motor que
 * não é flex também só pode ter sido informado à mão, mesmo que a versão tenha vindo da tabela.
 */
fun VehicleDraft.isTyped(original: Vehicle?): Boolean = when {
    manual -> true
    picked || original == null -> false
    else -> original.engine != EngineType.FLEX || SavedVersion.parse(original.version) == null
}

/**
 * A versão da tabela de um carro já salvo, para oferecer a troca do tipo de uso. `null` quando não
 * dá para saber qual é: carro digitado à mão ou candidatas com consumos diferentes entre si.
 */
fun findEntry(entries: List<CatalogEntry>, car: Vehicle): CatalogEntry? {
    if (car.engine != EngineType.FLEX) return null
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
    val saved = rounded(car.consumption) ?: return false
    return usages.any { rounded(consumption(it)) == saved }
}

/** Qualquer uma serve se todas têm os mesmos consumos; senão não há como escolher. */
private fun List<CatalogEntry>.sameTable(): CatalogEntry? =
    firstOrNull()?.takeIf { distinctBy { entry -> UsageProfile.entries.map(entry::consumption) }.size == 1 }

enum class FieldIssue { MISSING, OUT_OF_RANGE }

fun consumptionIssue(text: String, kind: VehicleKind): FieldIssue? = when {
    text.isBlank() -> FieldIssue.MISSING
    NumberInput.parseConsumption(text, kind) == null -> FieldIssue.OUT_OF_RANGE
    else -> null
}

fun tankIssue(text: String, kind: VehicleKind): FieldIssue? =
    if (NumberInput.parseTank(text, kind) == TankInput.Invalid) FieldIssue.OUT_OF_RANGE else null

fun reminderIssue(text: String): FieldIssue? = when {
    text.isBlank() -> FieldIssue.MISSING
    NumberInput.parseReminderInterval(text) == null -> FieldIssue.OUT_OF_RANGE
    else -> null
}

fun nameIssue(text: String): FieldIssue? = if (text.isBlank()) FieldIssue.MISSING else null

/**
 * O carro a gravar. Sobre um carro já salvo, só muda o que os passos visitados mostram, e o número
 * que continua escrito como estava volta exatamente como foi salvo, sem arredondar.
 *
 * @param photo caminho definitivo da foto escolhida, ou `null` para o desenho.
 */
fun VehicleDraft.toVehicle(original: Vehicle?, photo: String?): Vehicle {
    val base = original ?: Vehicle(id, name.trim(), engine, Consumption())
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
    val typed = typedConsumption
    return when {
        fill != null && typed != null -> fill.usageFor(typed)
        original != null && keepsConsumption(original) -> original.usage
        else -> null
    }
}

/** Os campos ainda dizem o que estava salvo, mesmo que escrito de outro jeito ("12" e "12,0"). */
private fun VehicleDraft.keepsConsumption(original: Vehicle): Boolean {
    if (engine != original.engine) return false
    val saved = textsOf(original.consumption, original.engine)
    return consumption == saved || typedConsumption.let { it != null && it == parse(saved, engine, body.kind) }
}

/** De onde sai o consumo separado de cidade e estrada. */
private enum class RouteSource { SAVED, TABLE, TYPED }

private fun VehicleDraft.routeSource(original: Vehicle?): RouteSource {
    val usage = resultingUsage(original)
    // Quem usa um consumo medido não tem tipo de uso, mas cidade e estrada continuam sendo da tabela:
    // o que decide é ninguém ter mexido no consumo.
    val keepsSaved = !picked && original?.city != null && usage == original.usage && keepsConsumption(original)
    return when {
        keepsSaved -> RouteSource.SAVED
        usage != null && entry != null -> RouteSource.TABLE
        else -> RouteSource.TYPED
    }
}

/** O campo de estrada só aparece quando a tabela não responde e o consumo salvo não é o de estrada. */
fun VehicleDraft.asksRoad(original: Vehicle?): Boolean =
    routeSource(original) == RouteSource.TYPED && resultingUsage(original) != UsageProfile.ROAD

/** Todos vazios valem; preenchido um, os outros do motor passam a ser obrigatórios. */
fun VehicleDraft.roadIssue(text: String): FieldIssue? =
    if (engine.fuelTypes.all { roadConsumption[it].isNullOrBlank() }) null else consumptionIssue(text, body.kind)

/** Cidade e estrada a gravar. */
private fun VehicleDraft.routes(original: Vehicle?): Pair<Consumption?, Consumption?> = when (routeSource(original)) {
    RouteSource.SAVED -> original?.city to original?.road
    RouteSource.TABLE -> entry?.consumption(UsageProfile.CITY) to entry?.consumption(UsageProfile.ROAD)
    RouteSource.TYPED -> {
        val saved = original?.road.takeIf { original?.city == null }
        null to if (asksRoad(original)) merged(roadConsumption, saved) else null
    }
}

/**
 * Os valores dos campos. O número que continua escrito como estava volta como em [saved], sem
 * arredondar; `null` se algum do motor faltar ou não servir.
 */
private fun VehicleDraft.merged(texts: Map<FuelType, String>, saved: Consumption?): Consumption? = Consumption(
    engine.fuelTypes.associateWith { type ->
        val text = texts[type].orEmpty()
        saved?.get(type)?.takeIf { text == Formatters.consumption(it) }
            ?: NumberInput.parseConsumption(text, body.kind)
            ?: return null
    }
)

private fun VehicleDraft.withConsumption(car: Vehicle, original: Vehicle?): Vehicle {
    val (city, road) = routes(original)
    return car.copy(
        engine = engine,
        consumption = requireNotNull(merged(consumption, original?.consumption)) { "Consumo não validado" },
        city = city,
        road = road,
        tankLiters = if (original != null && tank == original.tankLiters?.toString().orEmpty()) {
            original.tankLiters
        } else {
            (NumberInput.parseTank(tank, body.kind) as? TankInput.Liters)?.value
        },
        usage = resultingUsage(original),
        gasolineReminderKm = reminderKm()
    )
}

/** Fora do flex não há o que lembrar: o tanque já é só de um combustível. */
private fun VehicleDraft.reminderKm(): Int? {
    if (!remindsGasoline || engine != EngineType.FLEX) return null
    return requireNotNull(NumberInput.parseReminderInterval(reminderInterval)) { "Intervalo não validado" }
}

/** O que seria perdido ao sair. Navegar e buscar não contam. */
private fun VehicleDraft.content() = listOf(
    engine, consumption, roadConsumption, tank, name, body, color, usage, picked, entry.takeIf { picked },
    remindsGasoline, reminderInterval.takeIf { remindsGasoline },
    // Só olhar a aba da foto, sem escolher nada, não muda o carro.
    photoPath.takeIf { photoSelected }, importing
)

/** Há algo que a pessoa escolheu ou digitou e ainda não salvou. */
fun VehicleDraft.hasChanges(original: Vehicle?): Boolean {
    // Só escolher carro ou moto também não: é um toque, fácil de refazer.
    val start = original?.let { editDraft(it, only) } ?: newDraft(id).withKind(body.kind)
    return content() != start.content()
}

/** Um nível acima: na busca, depois no passo anterior. `null` quando é hora de sair da tela. */
fun VehicleDraft.back(): VehicleDraft? {
    if (only != null) return null
    return when (step) {
        FormStep.APPEARANCE -> copy(step = FormStep.CONSUMPTION, savePending = false)
        FormStep.CONSUMPTION -> copy(step = FormStep.MODEL)
        FormStep.MODEL -> when {
            // A moto não mostra a busca: voltar por ela não teria efeito à vista.
            body.kind == VehicleKind.MOTORCYCLE -> null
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
