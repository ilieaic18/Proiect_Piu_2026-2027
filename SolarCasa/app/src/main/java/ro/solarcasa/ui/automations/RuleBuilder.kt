package ro.solarcasa.ui.automations

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import ro.solarcasa.R
import ro.solarcasa.ui.components.ChoiceRow
import ro.solarcasa.data.HouseRepository
import ro.solarcasa.data.RuleDraft
import ro.solarcasa.data.SolarAssistant
import ro.solarcasa.ui.components.InfoCard
import ro.solarcasa.ui.components.PrimaryButton
import ro.solarcasa.ui.components.ScreenScaffold
import ro.solarcasa.ui.components.Tag
import ro.solarcasa.ui.screenViewModel

/** Holds the rule while the user builds it; the house changes only on save. */
class RuleBuilderViewModel(private val repository: HouseRepository, initial: RuleDraft?) : ViewModel() {
    private val state = MutableStateFlow(initial ?: RuleDraft())
    val draft = state.asStateFlow()

    fun edit(change: (RuleDraft) -> RuleDraft) = state.update(change)

    fun conflictsWithComfort() = state.value.device == SolarAssistant.HEAT_PUMP &&
        state.value.temperature != 22 && repository.house.value.rules.any { it.id == "comfort" && it.enabled }

    fun save(priority: String) = repository.saveRule(state.value, priority)
}

/** [days] says for each of the next 3 days if the rule applies; [why] is the reason that the user reads. */
private data class Condition(val template: String, val text: String, val timesIn30Days: Int, val days: List<Pair<String, Boolean>>)

private val conditions = listOf(
    Condition("Vreme", SolarAssistant.CLOUDY_CONDITION, 9, listOf("înnorat" to true, "senin" to false, "înnorat" to true)),
    Condition("Vreme", SolarAssistant.RAIN_CONDITION, 6, listOf("ploaie" to true, "senin" to false, "înnorat, fără ploaie" to false)),
    Condition("Vreme", SolarAssistant.COLD_CONDITION, 4, listOf("minimum 3\u00A0°C" to false, "minimum −1\u00A0°C" to true, "minimum −2\u00A0°C" to true)),
    Condition("Nivel baterie", "Bateria scade sub 30%", 11, listOf("24% la 21:00" to true, "52% la 21:00" to false, "26% la 22:00" to true)),
    Condition("Oră", "În fiecare zi la 22:00", 30, listOf("la 22:00" to true, "la 22:00" to true, "la 22:00" to true)),
    Condition("Preț energie", "Prețul din rețea depășește 1,30 lei/kWh", 0, listOf("1,30 lei/kWh" to false, "1,30 lei/kWh" to false, "1,30 lei/kWh" to false)),
)

private val previewDays = listOf("Joi", "Vineri", "Sâmbătă")

/** What the rule changes on a day when it applies. */
private fun effect(d: RuleDraft): String = when (d.device) {
    SolarAssistant.HEAT_PUMP -> {
        val kwh = savedKwh(d.temperature)
        if (kwh > 0) "În zilele cu regula activă: ≈ $kwh kWh mai puțin; bateria seara 38% → ${38 + kwh * 7 / 2}%."
        else "La ${d.temperature}\u00A0°C nu există economie: temperatura obișnuită este 22\u00A0°C."
    }
    "Boiler electric oprit" -> "În zilele cu regula activă: ≈ 5 kWh mai puțin. Apa rămâne caldă ≈ 8 ore."
    else -> "În zilele cu regula activă: mașina așteaptă surplusul. Rețeaua nu este folosită."
}

/** 2 kWh for each degree under the usual 22 °C (Etapa 5: 20 °C → ≈ 4 kWh on a cloudy day). */
private fun savedKwh(temperature: Int) = (22 - temperature).coerceAtLeast(0) * 2

private val devices = listOf(SolarAssistant.HEAT_PUMP, "Boiler electric oprit", "Încărcarea mașinii doar din surplus")

private val windows = listOf("06:00" to "22:00", "00:00" to "24:00", "22:00" to "06:00")

private val priorities = listOf(
    "Întreabă-mă de fiecare dată" to "Primești o notificare și alegi tu, în acel moment.",
    "Regula nouă" to "Când regula este activă, se aplică temperatura ei, chiar dacă cineva este acasă.",
    "Confort" to "Când cineva este acasă, rămân 22\u00A0°C; regula nouă se aplică doar când casa e goală.",
)

