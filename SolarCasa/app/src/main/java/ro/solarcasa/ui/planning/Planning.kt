package ro.solarcasa.ui.planning

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ro.solarcasa.R
import ro.solarcasa.data.DemoData
import ro.solarcasa.data.EnergyMath
import ro.solarcasa.data.EnergyMath.Orientation
import ro.solarcasa.data.EnergyMath.Plan
import ro.solarcasa.data.House
import ro.solarcasa.data.HouseRepository
import ro.solarcasa.navigation.Simulations
import ro.solarcasa.ui.PdfChart
import ro.solarcasa.ui.ReportExport
import ro.solarcasa.ui.components.AiCard
import ro.solarcasa.ui.components.BarChart
import ro.solarcasa.ui.components.InfoCard
import ro.solarcasa.ui.components.KeyValue
import ro.solarcasa.ui.components.PrimaryButton
import ro.solarcasa.ui.components.ScreenScaffold
import ro.solarcasa.ui.components.SectionTitle
import ro.solarcasa.ui.components.Series
import ro.solarcasa.ui.components.SwitchRow
import ro.solarcasa.ui.components.TermHelp
import ro.solarcasa.ui.eur
import ro.solarcasa.ui.fmt
import ro.solarcasa.ui.grouped
import ro.solarcasa.ui.kwh
import ro.solarcasa.ui.lei
import ro.solarcasa.ui.screenViewModel
import kotlin.math.roundToInt

private const val BUDGET_STEP_EUR = 500
private val BUDGET = 2000..8000

/** Sarcina 1: the size of the solar system for a house that is not built yet. */
class PlanningViewModel(private val repository: HouseRepository) : ViewModel() {
    data class Form(
        val areaM2: Int = 140,
        val persons: Int = 4,
        val heatPump: Boolean = true,
        val orientation: Orientation = Orientation.South,
        val roofM2: Double = 40.0,
        val budgetEur: Int = 6000,
        val chooseBudget: Boolean = false,
    )

    data class UiState(
        val form: Form,
        val calculating: Boolean,
        val calculated: Boolean,
        val online: Boolean,
        val consumption: List<Double>,
        val recommended: Plan,
        val budget: Plan,
        val roofLimited: Boolean,
        val saved: List<String>,
    ) {
        /** The variant that "Salvează și exportă PDF" uses. */
        val chosen = if (form.chooseBudget) budget else recommended
    }

    private val form = MutableStateFlow(Form())
    private val phase = MutableStateFlow(0) // 0 = not calculated, 1 = calculating, 2 = done

