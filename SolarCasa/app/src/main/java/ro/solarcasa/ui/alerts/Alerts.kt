package ro.solarcasa.ui.alerts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.compose.material3.Button
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.text.style.TextAlign
import ro.solarcasa.R
import ro.solarcasa.data.RainPhase
import ro.solarcasa.data.withAlert
import ro.solarcasa.ui.components.ChoiceRow
import ro.solarcasa.ui.components.TermHelp
import ro.solarcasa.data.Alert
import ro.solarcasa.data.AlertStatus
import ro.solarcasa.data.DemoData
import ro.solarcasa.data.House
import ro.solarcasa.data.HouseRepository
import ro.solarcasa.data.Severity
import ro.solarcasa.data.SolarAssistant
import ro.solarcasa.navigation.AlertDetail
import ro.solarcasa.navigation.ServiceRequest
import ro.solarcasa.ui.components.AiCard
import ro.solarcasa.ui.components.BarChart
import ro.solarcasa.ui.components.InfoCard
import ro.solarcasa.ui.components.LineChart
import ro.solarcasa.ui.components.PrimaryButton
import ro.solarcasa.ui.components.ScreenScaffold
import ro.solarcasa.ui.components.Series
import ro.solarcasa.ui.components.Tag
import ro.solarcasa.ui.screenViewModel

class AlertsViewModel(private val repository: HouseRepository) : ViewModel() {
    val alerts = repository.uiState(viewModelScope) { it.alerts }

    private fun setStatus(id: String, status: AlertStatus, note: String?, message: String) {
        val old = repository.house.value.alerts.first { it.id == id }
        repository.perform(message, undo = { h -> h.withAlert(old) }) { h -> h.withAlert(old.copy(status = status, statusNote = note)) }
    }

    /** Without internet the request waits on the phone; the repository sends it later (Sarcina 5, E3). */
    fun requestService(id: String, slot: String) {
        if (repository.house.value.online) {
            return setStatus(id, AlertStatus.InProgress, "Service programat: $slot", "Cererea a fost trimisă. Service programat: $slot.")
        }
        val old = repository.house.value.alerts.first { it.id == id }
        repository.perform("Cererea va fi trimisă când revine conexiunea.", undo = { h -> h.withAlert(old) }) { h ->
            h.withAlert(old.copy(status = AlertStatus.InProgress, statusNote = "Cererea va fi trimisă când revine conexiunea ($slot).", pendingSlot = slot))
        }
    }

    fun checkedFuse(id: String) =
        setStatus(id, AlertStatus.Monitored, "Siguranța a fost verificată. Urmărim producția.", "Mulțumim. Verificăm din nou producția în 15 minute.")

    fun waitForRain(id: String) {
        val old = repository.house.value.alerts.first { it.id == id }
        repository.perform("Alerta este monitorizată. Te anunțăm dacă producția nu revine.", undo = { h -> h.withAlert(old) }) { h ->
            h.withAlert(old.copy(status = AlertStatus.Monitored, statusNote = "Așteptăm ploaia. Te anunțăm dacă producția nu revine.", rain = RainPhase.Waiting))
        }
    }

    fun remindTomorrow(id: String) =
        setStatus(id, AlertStatus.Monitored, "Verificăm din nou mâine la 12:00.", "Îți amintim mâine la 12:00, dacă producția nu revine.")

    fun checkedCauses(id: String) =
        setStatus(id, AlertStatus.Monitored, "Ai verificat cauzele posibile. Urmărim producția 24 de ore.", "Mulțumim. Urmărim producția 24 de ore.")

    fun scheduleCleaning(id: String) =
        setStatus(id, AlertStatus.InProgress, "Curățare programată (≈ 250 lei)", "Cererea de curățare a fost trimisă.")
}

@Composable
fun AlertsScreen(onNavigate: (Any) -> Unit, onBack: () -> Unit) {
    val vm = screenViewModel { AlertsViewModel(it) }
    val alerts by vm.alerts.collectAsStateWithLifecycle()
    ScreenScaffold("Alerte", onBack = onBack) {
        if (alerts.isEmpty()) Text("Nu există alerte. Sistemul funcționează normal.")
        alerts.forEach { a ->
            InfoCard(Modifier.clickable { onNavigate(AlertDetail(a.id)) }, title = a.title, icon = a.severity.icon()) {
                Text(a.summary, style = MaterialTheme.typography.bodyMedium)
                a.statusNote?.let { Text(it, style = MaterialTheme.typography.titleSmall) }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SeverityTag(a.severity)
                    StatusTag(a.status)
                }
            }
        }
    }
}

