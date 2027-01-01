package ro.solarcasa.ui.more

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import ro.solarcasa.R
import ro.solarcasa.data.AppSettings
import ro.solarcasa.data.Circuit
import ro.solarcasa.data.EnergyMath
import ro.solarcasa.data.FamilyMember
import ro.solarcasa.data.HouseRepository
import ro.solarcasa.data.SolarAssistant
import ro.solarcasa.data.withEssentials
import ro.solarcasa.navigation.BatterySettings
import ro.solarcasa.navigation.Essentials
import ro.solarcasa.ui.components.InfoCard
import ro.solarcasa.ui.components.ScreenScaffold
import ro.solarcasa.ui.components.SwitchRow
import ro.solarcasa.ui.screenViewModel

class SettingsViewModel(private val repository: HouseRepository) : ViewModel() {
    val house = repository.uiState(viewModelScope) { it }

    fun edit(change: (AppSettings) -> AppSettings) = repository.set { it.copy(settings = change(it.settings)) }

    fun addMember(name: String) {
        val clean = name.filterNot { it == '|' || it == '\n' }.trim().take(30)
        if (clean.isEmpty()) return
        val member = FamilyMember("m${System.nanoTime()}", clean, "Doar notificări")
        repository.perform("$clean a fost adăugat în familie", undo = { it.copy(settings = it.settings.copy(family = it.settings.family - member)) }) {
            it.copy(settings = it.settings.copy(family = it.settings.family + member))
        }
    }

    fun remove(member: FamilyMember) {
        val old = repository.house.value.settings.family
        repository.perform("${member.name} a fost scos din familie", undo = { it.copy(settings = it.settings.copy(family = old)) }) {
            it.copy(settings = it.settings.copy(family = it.settings.family - member))
        }
    }

    fun setEssential(c: Circuit, on: Boolean) = repository.set { h ->
        val ids = h.circuits.filter { it.essential }.map { it.id }.toSet()
        h.withEssentials(if (on) ids + c.id else ids - c.id)
    }
}

/** "Setări": display, notifications and family. A change is visible immediately, so there is no "Salvează" button. */
@Composable
fun SettingsScreen(onNavigate: (Any) -> Unit, onBack: () -> Unit) {
    val vm = screenViewModel { SettingsViewModel(it) }
    val h by vm.house.collectAsStateWithLifecycle()
    val s = h.settings
    var adding by rememberSaveable { mutableStateOf(false) }

    ScreenScaffold("Setări", onBack = onBack) {
        InfoCard(title = "Afișare", icon = R.drawable.ic_tune) {
            SwitchRow("Text mare", "Mărește textul cu 30% față de setarea telefonului.", s.largeText) { on -> vm.edit { it.copy(largeText = on) } }
            SwitchRow("Contrast ridicat", "Text negru pe alb și margini clare la carduri.", s.highContrast) { on -> vm.edit { it.copy(highContrast = on) } }
            SwitchRow("Fără animații", "Diagrama „Balanța acum” rămâne nemișcată.", s.reduceMotion) { on -> vm.edit { it.copy(reduceMotion = on) } }
        }
        InfoCard(title = "Notificări", icon = R.drawable.ic_notifications) {
            Text("Alertele critice (pană de curent, defecte) rămân mereu pornite.", style = MaterialTheme.typography.bodyMedium)
            SwitchRow("Aparate", "Pornire automată, program terminat.", s.notifyAppliances) { on -> vm.edit { it.copy(notifyAppliances = on) } }
            SwitchRow("Mașina electrică", "Începutul încărcării, surplus insuficient.", s.notifyCar) { on -> vm.edit { it.copy(notifyCar = on) } }
        }
        InfoCard(title = "Casa", icon = R.drawable.ic_house) {
            Text("Rezerva minimă a bateriei: ${h.reservePercent}%")
            OutlinedButton({ onNavigate(BatterySettings) }) { Text("Setări baterie") }
            Text("Consumatori esențiali la o pană de curent: ${h.circuits.count { it.essential }}")
            OutlinedButton({ onNavigate(Essentials) }) { Text("Alege consumatorii esențiali") }
        }
        InfoCard(title = "Familie", icon = R.drawable.ic_house) {
            Text("La o pană de curent, membrii cu notificări pornite află ce s-a oprit și de ce.", style = MaterialTheme.typography.bodyMedium)
            s.family.forEach { m ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.foundation.layout.Box(Modifier.weight(1f)) {
                        SwitchRow(m.name, m.role + if (m.notify) " · primește notificări" else " · fără notificări", m.notify) { on ->
                            vm.edit { it.copy(family = it.family.map { f -> if (f.id == m.id) f.copy(notify = on) else f }) }
                        }
                    }
                    if (m.role != "Administrator") TextButton({ vm.remove(m) }) { Text("Scoate") }
                }
            }
            OutlinedButton({ adding = true }) { Text("+ Adaugă un membru") }
        }
    }
    if (adding) {
        var name by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text("Membru nou") },
            text = {
                OutlinedTextField(
                    name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Nume") }, singleLine = true,
                    supportingText = { Text("Primește numai notificări. Nu poate opri consumatori.") },
                )
            },
            confirmButton = { TextButton({ vm.addMember(name); adding = false }, enabled = name.isNotBlank()) { Text("Adaugă") } },
            dismissButton = { TextButton({ adding = false }) { Text("Renunță") } },
        )
    }
}

/** The list that "Prelungește bateria" uses. The family prepares it calmly, before an outage (Etapa 5, sarcina 6). */
@Composable
fun EssentialsScreen(onBack: () -> Unit) {
    val vm = screenViewModel { SettingsViewModel(it) }
    val h by vm.house.collectAsStateWithLifecycle()
    ScreenScaffold("Consumatori esențiali", onBack = onBack) {
        val load = h.circuits.filter { it.essential }.sumOf { it.kw }
        Text(
            "Alege acum ce rămâne pornit la o pană de curent. Cu bateria la ${h.batteryPercent}%, selecția ajunge pentru " +
                "${SolarAssistant.hours(EnergyMath.autonomyHours(h.batteryPercent, h.reservePercent, load))}.",
            style = MaterialTheme.typography.titleMedium,
        )
        h.circuits.groupBy { it.room }.forEach { (room, circuits) ->
            InfoCard(title = room) {
                circuits.forEach { c ->
                    SwitchRow(
                        c.name,
                        if (c.vital) "Păstrează alimentele. Rămâne mereu esențial." else "≈ ${(c.kw * 1000).toInt()} W",
                        c.essential,
                    ) { on -> if (!c.vital) vm.setEssential(c, on) }
                }
            }
        }
    }
}