    val uiState = combine(form, phase, repository.house, ::toUi)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), toUi(form.value, 0, repository.house.value))

    private fun toUi(f: Form, phase: Int, h: House): UiState {
        val consumption = EnergyMath.plannedConsumption(f.persons, f.areaM2, f.heatPump)
        val ideal = EnergyMath.recommendedPanels(consumption, f.orientation, roofM2 = 1000.0)
        val panels = EnergyMath.recommendedPanels(consumption, f.orientation, f.roofM2)
        val budgetPanels = minOf(EnergyMath.panelsForBudget(f.budgetEur), EnergyMath.maxPanels(f.roofM2))
        return UiState(
            form = f,
            calculating = phase == 1,
            calculated = phase == 2,
            online = h.online,
            consumption = consumption,
            recommended = EnergyMath.plan(consumption, panels, f.orientation),
            budget = EnergyMath.plan(consumption, budgetPanels, f.orientation),
            roofLimited = panels < ideal,
            saved = h.savedPlans,
        )
    }

    fun edit(change: (Form) -> Form) = form.update(change)

    fun calculate() = viewModelScope.launch {
        phase.value = 1
        delay(2_000) // the assistant "thinks"; the user sees what it analyses
        phase.value = 2
    }

    fun save(plan: Plan) {
        val line = "${plan.kwp.fmt()} kWp – ${plan.panels} panouri, ${plan.costEur.eur()}, acoperire ${plan.coveragePercent}%"
        repository.perform("Varianta ${plan.kwp.fmt()} kWp a fost salvată", undo = { it.copy(savedPlans = it.savedPlans - line) }) {
            it.copy(savedPlans = it.savedPlans - line + line) // the same variant appears only once
        }
    }

    fun pdfLines(ui: UiState): List<String> {
        val plan = ui.chosen
        return listOf(
            "Casă nouă, Florești (jud. Cluj): ${ui.form.houseText()}",
            "Acoperiș: ${ui.form.orientation.label}, înclinare 35°, suprafață utilă ${ui.form.roofM2.fmt(0)} m²",
            "Consum anual estimat: ${ui.consumption.sum().roundToInt().kwh()}",
            "",
            "Sistem: ${plan.kwp.fmt()} kWp – ${plan.panels} panouri de 450 W, ≈ ${plan.areaM2.fmt(0)} m²",
            "Producție anuală estimată (PVGIS 5.3): ${plan.annualProduction.kwh()}",
            "Acoperire estimată (bilanț lunar): ${plan.coveragePercent}%",
            "Cost estimat: ${costRange(plan)}",
            "Economie estimată: ${plan.savingsLeiPerYear.lei()} pe an; amortizare ≈ ${plan.paybackYears.fmt()} ani",
            "",
            "Luna\tProducție (kWh)\tConsum (kWh)",
        ) + DemoData.MONTH_NAMES.indices.map { "${DemoData.MONTH_NAMES[it]}\t${plan.monthlyProduction[it].toInt().grouped()}\t${ui.consumption[it].toInt().grouped()}" } +
            listOf(
                "",
                "Ipoteze: preț energie ${EnergyMath.PRICE_LEI_PER_KWH.fmt(2)} lei/kWh, curs ${EnergyMath.EUR_RON.fmt(2)} lei/€, " +
                    "cost ${EnergyMath.COST_EUR_PER_KWP.toInt()} €/kWp, pierderi de sistem 14%.",
            )
    }

    /** The same series as the chart on the screen. */
    fun pdfChart(ui: UiState) = PdfChart(
        DemoData.MONTHS, "Producție (kWh)" to ui.chosen.monthlyProduction, "Consum (kWh)" to ui.consumption,
    )
}

private fun PlanningViewModel.Form.houseText() =
    "$areaM2 m² · $persons persoane · ${if (heatPump) "încălzire cu pompă de căldură" else "încălzire fără electricitate"}"

private fun costRange(p: Plan) = "${((p.costEur * 0.91 / 100).toInt() * 100).grouped()} – ${((p.costEur * 1.07 / 100).toInt() * 100).eur()}"