@Composable
fun RuleBuilderScreen(draft: RuleDraft?, onBack: () -> Unit) {
    val vm = screenViewModel { RuleBuilderViewModel(it, draft) }
    val d by vm.draft.collectAsStateWithLifecycle()
    var template by rememberSaveable { mutableStateOf(conditions.firstOrNull { it.text == draft?.condition }?.template) }
    var askPriority by rememberSaveable { mutableStateOf(false) }
    var priority by rememberSaveable { mutableStateOf(priorities.first().first) }
    val save = { vm.save(priority); onBack() }

    ScreenScaffold(if (draft?.ruleId != null) "Modifică regula" else "Regulă nouă", onBack = onBack) {
        if (d.byAssistant) Tag("Propusă de asistent – verifică și corectează", MaterialTheme.colorScheme.tertiary)

        Block("DACĂ", empty = d.condition == null) {
            if (d.condition == null) Text("Alege când pornește regula", style = MaterialTheme.typography.bodyLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                conditions.map { it.template }.distinct().forEach { t ->
                    FilterChip(
                        template == t,
                        {
                            template = t
                            // A type with only one condition needs no second tap; a condition of another type is removed.
                            val options = conditions.filter { it.template == t }.map { it.text }
                            vm.edit { it.copy(condition = options.singleOrNull() ?: it.condition.takeIf(options::contains)) }
                        },
                        label = { Text(t) },
                    )
                }
            }
            conditions.filter { it.template == template }.forEach { c ->
                ChoiceRow(c.text, d.condition == c.text) { vm.edit { it.copy(condition = c.text) } }
            }
            conditions.firstOrNull { it.text == d.condition }?.let {
                Text(
                    if (it.timesIn30Days == 0) "În ultimele 30 de zile, condiția nu ar fi fost îndeplinită niciodată."
                    else "În ultimele 30 de zile, condiția ar fi fost îndeplinită de ${it.timesIn30Days} ori.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        Block("ATUNCI", empty = d.device == null) {
            if (d.device == null) Text("Alege ce să facă sistemul", style = MaterialTheme.typography.bodyLarge)
            devices.forEach { dev -> ChoiceRow(dev, d.device == dev) { vm.edit { it.copy(device = dev) } } }
            if (d.device == SolarAssistant.HEAT_PUMP) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Mod economic: ${d.temperature}\u00A0°C", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    IconButton({ vm.edit { it.copy(temperature = (it.temperature - 1).coerceAtLeast(16)) } }) {
                        Icon(painterResource(R.drawable.ic_remove), contentDescription = "Scade temperatura")
                    }
                    IconButton({ vm.edit { it.copy(temperature = (it.temperature + 1).coerceAtMost(24)) } }) {
                        Icon(painterResource(R.drawable.ic_add), contentDescription = "Crește temperatura")
                    }
                }
                val kwh = savedKwh(d.temperature)
                Text(
                    if (kwh > 0) "Economie: ≈ $kwh kWh pe zi; bateria rezistă cu ≈ ${kwh * 5 / 4} ore mai mult."
                    else "Fără economie: temperatura obișnuită a casei este 22\u00A0°C.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        Block("CÂND SE APLICĂ") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                windows.forEach { (from, to) ->
                    FilterChip(d.from == from && d.to == to, { vm.edit { it.copy(from = from, to = to) } }, label = { Text("$from – $to") })
                }
            }
        }

        val complete = d.condition != null && d.device != null
        if (complete) {
            // Preview before saving, shown automatically (Etapa 6, sarcina 3, problema 2).
            InfoCard(title = "Previzualizare: următoarele 3 zile", icon = R.drawable.ic_calendar_month) {
                conditions.firstOrNull { it.text == d.condition }?.days?.forEachIndexed { i, (state, applies) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(painterResource(if (applies) R.drawable.ic_check_circle else R.drawable.ic_remove), contentDescription = null, Modifier.size(20.dp))
                        Text("${previewDays[i]} – $state: regula ${if (applies) "se aplică" else "nu se aplică"}", Modifier.padding(start = 8.dp))
                    }
                }
                Text(effect(d), style = MaterialTheme.typography.titleSmall)
            }
        }
        if (complete) {
            OutlinedTextField(
                d.name ?: ruleName(d.condition), { v -> vm.edit { it.copy(name = v.take(40)) } }, Modifier.fillMaxWidth(),
                label = { Text("Numele regulii") },
                supportingText = { if (d.name?.isBlank() == true) Text("Fără nume, regula primește numele „${ruleName(d.condition)}”.") },
                singleLine = true,
            )
        }
        // Sarcina 3, E2: no save without an action.
        if (!complete) Text("Ca să salvezi, alege o condiție (DACĂ) și o acțiune (ATUNCI).", style = MaterialTheme.typography.bodyMedium)
        PrimaryButton("Salvează regula", { if (vm.conflictsWithComfort()) askPriority = true else save() }, enabled = complete)
    }

    if (askPriority) {
        AlertDialog(
            onDismissRequest = { askPriority = false },
            title = { Text("Conflict cu regula „Confort”") },
            text = {
                Column {
                    Text("Ambele reguli schimbă temperatura. Care are prioritate?")
                    priorities.forEach { (name, explanation) ->
                        ChoiceRow(name, priority == name, explanation) { priority = name }
                    }
                }
            },
            confirmButton = { TextButton({ askPriority = false; save() }) { Text("Salvează") } },
            dismissButton = { TextButton({ askPriority = false }) { Text("Înapoi") } },
        )
    }
}

/** One part of the rule. An empty part has a dashed border and a text that asks for an answer (Sarcina 3, E2). */
@Composable
private fun Block(title: String, empty: Boolean = false, content: @Composable () -> Unit) {
    val color = MaterialTheme.colorScheme.primary
    val dashed = Modifier.drawBehind {
        drawRoundRect(
            color, cornerRadius = CornerRadius(12.dp.toPx()),
            style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 12f))),
        )
    }
    OutlinedCard(
        Modifier.fillMaxWidth().then(if (empty) dashed else Modifier),
        border = BorderStroke(1.dp, if (empty) Color.Transparent else MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.outlinedCardColors(containerColor = Color.Transparent),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = color)
            content()
        }
    }
}
