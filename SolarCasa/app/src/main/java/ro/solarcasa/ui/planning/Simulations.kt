package ro.solarcasa.ui.planning

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import ro.solarcasa.R
import ro.solarcasa.data.DemoData
import ro.solarcasa.data.EnergyMath
import ro.solarcasa.data.HouseRepository
import ro.solarcasa.ui.components.AiCard
import ro.solarcasa.ui.components.BarChart
import ro.solarcasa.ui.components.InfoCard
import ro.solarcasa.ui.components.KeyValue
import ro.solarcasa.ui.components.PrimaryButton
import ro.solarcasa.ui.components.ScreenScaffold
import ro.solarcasa.ui.components.Series
import ro.solarcasa.ui.components.Tag
import ro.solarcasa.ui.eur
import ro.solarcasa.ui.fmt
import ro.solarcasa.ui.grouped
import ro.solarcasa.ui.kwh
import ro.solarcasa.ui.lei
import ro.solarcasa.ui.screenViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

/** Sarcina 10: what a new large consumer does to the bills, before the user buys it. */
class SimulationsViewModel(private val repository: HouseRepository) : ViewModel() {
    data class UiState(val saved: List<String>, val newSystem: Boolean)

    val uiState = repository.uiState(viewModelScope) { UiState(it.savedSimulations, it.newSystem) }

    /** The yearly use follows the power that the user types. */
    fun simulate(item: DemoData.CatalogItem, kw: Double, priceLei: Double) =
        EnergyMath.simulate(DemoData.CONSUMPTION_2026, item.shares.map { it * item.annualKwh * kw / item.defaultKw }, priceLei = priceLei)

    fun gasSavingsLei(kw: Double) =
        (DemoData.GAS_REPLACED_KWH * EnergyMath.GAS_LEI_PER_KWH * kw / DemoData.catalog.first().defaultKw).toInt()

    fun save(item: DemoData.CatalogItem, kw: Double, sim: EnergyMath.Simulation) {
        val date = LocalDate.now().format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
        val line = "$date – ${item.name} ${kw.fmt()} kW: ${sim.consumptionAfter.kwh()}/an, acoperire ${sim.coverageAfter}%"
        repository.perform("Simularea a fost salvată", undo = { it.copy(savedSimulations = it.savedSimulations - line) }) {
            it.copy(savedSimulations = it.savedSimulations - line + line)
        }
    }
}