@Composable
fun PlanningScreen(onNavigate: (Any) -> Unit, onBack: (() -> Unit)?) {
    val vm = screenViewModel { PlanningViewModel(it) }
    val ui by vm.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var editProfile by rememberSaveable { mutableStateOf(false) }
    var compare by rememberSaveable { mutableStateOf(false) }
    val f = ui.form

    ScreenScaffold("Planificare", onBack = onBack) {
        InfoCard(title = "Profilul casei", icon = R.drawable.ic_house) {
            Text("Casă nouă în Florești · ${f.houseText()}")
            Text("Acoperiș: ${f.orientation.label}, 35° · suprafață utilă ${f.roofM2.fmt(0)} m²")
            TextButton({ editProfile = !editProfile }) { Text(if (editProfile) "Gata" else "Modifică profilul") }
            if (editProfile) ProfileForm(f, vm::edit)
        }
        FilledTonalButton({ onNavigate(Simulations) }) { Text("Simulări: adaugă un consumator mare") }

        if (!ui.calculated) {
            PrimaryButton("Calculează sistemul necesar", vm::calculate, enabled = !ui.calculating)
            if (ui.calculating) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text("Asistentul Solar analizează consumul estimat și datele meteo pentru Florești…")
            }
            SavedList("Variante salvate", ui.saved)
            return@ScreenScaffold
        }

        val p = ui.recommended
        if (f.orientation == Orientation.Unknown) {
            // Sarcina 1, E1
            InfoCard(container = MaterialTheme.colorScheme.secondaryContainer) {
                Text("Rezultat aproximativ – lipsește orientarea acoperișului.")
                TextButton({ editProfile = true }) { Text("Completează acum") }
            }
        }
        if (ui.roofLimited) {
            // Sarcina 1, E2
            InfoCard(container = MaterialTheme.colorScheme.secondaryContainer) {
                Text("Acoperișul permite maximum ${p.panels} panouri (${p.kwp.fmt(2)} kWp). Îți propunem varianta maximă și o baterie mai mare.")
            }
        }
        if (!ui.online) {
            // Sarcina 1, E3
            InfoCard(container = MaterialTheme.colorScheme.secondaryContainer) {
                Text("Am folosit date medii pentru Cluj. Rezultatul se va actualiza când revine conexiunea.")
            }
        }
        InfoCard(title = "Sistemul recomandat", icon = R.drawable.ic_solar_power) {
            Text("Consum anual estimat: ${ui.consumption.sum().roundToInt().kwh()}", style = MaterialTheme.typography.bodyLarge)
            Text(
                "${p.kwp.fmt()} kWp – ${p.panels} panouri de 450 W, ≈ ${p.areaM2.fmt(0)} m² de acoperiș. Acoperire estimată: ${p.coveragePercent}% din consum.",
                style = MaterialTheme.typography.titleMedium,
            )
            KeyValue("Cost estimat", costRange(p))
            KeyValue("Economie pe an", p.savingsLeiPerYear.lei())
            KeyValue("Amortizare", "≈ ${p.paybackYears.fmt()} ani")
            TermHelp("kWp", "Acoperire")
        }
        AiCard(
            "Calculul folosește consumul estimat al casei și producția medie din zonă.",
            title = "De unde vin cifrele",
            why = (if (f.heatPump) "• Pompa de căldură consumă ≈ ${heatPumpShare(f)}% din total, mai ales iarna.\n" else "") +
                "• Producția medie în Florești: 1.199 kWh pe kWp pe an (PVGIS 5.3, Comisia Europeană).\n" +
                "• Pierderi estimate: 14% (cabluri, invertor, temperatură).\n" +
                "• Iarna panourile nu ajung; atunci ajută rețeaua sau o baterie.",
        )

        SectionTitle("Buget maxim: ${f.budgetEur.eur()}")
        Slider(
            f.budgetEur.toFloat(),
            { v -> vm.edit { it.copy(budgetEur = (v / BUDGET_STEP_EUR).roundToInt() * BUDGET_STEP_EUR, chooseBudget = true) } },
            valueRange = BUDGET.first.toFloat()..BUDGET.last.toFloat(),
            steps = (BUDGET.last - BUDGET.first) / BUDGET_STEP_EUR - 1,
            modifier = Modifier.semantics { stateDescription = "${f.budgetEur} euro" },
        )
        Text(
            "Cu acest buget: ${ui.budget.kwp.fmt()} kWp – ${ui.budget.panels} panouri, acoperire ${ui.budget.coveragePercent}%.",
            style = MaterialTheme.typography.titleMedium,
        )
        OutlinedButton({ compare = !compare }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(if (compare) "Ascunde comparația" else "Compară variantele") }
        if (compare) CompareTable(p, ui.budget)

        Text("Ce variantă păstrezi?", style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(!f.chooseBudget, { vm.edit { it.copy(chooseBudget = false) } }, label = { Text("Recomandată: ${p.kwp.fmt()} kWp") })
            FilterChip(f.chooseBudget, { vm.edit { it.copy(chooseBudget = true) } }, label = { Text("După buget: ${ui.budget.kwp.fmt()} kWp") })
        }
        MonthlyChart(ui.chosen, ui.consumption)
        PrimaryButton("Salvează și exportă PDF", {
            vm.save(ui.chosen)
            ReportExport.sharePdf(
                context, "SolarCasa_plan_${ui.chosen.panels}_panouri.pdf", "SolarCasa – plan sistem fotovoltaic", vm.pdfLines(ui),
                chart = vm.pdfChart(ui),
            )
        })
        SavedList("Variante salvate", ui.saved)
    }
}

