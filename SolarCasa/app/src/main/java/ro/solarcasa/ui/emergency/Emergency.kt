package ro.solarcasa.ui.emergency

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import ro.solarcasa.R
import ro.solarcasa.data.Circuit
import ro.solarcasa.data.EnergyMath
import ro.solarcasa.data.House
import ro.solarcasa.data.HouseRepository
import ro.solarcasa.data.SolarAssistant
import ro.solarcasa.ui.components.SlideToConfirm
import ro.solarcasa.ui.kw
import ro.solarcasa.ui.screenViewModel

class EmergencyViewModel(private val repository: HouseRepository) : ViewModel() {
    data class UiState(
        val battery: Int,
        val currentLoad: Double,
        val currentHours: String,
        val circuits: List<Circuit>,
        val selected: Map<String, Boolean>,
        val selectionHours: String,
        val essentialsHours: String,
        val strictHours: String,
        val applied: Boolean,
        val remote: Boolean,
        val online: Boolean,
        val commandFailed: Boolean,
        val gridReturned: Boolean,
        val reserveReached: Boolean,
        val reserve: Int,
        val canUndo: Boolean,
        val informed: String,
    ) {
        val changed = circuits.any { it.on != selected.getValue(it.id) }
    }

    /** Selection before confirmation; nothing changes in the house until the user slides to apply. */
    private val selection = MutableStateFlow<Map<String, Boolean>>(emptyMap())

    val uiState = combine(repository.house, selection, ::toUi)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), toUi(repository.house.value, emptyMap()))

    private fun toUi(h: House, sel: Map<String, Boolean>): UiState {
        fun hoursFor(on: (Circuit) -> Boolean) =
            SolarAssistant.hours(EnergyMath.autonomyHours(h.batteryPercent, h.reservePercent, h.circuits.filter(on).sumOf { it.kw }))
        val selected = h.circuits.associate { it.id to (sel[it.id] ?: it.on) }
        return UiState(
            battery = h.batteryPercent,
            currentLoad = EnergyMath.houseLoad(h),
            currentHours = hoursFor { it.on },
            circuits = h.circuits,
            selected = selected,
            selectionHours = hoursFor { selected.getValue(it.id) },
            essentialsHours = hoursFor { it.essential },
            strictHours = hoursFor { it.strictlyNeeded },
            applied = h.emergencyApplied,
            remote = h.awayFromHome,
            online = h.online,
            commandFailed = h.commandFailed,
            gridReturned = h.gridReturned,
            reserveReached = h.reserveReached,
            reserve = h.reservePercent,
            canUndo = h.history.firstOrNull()?.let { it.label.startsWith(APPLIED) && !it.undone } == true,
            informed = h.settings.family.filter { it.notify && it.id != if (h.awayFromHome) "andrei" else "elena" }.joinToString(" și ") { it.name },
        )
    }

    fun selectEssentials() = selection.update { repository.house.value.circuits.associate { it.id to it.essential } }
    fun selectStrictlyNeeded() = selection.update { repository.house.value.circuits.associate { it.id to it.strictlyNeeded } }
    fun toggle(id: String, on: Boolean) = selection.update { uiState.value.selected + (id to on) }

    fun apply() {
        val h = repository.house.value
        // Sarcina 6, scenariul B, E2: from outside, the command needs the internet. Nothing changes in the house.
        if (h.awayFromHome && !h.online) return repository.set { it.copy(commandFailed = true) }
        val sel = uiState.value.selected
        // A relay that does not answer keeps its circuit powered (Sarcina 6, E1).
        val after = h.circuits.map { it.copy(on = sel.getValue(it.id) || !it.responds) }
        repository.perform(
            "$APPLIED ${after.count { it.on }} consumatori activi.",
            message = null, // this screen shows the result; the snackbar belongs to the normal screens
            undo = { it.copy(circuits = h.circuits, emergencyApplied = false) },
        ) { it.copy(circuits = after, emergencyApplied = true, commandFailed = false, reserveReached = false) }
        selection.value = emptyMap()
    }

    /** Returns to the circuits from before the last "Aplică". */
    fun undo() = repository.house.value.history.firstOrNull()?.let { repository.undo(it.id) }
    fun later() = repository.set { it.copy(gridReturned = false) }

    fun edit() = repository.set { it.copy(emergencyApplied = false) }
    fun minimize() = repository.set { it.copy(emergencyMinimized = true) }

    fun gridBack() = repository.perform("Rețeaua a revenit. Alimentarea normală este restabilită.") { h ->
        h.copy(
            gridDown = false, gridReturned = false, awayFromHome = false, reserveReached = false, commandFailed = false,
            baseLoadKw = 2.1, circuits = h.circuits.map { it.copy(on = true) }, emergencyApplied = false,
        )
    }
}

