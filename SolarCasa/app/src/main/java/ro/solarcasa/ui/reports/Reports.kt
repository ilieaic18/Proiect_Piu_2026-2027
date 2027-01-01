package ro.solarcasa.ui.reports

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import ro.solarcasa.R
import ro.solarcasa.data.DemoData
import ro.solarcasa.data.EnergyMath
import ro.solarcasa.data.HouseRepository
import ro.solarcasa.data.SolarAssistant
import ro.solarcasa.navigation.ConsumerDetail
import ro.solarcasa.ui.PdfChart
import ro.solarcasa.ui.ReportExport
import ro.solarcasa.ui.components.AiCard
import ro.solarcasa.ui.components.BarChart
import ro.solarcasa.ui.components.InfoCard
import ro.solarcasa.ui.components.KeyValue
import ro.solarcasa.ui.components.PrimaryButton
import ro.solarcasa.ui.components.ScreenScaffold
import ro.solarcasa.ui.components.SegmentedChoice
import ro.solarcasa.ui.components.Series
import ro.solarcasa.ui.components.Tag
import ro.solarcasa.ui.components.TermHelp
import ro.solarcasa.ui.kwh
import ro.solarcasa.ui.lei
import ro.solarcasa.ui.screenViewModel
import ro.solarcasa.ui.signedLei
import ro.solarcasa.ui.signedPercent
import kotlin.math.min
import kotlin.math.roundToInt

private const val NOVEMBER = 10
private const val NOW = "Noiembrie 2026"

/** Sarcina 4: energy bought from the grid in November 2026, compared with another month (demo data). */
private enum class Compare(val label: String, val month: String, val weeks: List<Double>) {
    PreviousMonth("Oct. 2026", "Octombrie 2026", DemoData.weeksOct2026),
    LastYear("Nov. 2025", "Noiembrie 2025", DemoData.weeksNov2025),
    Custom("Altă lună", "", emptyList()),
}

class ReportsViewModel(private val repository: HouseRepository) : ViewModel() {
    val newSystem = repository.uiState(viewModelScope) { it.newSystem }

    fun exported(type: String) = repository.perform("Raportul $NOW a fost exportat ($type)", message = "Raportul $type este gata") { it }
}

@Composable
fun ReportsScreen(onNavigate: (Any) -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    ScreenScaffold("Rapoarte", subtitle = NOW) {
        PrimaryTabRow(selectedTabIndex = tab) {
            listOf("Financiar", "Energie").forEachIndexed { i, t -> Tab(tab == i, { tab = i }, text = { Text(t) }) }
        }
        if (tab == 0) FinancialReport(onNavigate) else EnergyReport()
    }
}