private fun heatPumpShare(f: PlanningViewModel.Form): Int {
    val all = EnergyMath.plannedConsumption(f.persons, f.areaM2, heatPump = true).sum()
    return (100 * (1 - EnergyMath.plannedConsumption(f.persons, f.areaM2, heatPump = false).sum() / all)).roundToInt()
}

/** Every value is a choice, so the user cannot type an impossible house (Nielsen #5). */
@Composable
private fun ProfileForm(f: PlanningViewModel.Form, onEdit: ((PlanningViewModel.Form) -> PlanningViewModel.Form) -> Unit) {
    Choice("Suprafața casei", listOf(80, 100, 140, 180, 220), f.areaM2, { "$it m²" }) { v -> onEdit { it.copy(areaM2 = v) } }
    Choice("Persoane", (1..6).toList(), f.persons, Int::toString) { v -> onEdit { it.copy(persons = v) } }
    SwitchRow("Pompă de căldură", "Încălzește casa cu electricitate.", f.heatPump) { v -> onEdit { it.copy(heatPump = v) } }
    Choice("Orientarea acoperișului", Orientation.entries, f.orientation, { it.label }) { v -> onEdit { it.copy(orientation = v) } }
    Choice("Suprafață utilă a acoperișului", listOf(20.0, 26.0, 40.0, 60.0), f.roofM2, { "${it.toInt()} m²" }) { v -> onEdit { it.copy(roofM2 = v) } }
}

@Composable
private fun <T> Choice(title: String, options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    Text(title, style = MaterialTheme.typography.titleSmall)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { o -> FilterChip(selected == o, { onSelect(o) }, label = { Text(label(o)) }) }
    }
}

@Composable
internal fun SavedList(title: String, lines: List<String>) {
    if (lines.isEmpty()) return
    SectionTitle(title)
    lines.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
}

@Composable
private fun MonthlyChart(p: Plan, consumption: List<Double>) {
    val deficit = consumption.indices.filter { consumption[it] > p.monthlyProduction[it] }.toSet()
    BarChart(
        DemoData.MONTHS.map { it.take(1).uppercase() },
        listOf(
            Series("Producție", p.monthlyProduction, MaterialTheme.colorScheme.secondary),
            Series("Consum", consumption, MaterialTheme.colorScheme.primary),
        ),
        description = "Producția și consumul pe luni, pentru ${p.kwp.fmt()} kWp. Luni cu deficit: " +
            (deficit.joinToString { DemoData.MONTH_NAMES[it] }.ifEmpty { "niciuna" }) + ".",
        highlight = deficit,
    )
    Text("Fundalul roșu marchează lunile cu deficit.", style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun CompareTable(a: Plan, b: Plan) {
    InfoCard(title = "Comparație") {
        Row { Text("", Modifier.weight(1.2f)); Text("${a.kwp.fmt()} kWp", Modifier.weight(1f)); Text("${b.kwp.fmt()} kWp", Modifier.weight(1f)) }
        listOf(
            "Panouri" to { p: Plan -> "${p.panels}" },
            "Cost" to { p: Plan -> p.costEur.eur() },
            "Acoperire" to { p: Plan -> "${p.coveragePercent}%" },
            "Economie/an" to { p: Plan -> p.savingsLeiPerYear.lei() },
            "Amortizare" to { p: Plan -> "${p.paybackYears.fmt()} ani" },
        ).forEach { (label, value) ->
            Row(Modifier.semantics(mergeDescendants = true) {}) {
                Text(label, Modifier.weight(1.2f), style = MaterialTheme.typography.bodyMedium)
                Text(value(a), Modifier.weight(1f))
                Text(value(b), Modifier.weight(1f))
            }
        }
    }
}
