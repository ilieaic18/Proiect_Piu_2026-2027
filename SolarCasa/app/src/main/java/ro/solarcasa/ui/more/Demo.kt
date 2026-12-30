package ro.solarcasa.ui.more

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import ro.solarcasa.R
import ro.solarcasa.data.DemoEvent
import ro.solarcasa.data.HouseRepository
import ro.solarcasa.data.Scenario
import ro.solarcasa.data.blocked
import ro.solarcasa.data.play
import ro.solarcasa.data.pushFor
import ro.solarcasa.ui.Notifier
import ro.solarcasa.ui.components.InfoCard
import ro.solarcasa.ui.components.ScreenScaffold
import ro.solarcasa.ui.components.SectionTitle
import ro.solarcasa.ui.components.SwitchRow
import ro.solarcasa.ui.screenViewModel

/** "Scenarii demo": the presenter loads the moments of the Etapa 5 scenarios and their error cases. */
class DemoViewModel(private val repository: HouseRepository) : ViewModel() {
    data class UiState(
        val scenario: Scenario,
        val staleData: Boolean,
        val carConnected: Boolean,
        val online: Boolean,
        val newSystem: Boolean,
        val blocked: Map<DemoEvent, String>,
    )

    val uiState = repository.uiState(viewModelScope) { h ->
        UiState(
            scenario = h.scenario,
            staleData = h.dataAgeMin > 5,
            carConnected = h.car.connected,
            online = h.online,
            newSystem = h.newSystem,
            blocked = DemoEvent.entries.mapNotNull { e -> e.blocked(h)?.let { e to it } }.toMap(),
        )
    }

    /** Loads the moment and sends its notification, if the Etapa 5 scenario starts from one. */
    fun start(scenario: Scenario) {
        repository.loadScenario(scenario)
        repository.pushFor(scenario)
    }

    fun play(event: DemoEvent) = repository.play(event)

    fun setOnline(on: Boolean) = repository.setOnline(on)

    /** Sarcina 4, E2 and Sarcina 10, E1: the system has less than 3 months of history. */
    fun setNewSystem(on: Boolean) = repository.set { it.copy(newSystem = on) }

    /** Sarcina 2, E3: inverter data older than 5 minutes. */
    fun setStaleData(on: Boolean) = repository.set { it.copy(dataAgeMin = if (on) 7 else 0) }

    /** Sarcina 8, E1: the car is not plugged in. */
    fun setCarConnected(on: Boolean) = repository.set { it.copy(car = it.car.copy(connected = on)) }
}

private fun Scenario.demoNote() = when (this) {
    Scenario.SunnyNoon -> "Sarcina 2: surplus solar și „Ce pot porni?”."
    Scenario.CloudyMorning -> "Sarcina 2, E1: deficit; asistentul propune o oră mai bună."
    Scenario.ProductionFault -> "Sarcina 5: notificarea „Producție cu 45% sub așteptări” deschide alerta."
    Scenario.GridOutage -> "Sarcina 6: notificarea de pană de curent și modul urgență."
    Scenario.LongOutage -> "Sarcina 6, scenariul B: bateria la 18%, doar esențialele pornite, notificare critică."
    Scenario.EveningCar -> "Sarcina 8: seara, mașina este la stație și alegi încărcarea pentru mâine."
}

@Composable
fun DemoScreen(onBack: () -> Unit) {
    val vm = screenViewModel { DemoViewModel(it) }
    val ui by vm.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(Notifier.allowed(context)) }
    var denied by rememberSaveable { mutableStateOf(false) }
    val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        allowed = granted
        denied = !granted
    }
    // The user can allow notifications in the system settings and come back.
    LifecycleResumeEffect(Unit) {
        allowed = Notifier.allowed(context)
        onPauseOrDispose {}
    }

    ScreenScaffold("Scenarii demo", onBack = onBack) {
        Text(
            "Pentru prezentare: alege un moment. Datele casei se schimbă imediat. Setările și istoricul rămân.",
            style = MaterialTheme.typography.bodyMedium,
        )
        if (!allowed) {
            // 28_notification_permission: ask in context, after a user action, and say what the notifications are for.
            InfoCard(title = "Notificările sunt oprite", icon = R.drawable.ic_notifications, container = MaterialTheme.colorScheme.secondaryContainer) {
                Text("Alerta de producție și pana de curent încep cu o notificare. Fără permisiune, scenariile pornesc fără ea.")
                Button({
                    if (denied || Build.VERSION.SDK_INT < 33) openNotificationSettings(context)
                    else askPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }) { Text(if (denied) "Deschide setările notificărilor" else "Permite notificările") }
            }
        }

        SectionTitle("Momentul zilei")
        Scenario.entries.forEach { s ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .selectable(ui.scenario == s, role = Role.RadioButton) { vm.start(s) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(ui.scenario == s, onClick = null)
                Column(Modifier.padding(start = 8.dp)) {
                    Text(s.title, style = MaterialTheme.typography.titleSmall)
                    Text(s.demoNote(), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        SectionTitle("Cazuri de eroare")
        SwitchRow("Date întârziate de la invertor", "Sarcina 2, E3: „Acasă” arată „Actualizat acum 7 min”.", ui.staleData, vm::setStaleData)
        SwitchRow(
            "Mașina nu este conectată", "Sarcina 8, E1: „Garaj” păstrează setarea pentru următoarea conectare.",
            !ui.carConnected,
        ) { vm.setCarConnected(!it) }
        SwitchRow("Telefonul nu are internet", "Sarcinile 1 (E3), 5 și 6: date medii, cereri trimise mai târziu, comenzi eșuate.", !ui.online) { vm.setOnline(!it) }
        SwitchRow("Sistem nou, sub 3 luni de istoric", "Sarcina 4, E2 și Sarcina 10, E1.", ui.newSystem, vm::setNewSystem)

        SectionTitle("Evenimente")
        Text("În casa reală, acestea durează ore sau zile. Apasă ca să le vezi acum.", style = MaterialTheme.typography.bodyMedium)
        DemoEvent.entries.forEach { e -> EventRow(e, ui.blocked[e]) { vm.play(e) } }
    }
}

/** A blocked event stays visible and says what to do first. */
@Composable
private fun EventRow(event: DemoEvent, blocked: String?, onPlay: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text("Sarcina ${event.task}: ${event.title}", style = MaterialTheme.typography.titleSmall)
            Text(blocked ?: event.note, style = MaterialTheme.typography.bodyMedium)
        }
        FilledTonalButton(onPlay, Modifier.semantics { contentDescription = "Redă: ${event.title}" }, enabled = blocked == null) { Text("Redă") }
    }
}

private fun openNotificationSettings(context: Context) = context.startActivity(
    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
)