@Composable
fun SimulationsScreen(onBack: () -> Unit) {
    val vm = screenViewModel { SimulationsViewModel(it) }
    val ui by vm.uiState.collectAsStateWithLifecycle()
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var power by rememberSaveable { mutableStateOf("") }
    var ran by rememberSaveable { mutableStateOf(false) }
    var price by rememberSaveable { mutableFloatStateOf(EnergyMath.PRICE_LEI_PER_KWH.toFloat()) }
    val item = DemoData.catalog.firstOrNull { it.name == selected }

    ScreenScaffold("Simulări", onBack = onBack) {
        Text("Ce consumator mare vrei să adaugi?", style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DemoData.catalog.forEach { c ->
                FilterChip(selected == c.name, { selected = c.name; power = c.defaultKw.fmt(); ran = false }, label = { Text(c.name) })
            }
        }
        if (item == null) {
            SavedList("Simulări salvate", ui.saved)
            return@ScreenScaffold
        }
        Text(item.note, style = MaterialTheme.typography.bodyMedium)
        val kw = power.replace(',', '.').toDoubleOrNull()
        val unusual = kw == null || kw !in item.typicalKw
        OutlinedTextField(
            power, { power = it; ran = false }, Modifier.fillMaxWidth(),
            label = { Text("Putere (kW)") },
            isError = unusual,
            supportingText = {
                // Sarcina 10, E2
                val typical = "tipic ${item.typicalKw.start.short()} – ${item.typicalKw.endInclusive.short()} kW"
                when {
                    kw == null -> Text("Scrie puterea în kW ($typical).")
                    unusual -> Text("Valoare neobișnuită pentru o locuință ($typical). Verifică.")
                }
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
        )
        PrimaryButton("Rulează simularea", { ran = true }, enabled = !unusual)
        if (!ran || kw == null) return@ScreenScaffold

        val sim = vm.simulate(item, kw, price.toDouble())
        if (ui.newSystem) {
            // Sarcina 10, E1
            Tag("Estimare cu precizie redusă", MaterialTheme.colorScheme.tertiary)
            Text("Sistemul are sub 3 luni de istoric. Folosim valori medii pentru case similare.", style = MaterialTheme.typography.bodyMedium)
        } else {
            Text("Bazat pe istoricul casei (2 ani) și pe datele meteo.", style = MaterialTheme.typography.bodySmall)
        }
        InfoCard(title = "Rezultat", icon = R.drawable.ic_science) {
            val increase = ((sim.consumptionAfter / sim.consumptionBefore - 1) * 100).roundToInt()
            KeyValue("Consum anual", "${sim.consumptionBefore.grouped()} → ${sim.consumptionAfter.kwh()} (+$increase%)")
            KeyValue("Acoperire solară", "${sim.coverageBefore}% → ${sim.coverageAfter}%")
            KeyValue("Cost suplimentar din rețea", "≈ ${sim.extraGridLeiPerYear.lei()}/an")
            if (item == DemoData.catalog.first()) {
                val gas = vm.gasSavingsLei(kw)
                val net = gas - sim.extraGridLeiPerYear
                KeyValue("Economie la gaz", "≈ ${gas.lei()}/an")
                KeyValue(if (net >= 0) "Rămâi în câștig cu" else "Plătești în plus", "≈ ${kotlin.math.abs(net).lei()}/an")
            }
            BarChart(
                DemoData.MONTHS.map { it.take(1).uppercase() },
                listOf(
                    Series("Producție", EnergyMath.PVGIS_6KWP_CLUJ, MaterialTheme.colorScheme.secondary),
                    Series("Consum după", sim.monthlyAfter, MaterialTheme.colorScheme.primary),
                ),
                description = "Producția de acum și consumul după adăugare. Luni cu deficit mare: " +
                    sim.deficitMonths.joinToString { DemoData.MONTH_NAMES[it] }.ifEmpty { "niciuna" } + ".",
                highlight = sim.deficitMonths,
            )
            if (sim.deficitMonths.isNotEmpty()) Text("Fundalul roșu marchează lunile cu deficit mare.", style = MaterialTheme.typography.bodySmall)
        }
        ExtensionCard(sim.monthlyAfter, price) { price = it }
        PrimaryButton("Salvează simularea", { vm.save(item, kw, sim) })
        SavedList("Simulări salvate", ui.saved)
    }
}

private fun Double.short() = if (this % 1 == 0.0) fmt(0) else fmt()

/** "Ce extindere ar ajuta?": the recommendation opens on request, and the user can change its assumptions. */
@Composable
private fun ExtensionCard(consumption: List<Double>, price: Float, onPrice: (Float) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    var assumptions by rememberSaveable { mutableStateOf(false) }
    var extraKwp by rememberSaveable { mutableIntStateOf(3) }
    var cost by rememberSaveable { mutableIntStateOf(EnergyMath.COST_EUR_PER_KWP.toInt()) }
    if (!open) {
        FilledTonalButton({ open = true }) { Text("Ce extindere ar ajuta?") }
        return
    }
    val e = EnergyMath.extension(consumption, extraKwp.toDouble(), price.toDouble(), cost.toDouble())
    AiCard(
        title = "Recomandare de extindere",
        text = "+$extraKwp kWp (${e.panels} panouri) ridică acoperirea la ${e.coveragePercent}%. Costul: ≈ ${e.costEur.roundToInt().eur()}. " +
            if (e.paybackYears < 25) "Amortizare: ≈ ${e.paybackYears.fmt()} ani, fără veniturile din surplusul vândut."
            else "Economia este prea mică: nu recomandăm extinderea numai pentru acest consumator.",
        why = "Panourile noi produc mai ales vara; iarna deficitul rămâne. De aceea acoperirea crește mai puțin decât puterea. " +
            "Economia numără doar energia folosită în casă.",
    ) {
        listOf(2, 3, 4).forEach { k -> FilterChip(extraKwp == k, { extraKwp = k }, label = { Text("+$k kWp") }) }
        TextButton({ assumptions = !assumptions }) { Text(if (assumptions) "Ascunde ipotezele" else "Modifică ipotezele") }
    }
    if (assumptions) {
        InfoCard(title = "Ipotezele calculului") {
            Text("Prețul energiei: ${price.toDouble().fmt(2)} lei/kWh")
            Slider(
                price, { onPrice((it * 20).roundToInt() / 20f) }, valueRange = 0.8f..2f, steps = 23,
                modifier = Modifier.semantics { stateDescription = "${price.toDouble().fmt(2)} lei pe kWh" },
            )
            Text("Costul panourilor: ${cost.eur()} pe kWp")
            Slider(
                cost.toFloat(), { cost = (it / 50).roundToInt() * 50 }, valueRange = 700f..1500f, steps = 15,
                modifier = Modifier.semantics { stateDescription = "$cost euro pe kWp" },
            )
            TextButton({ onPrice(EnergyMath.PRICE_LEI_PER_KWH.toFloat()); cost = EnergyMath.COST_EUR_PER_KWP.toInt() }) { Text("Revino la valorile inițiale") }
        }
    }
}