@Composable
private fun StatusTag(s: AlertStatus) =
    Tag(if (s == AlertStatus.Resolved) "✓ ${s.label}" else s.label, if (s == AlertStatus.Resolved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
fun AlertDetailScreen(id: String, onNavigate: (Any) -> Unit, onBack: () -> Unit) {
    val vm = screenViewModel { AlertsViewModel(it) }
    val alerts by vm.alerts.collectAsStateWithLifecycle()
    val alert = alerts.firstOrNull { it.id == id } ?: return ScreenScaffold("Alertă", onBack = onBack) { Text("Alerta a fost închisă.") }
    val diagnosis = SolarAssistant.diagnosis(id)
    var showSteps by rememberSaveable { mutableStateOf(false) }

    ScreenScaffold(alert.title, onBack = onBack) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SeverityTag(alert.severity)
            StatusTag(alert.status)
        }
        alert.statusNote?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
        if (alert.rain == RainPhase.Recovered) {
            Text("Producția a revenit la normal (+11%). Ploaia a curățat panourile.", style = MaterialTheme.typography.titleLarge)
            WeeklyChart(listOf(96.0, 93.0, 90.0, 88.0, 88.0, 98.0), "Producția normalizată după vreme a scăzut la 88%, apoi a revenit la 98%.")
            Text("Nu trebuie să faci nimic. Alerta rămâne în listă ca istoric.")
            return@ScreenScaffold
        }
        // The conclusion in words comes before the chart (Etapa 6, sarcina 5, problema 1).
        when (id) {
            "string2" -> {
                Text("Azi ai produs cu 45% mai puțin decât era normal pentru o zi senină.", style = MaterialTheme.typography.titleLarge)
                DayChart(DemoData.realToday, "Producția reală este aproape la jumătate din cea așteptată începând cu ora 10.")
                RoofSketch()
            }
            "unknown" -> {
                Text("Producția crește și scade fără o legătură cu vremea.", style = MaterialTheme.typography.titleLarge)
                DayChart(
                    DemoData.expectedToday.mapIndexed { i, v -> v * if (i % 2 == 0) 0.98 else 0.78 },
                    "Producția reală variază cu până la 20% față de cea așteptată, de la o oră la alta.",
                )
            }
            "snow" -> {
                Text("Panourile sunt acoperite de zăpadă și produc aproape zero.", style = MaterialTheme.typography.titleLarge)
                DayChart(DemoData.expectedToday.map { it * 0.03 }, "Producția reală este aproape zero toată ziua.")
            }
            else -> {
                Text(
                    if (alert.rain == RainPhase.NotRecovered) "Producția nu a revenit după ploaie. Praful nu este cauza."
                    else "Producția scade încet de 3 săptămâni, pe ambele șiruri de panouri.",
                    style = MaterialTheme.typography.titleLarge,
                )
                WeeklyChart(listOf(100.0, 99.0, 96.0, 93.0, 90.0, 88.0), "Producția normalizată după vreme scade de la 100% la 88% în 6 săptămâni.")
            }
        }
        if (diagnosis.sure) {
            AiCard(
                title = "Cauza probabilă",
                text = if (alert.rain == RainPhase.NotRecovered) "Un defect pe ambele șiruri, de exemplu la invertor. Recomandăm verificarea de către service." else diagnosis.cause,
                confidence = if (alert.rain == RainPhase.NotRecovered) 64 else diagnosis.confidence,
                why = "Comparăm producția fiecărui șir cu prognoza meteo și cu ultimele 30 de zile. " +
                    "Sub 50% încredere îți arătăm mai multe cauze posibile.",
            )
        } else {
            // Sarcina 5, E1: the assistant says honestly that it is not sure.
            AiCard(
                title = "Nu știm sigur cauza",
                text = "Acestea sunt cele mai probabile cauze. Verifică-le în această ordine:",
                why = "Nicio cauză nu depășește 50% încredere, pentru că nu avem un caz asemănător în ultimele 30 de zile.",
            )
            diagnosis.causes.forEachIndexed { i, c ->
                InfoCard(title = "${i + 1}. ${c.text}") {
                    Tag("Probabilitate ${c.confidence}%", MaterialTheme.colorScheme.tertiary)
                    Text(c.step, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
        when (id) { // only the words that this alert uses
            "string2" -> TermHelp("Șir", "Siguranță", "Conector")
            "unknown" -> TermHelp("Conector", "Invertor")
            "dust" -> TermHelp("Șir")
        }
        if (alert.rain == RainPhase.Missing) {
            Button({ vm.scheduleCleaning(id) }, Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Programează curățarea (≈ 250 lei)") }
            OutlinedButton({ vm.waitForRain(id) }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Mai aștept") }
        }
        if (!showSteps && alert.status == AlertStatus.New) {
            PrimaryButton("Ce pot face?", { showSteps = true })
        }
        if (showSteps && alert.status == AlertStatus.New) {
            val service = id == "string2" || id == "unknown" || alert.rain == RainPhase.NotRecovered
            InfoCard(title = "Pași recomandați", icon = R.drawable.ic_checklist) {
                val steps = if (alert.rain == RainPhase.NotRecovered) listOf("Cere o verificare de la service.", "Nu urca pe acoperiș.") else diagnosis.steps
                steps.forEachIndexed { i, step -> Text("${i + 1}. $step", style = MaterialTheme.typography.bodyLarge) }
                if (id == "string2") FuseSketch()
            }
            when {
                service -> {
                    PrimaryButton("Contactează service-ul", { onNavigate(ServiceRequest(id)) })
                    val (text, action) = if (id == "string2") "Am verificat siguranța" to { vm.checkedFuse(id) } else "Am verificat cauzele" to { vm.checkedCauses(id) }
                    OutlinedButton(action, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(text) }
                }
                id == "snow" -> PrimaryButton("Amintește-mi mâine dacă nu revine", { vm.remindTomorrow(id) })
                else -> {
                    PrimaryButton("Așteaptă ploaia și amintește-mi dacă nu revine", { vm.waitForRain(id) })
                    OutlinedButton({ vm.scheduleCleaning(id) }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text("Programează curățarea (≈ 250 lei)")
                    }
                }
            }
        }
    }
}

@Composable
private fun DayChart(real: List<Double>, description: String) = LineChart(
    DemoData.alertHours,
    listOf(
        Series("Așteptat (senin)", DemoData.expectedToday, MaterialTheme.colorScheme.outline),
        Series("Real azi", real, MaterialTheme.colorScheme.error),
    ),
    description = description,
)

/** The axis starts at 80%, so a slow decrease is visible; the text says it. */
@Composable
private fun WeeklyChart(values: List<Double>, description: String) {
    LineChart(
        List(6) { "S${it + 1}" }, listOf(Series("Producție față de normal (%)", values, MaterialTheme.colorScheme.secondary)),
        description = description, from = 80.0, everyLabel = true,
    )
    Text(
        "Ultimele 6 săptămâni: ${values.joinToString(" · ") { "${it.toInt()}%" }}. Graficul începe de la 80%.",
        style = MaterialTheme.typography.bodySmall,
    )
}

/** Two breakers of the inverter panel: the second one is down (Sarcina 5, pasul 3). */
@Composable
private fun FuseSketch() {
    val line = MaterialTheme.colorScheme.onSurface
    val ok = MaterialTheme.colorScheme.primary
    val bad = MaterialTheme.colorScheme.error
    Canvas(
        Modifier.fillMaxWidth().height(96.dp).semantics {
            contentDescription = "Schița tabloului: siguranța șirului 1 are maneta în sus, siguranța șirului 2 are maneta în jos."
        },
    ) {
        listOf(0.3f to true, 0.7f to false).forEach { (x, up) ->
            val left = size.width * x - 26.dp.toPx()
            drawRoundRect(line, Offset(left, 0f), Size(52.dp.toPx(), size.height), CornerRadius(10f), style = Stroke(4f))
            val top = if (up) size.height * 0.14f else size.height * 0.52f
            drawRoundRect(if (up) ok else bad, Offset(left + 14.dp.toPx(), top), Size(24.dp.toPx(), size.height * 0.34f), CornerRadius(8f))
        }
    }
    Row(Modifier.fillMaxWidth()) {
        Text("Șirul 1: sus = pornită", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        Text("Șirul 2: jos = declanșată", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
    }
    Text("Dacă maneta cade din nou după ce o ridici, nu mai încerca. Cheamă service-ul.", style = MaterialTheme.typography.bodyMedium)
}

@Composable
fun ServiceRequestScreen(alertId: String, onBack: () -> Unit) {
    val vm = screenViewModel { AlertsViewModel(it) }
    val slots = listOf("joi, 9:00 – 12:00", "joi, 13:00 – 16:00", "vineri, 9:00 – 12:00")
    var slot by rememberSaveable { mutableStateOf(slots.first()) }
    var note by rememberSaveable { mutableStateOf("") }
    val alerts by vm.alerts.collectAsStateWithLifecycle()
    val problem = alerts.firstOrNull { it.id == alertId }?.let { it.statusNote ?: it.summary }.orEmpty()
    ScreenScaffold("Cerere service", onBack = onBack) {
        InfoCard(title = "Date completate automat", icon = R.drawable.ic_build) {
            Text("Sistem: 6 kWp, 13 panouri pe 2 șiruri, baterie 10 kWh")
            Text("Problema: " + if (alertId == "string2") "șirul 2 produce 0 W de la ora 10:12" else problem)
            if (alertId == "string2") Text("Cod invertor: PV2 – tensiune de intrare zero")
            Text("Atașat: graficul producției")
            Text("Adresa: Cluj-Napoca (din profilul casei)")
        }
        Text("Alege intervalul vizitei", style = MaterialTheme.typography.titleMedium)
        slots.forEach { s ->
            ChoiceRow(s, s == slot) { slot = s }
        }
        OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth(), label = { Text("Observații (opțional)") })
        PrimaryButton("Trimite", { vm.requestService(alertId, slot); onBack() })
    }
}

/** Roof sketch: string 1 works, string 2 is marked (red, with text, not only color). */
@Composable
private fun RoofSketch() {
    val ok = MaterialTheme.colorScheme.primary
    val bad = MaterialTheme.colorScheme.error
    val cross = MaterialTheme.colorScheme.onError
    val line = MaterialTheme.colorScheme.onSurface
    InfoCard(title = "Unde este problema", icon = R.drawable.ic_solar_power) {
        Canvas(
            Modifier.fillMaxWidth().height(120.dp).semantics { contentDescription = "Schița acoperișului: șirul 2 este marcat ca defect." },
        ) {
            val roof = Path().apply {
                moveTo(size.width * 0.1f, size.height); lineTo(size.width * 0.25f, 0f)
                lineTo(size.width * 0.75f, 0f); lineTo(size.width * 0.9f, size.height); close()
            }
            drawPath(roof, line, style = Stroke(4f))
            val w = size.width * 0.5f / 7
            val panel = Size(w - 6f, size.height / 2 - 24f)
            listOf(7, 6).forEachIndexed { row, panels -> // 13 panels on 2 strings
                repeat(panels) { col ->
                    val at = Offset(size.width * 0.25f + col * w + 3f, 12f + row * (size.height / 2))
                    drawRect(if (row == 0) ok else bad, at, panel)
                    // A cross, because color alone does not show the fault to all users.
                    if (row == 1) {
                        drawLine(cross, at, at + Offset(panel.width, panel.height), 4f)
                        drawLine(cross, at + Offset(panel.width, 0f), at + Offset(0f, panel.height), 4f)
                    }
                }
            }
        }
        Text("Rândul de sus: șirul 1 – normal. Rândul de jos: șirul 2 – 0 W de la 10:12.", style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun SeverityTag(s: Severity) = when (s) {
    Severity.High -> Tag("Prioritate ridicată", MaterialTheme.colorScheme.error)
    Severity.Medium -> Tag("Prioritate medie", Color(0xFF8A5A00))
}

private fun Severity.icon() = if (this == Severity.High) R.drawable.ic_error else R.drawable.ic_warning

private fun Modifier.padding8() = this.then(Modifier.padding(start = 8.dp))