@Composable
private fun FinancialReport(onNavigate: (Any) -> Unit) {
    val vm = screenViewModel { ReportsViewModel(it) }
    val newSystem by vm.newSystem.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var selected by rememberSaveable { mutableStateOf(Compare.PreviousMonth) }
    val compare = if (newSystem && selected == Compare.LastYear) Compare.PreviousMonth else selected
    var month by rememberSaveable { mutableIntStateOf(0) }
    var explain by rememberSaveable { mutableStateOf(false) }

    val otherName = if (compare == Compare.Custom) "${DemoData.MONTH_NAMES[month].replaceFirstChar(Char::uppercase)} 2026" else compare.month
    val now = DemoData.weeksNov2026.sum()
    val before = if (compare == Compare.Custom) DemoData.fromGrid[month].toDouble() else compare.weeks.sum()
    val change = ((now / before - 1) * 100).roundToInt()
    val diffLei = ((now - before) * EnergyMath.PRICE_LEI_PER_KWH).roundToInt()
    val summary = "${change.signedPercent()} energie cumpărată față de ${otherName.lowercase()} (${diffLei.signedLei()})"

    InfoCard(title = NOW, icon = R.drawable.ic_bar_chart) {
        Text(
            "${now.kwh()} cumpărați din rețea (≈ ${(now * EnergyMath.PRICE_LEI_PER_KWH).toInt().lei()}), ${DemoData.SOLD_NOV_2026.kwh()} vânduți",
            style = MaterialTheme.typography.titleMedium,
        )
    }
    Text("Compară cu", style = MaterialTheme.typography.titleSmall)
    SegmentedChoice(Compare.entries, compare, { it.label }, { selected = it; explain = false }, enabled = { it != Compare.LastYear || !newSystem })
    // Sarcina 4, E2: the option stays visible, with the date when it will work.
    if (newSystem) Text("„Noiembrie 2025” nu are date: sistemul este nou. Disponibil din noiembrie 2027.", style = MaterialTheme.typography.bodyMedium)
    if (compare == Compare.Custom) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DemoData.MONTHS.take(NOVEMBER).forEachIndexed { i, m -> FilterChip(month == i, { month = i }, label = { Text(m) }) }
        }
    }
    Text(summary, style = MaterialTheme.typography.titleLarge)
    if (compare == Compare.LastYear && change < 0) Tag("Investiția în baterie se vede", MaterialTheme.colorScheme.primary)

    // Weekly data exist only for the two standard comparisons; another month is compared by totals.
    val labels = if (compare == Compare.Custom) listOf("Cumpărat", "Vândut", "Consum total") else List(4) { "Săpt. ${it + 1}" }
    val first = if (compare == Compare.Custom) monthTotals(month) else compare.weeks
    val second = if (compare == Compare.Custom) monthTotals(NOVEMBER) else DemoData.weeksNov2026
    BarChart(
        labels,
        listOf(Series(otherName, first, MaterialTheme.colorScheme.outline), Series(NOW, second, MaterialTheme.colorScheme.primary)),
        description = "Energie în kWh: $summary.",
        hatched = if (compare == Compare.Custom) emptySet() else setOf(0),
    )
    // Sarcina 4, E1: missing inverter data is marked, not hidden.
    if (compare != Compare.Custom) {
        Text("Hașurat: date incomplete pentru 3 – 5 noiembrie; valorile pot fi cu până la 6% mai mari.", style = MaterialTheme.typography.bodySmall)
    }
    if (compare == Compare.PreviousMonth) {
        if (explain) {
            AiCard(
                SolarAssistant.reportExplanation(), title = "De ce a crescut?", confidence = 88,
                why = "Comparăm producția, vremea și consumul fiecărui aparat din octombrie și din noiembrie.",
            ) { TextButton({ onNavigate(ConsumerDetail("boiler")) }) { Text("Vezi boilerul") } }
        } else {
            FilledTonalButton({ explain = true }) { Text("De ce a crescut?") }
        }
    }
    PrimaryButton("Exportă PDF", {
        ReportExport.sharePdf(
            context, "SolarCasa_raport_noiembrie_2026.pdf", "SolarCasa – energie din rețea, noiembrie 2026",
            listOf(
                "Cumpărat din rețea: ${now.kwh()} (≈ ${(now * EnergyMath.PRICE_LEI_PER_KWH).toInt().lei()})",
                "Vândut în rețea: ${DemoData.SOLD_NOV_2026.kwh()}",
                "Comparație: $summary",
                "",
                "kWh\t$otherName\t$NOW",
            ) + labels.indices.map { "${labels[it]}\t${first[it].toInt()}\t${second[it].toInt()}" } +
                listOf("", "Notă: date incomplete pentru 3 – 5 noiembrie; valorile pot fi cu până la 6% mai mari.", "") +
                (if (compare == Compare.PreviousMonth) listOf(SolarAssistant.reportExplanation(), "") else emptyList()),
            chart = PdfChart(labels, otherName to first, NOW to second),
        )
        vm.exported("PDF")
    })
    OutlinedButton({
        ReportExport.shareCsv(
            context, "SolarCasa_raport_noiembrie_2026.csv", "SolarCasa – energie din rețea, noiembrie 2026",
            listOf(listOf("Perioada", "$otherName (kWh)", "$NOW (kWh)")) + labels.indices.map { listOf(labels[it], "${first[it].toInt()}", "${second[it].toInt()}") },
        )
        vm.exported("CSV")
    }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Exportă CSV (pentru Excel)") }
}

private fun monthTotals(m: Int) = listOf(DemoData.fromGrid[m].toDouble(), DemoData.injected[m].toDouble(), DemoData.CONSUMPTION_2026[m])

/** "Energie": where the energy of the month came from and where the solar production went. */
@Composable
private fun EnergyReport() {
    val consumption = DemoData.CONSUMPTION_2026[NOVEMBER]
    val produced = DemoData.production(NOVEMBER)
    val used = produced - DemoData.injected[NOVEMBER]
    Text("${(100 * used / consumption).roundToInt()}% din consum a venit de la soare", style = MaterialTheme.typography.titleLarge)
    InfoCard(title = "Consumul casei", icon = R.drawable.ic_house) {
        KeyValue("Total", consumption.kwh())
        KeyValue("De la panouri și baterie", used.kwh())
        KeyValue("Din rețea", DemoData.fromGrid[NOVEMBER].kwh())
    }
    InfoCard(title = "Producția panourilor", icon = R.drawable.ic_solar_power) {
        KeyValue("Total", produced.kwh())
        KeyValue("Folosită în casă", "${used.kwh()} (${(100 * used / produced).roundToInt()}%)")
        KeyValue("Vândută în rețea", DemoData.injected[NOVEMBER].kwh())
    }
    BarChart(
        DemoData.MONTHS.take(NOVEMBER + 1).map { it.take(1).uppercase() },
        listOf(
            Series("De la soare", (0..NOVEMBER).map { min(DemoData.production(it) - DemoData.injected[it], DemoData.CONSUMPTION_2026[it]) }, MaterialTheme.colorScheme.secondary),
            Series("Din rețea", (0..NOVEMBER).map { DemoData.fromGrid[it].toDouble() }, MaterialTheme.colorScheme.primary),
        ),
        description = "Din martie până în octombrie casa folosește mai mult soare decât rețea. În ianuarie și noiembrie rețeaua domină.",
    )
    TermHelp("kWh", "Prosumator")
}