private const val APPLIED = "Mod urgență aplicat."

@Composable
fun EmergencyScreen() {
    LightSystemBarIcons()
    val vm = screenViewModel { EmergencyViewModel(it) }
    val ui by vm.uiState.collectAsStateWithLifecycle()
    var confirmOff by rememberSaveable { mutableStateOf<String?>(null) }
    var help by rememberSaveable { mutableStateOf(false) }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.safeDrawingPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).widthIn(max = 600.dp).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(painterResource(R.drawable.ic_emergency_home), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Mod urgență", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
                }
                Text("Pană de curent. Casa funcționează pe baterie.", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Bateria: ${ui.battery}% – la consumul actual (${ui.currentLoad.kw()}) mai ai ${ui.currentHours}",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Connection(ui)
                if (ui.commandFailed) FailedCommand(vm::apply)
                if (ui.applied) Result(ui, vm) else Selection(ui, vm, onAskTurnOff = { confirmOff = it })
                OutlinedButton(vm::minimize, Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Închide modul urgență") }
                TextButton({ help = !help }) { Text(if (help) "Ascunde ajutorul" else "Ajutor: ce se întâmplă acum?") }
                if (help) {
                    Text(
                        "1. Rețeaua electrică nu funcționează. Casa folosește numai bateria.\n" +
                            "2. Fiecare consumator pornit scurtează timpul rămas.\n" +
                            "3. Alege ce rămâne pornit, apoi glisează pentru a aplica.\n" +
                            "4. Nimic nu se schimbă în casă până nu aplici.",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
            // The result and the confirmation stay visible while the user changes the list (Etapa 8).
            if (!ui.applied) {
                Column(Modifier.widthIn(max = 600.dp).padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (ui.changed) "După aplicare: ${ui.selectionHours} (acum ${ui.currentHours})" else "Selecția nu este schimbată: ${ui.currentHours}",
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    SlideToConfirm("Glisează pentru a aplica", vm::apply, Modifier.fillMaxWidth())
                }
            }
        }
    }

    confirmOff?.let { id ->
        // Sarcina 6, E2: the fridge keeps the food; the user still keeps control.
        AlertDialog(
            onDismissRequest = { confirmOff = null },
            title = { Text("Oprești frigiderul?") },
            text = { Text("Frigiderul este esențial pentru alimente. Sigur îl oprești?") },
            confirmButton = { TextButton({ vm.toggle(id, false); confirmOff = null }) { Text("Da, oprește") } },
            dismissButton = { TextButton({ confirmOff = null }) { Text("Nu") } },
        )
    }
    if (ui.gridReturned) {
        AlertDialog(
            onDismissRequest = vm::later,
            title = { Text("Rețeaua a revenit") },
            text = { Text("Restabilesc alimentarea normală pentru toți consumatorii?") },
            confirmButton = { TextButton(vm::gridBack) { Text("Da") } },
            dismissButton = { TextButton(vm::later) { Text("Mai târziu") } },
        )
    }
}

/** White clock and battery icons, because the emergency background is always black. */
@Composable
private fun LightSystemBarIcons() {
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(window) {
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        val status = bars.isAppearanceLightStatusBars
        val navigation = bars.isAppearanceLightNavigationBars
        bars.isAppearanceLightStatusBars = false
        bars.isAppearanceLightNavigationBars = false
        onDispose {
            bars.isAppearanceLightStatusBars = status
            bars.isAppearanceLightNavigationBars = navigation
        }
    }
}

/** How the phone reaches the house: on the local network, over the internet, or not at all (Sarcina 6, E3). */
@Composable
private fun Connection(ui: EmergencyViewModel.UiState) {
    val text = when {
        ui.remote && ui.online -> "Conectat de la distanță, prin internet"
        ui.remote -> "Fără conexiune cu casa"
        ui.online -> null
        else -> "Conectat local la casă (Wi-Fi), fără internet"
    } ?: return
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(painterResource(R.drawable.ic_router), contentDescription = null)
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun FailedCommand(onRetry: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(painterResource(R.drawable.ic_error), contentDescription = "Eroare", tint = MaterialTheme.colorScheme.error)
        Text(
            "Comanda NU a fost aplicată – nu există conexiune cu casa. Consumatorii sunt ca înainte.",
            style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
        )
    }
    Button(onRetry, Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Reîncearcă") }
}

@Composable
private fun Selection(ui: EmergencyViewModel.UiState, vm: EmergencyViewModel, onAskTurnOff: (String) -> Unit) {
    Button(vm::selectEssentials, Modifier.fillMaxWidth().heightIn(min = 64.dp)) {
        Text("Prelungește bateria: doar esențiale\n${ui.essentialsHours}", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    }
    OutlinedButton(vm::selectStrictlyNeeded, Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
        Text("Doar strictul necesar · ${ui.strictHours}")
    }
    Text("Ce rămâne pornit", style = MaterialTheme.typography.titleLarge)
    // First the rooms and the consumers that the family kept on in earlier outages (Etapa 6, sarcina 6, problema 4).
    ui.circuits.sortedByDescending { it.usedBefore }.groupBy { it.room }.forEach { (room, circuits) ->
        Text(room, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        circuits.forEach { c ->
            val on = ui.selected.getValue(c.id)
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .toggleable(on, role = Role.Switch) { if (!it && c.vital) onAskTurnOff(c.id) else vm.toggle(c.id, it) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(c.name, style = MaterialTheme.typography.bodyLarge)
                    if (c.usedBefore > 0) Text("Păstrat la ${c.usedBefore} din ultimele 3 pene", style = MaterialTheme.typography.bodySmall)
                    if (c.id == "router" && !on) {
                        Text("Fără router nu vei mai putea vedea casa din aplicație.", style = MaterialTheme.typography.bodySmall)
                    }
                }
                Switch(checked = on, onCheckedChange = null)
            }
        }
    }
}

@Composable
private fun Result(ui: EmergencyViewModel.UiState, vm: EmergencyViewModel) {
    val active = ui.circuits.filter { it.on }
    if (ui.reserveReached) {
        Text(
            "Rezerva de siguranță (${ui.reserve}%) a fost atinsă. Rămâne pornit doar frigiderul.",
            style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.error,
        )
    } else {
        Text(
            (if (ui.remote) "Aplicat de la distanță." else "Aplicat.") + " ${active.size} consumatori activi. Autonomie: ${ui.currentHours}.",
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
    Text(active.joinToString(" · ") { it.name }, style = MaterialTheme.typography.bodyLarge)
    val silent = ui.circuits.filter { it.on && !it.responds && !it.essential }
    if (silent.isNotEmpty()) {
        val optional = ui.circuits.filter { !it.essential }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(painterResource(R.drawable.ic_warning), contentDescription = "Atenție", tint = MaterialTheme.colorScheme.error)
            Text(
                "${optional.count { !it.on }} din ${optional.size} circuite neesențiale oprite. " +
                    silent.joinToString(" ") { "${it.name}: releul nu a răspuns. Oprește-l manual de la tablou." },
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
    Text("Poți bloca telefonul. Te anunțăm la 30%, la 15% și când revine rețeaua.", style = MaterialTheme.typography.titleMedium)
    if (ui.informed.isNotEmpty()) {
        Text(
            "Au primit notificarea: ${ui.informed}. „" +
                (if (ui.remote) "Andrei a oprit temporar luminile și prizele" else "Casa funcționează doar cu consumatorii esențiali") + " pentru a păstra bateria.”",
            style = MaterialTheme.typography.bodyMedium,
        )
    }
    OutlinedButton(vm::edit, Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Modifică selecția") }
    if (ui.canUndo) TextButton({ vm.undo() }, Modifier.heightIn(min = 48.dp)) { Text("Anulează: repornește ce era pornit înainte") }
}
