package ro.solarcasa.ui.more

import androidx.compose.foundation.clickable
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import ro.solarcasa.R
import ro.solarcasa.data.Help
import ro.solarcasa.data.matches
import ro.solarcasa.ui.components.InfoCard
import ro.solarcasa.ui.components.ScreenScaffold

/** "Ajutor": short guides for the 12 tasks, each with a button that opens the screen, and a glossary with search. */
@Composable
fun HelpScreen(onOpen: (String) -> Unit, onBack: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    var openGuide by rememberSaveable { mutableStateOf<Int?>(null) }
    ScreenScaffold("Ajutor", onBack = onBack) {
        OutlinedTextField(
            query, { query = it }, Modifier.fillMaxWidth(),
            label = { Text("Caută: baterie, kWh, vacanță…") },
            singleLine = true,
            trailingIcon = {
                if (query.isNotEmpty()) IconButton({ query = "" }) { Icon(painterResource(R.drawable.ic_close), contentDescription = "Șterge căutarea") }
            },
        )
        val guides = Help.guides.filter { it.matches(query) }
        val terms = Help.glossary.filter { it.matches(query) }
        PrimaryTabRow(selectedTabIndex = tab) {
            Tab(tab == 0, { tab = 0 }, text = { Text("Cum fac… (${guides.size})") })
            Tab(tab == 1, { tab = 1 }, text = { Text("Cuvinte (${terms.size})") })
        }
        if (tab == 0) {
            if (guides.isEmpty()) Text("Niciun ghid pentru „$query”. Caută în fila „Cuvinte” sau întreabă asistentul.")
            guides.forEach { g ->
                val open = openGuide == g.task
                InfoCard(
                    Modifier.clickable(role = Role.Button, onClickLabel = if (open) "Închide ghidul" else "Deschide ghidul") {
                        openGuide = if (open) null else g.task
                    },
                    title = g.title,
                    icon = R.drawable.ic_checklist,
                ) {
                    if (open) {
                        g.steps.forEachIndexed { i, s -> Text("${i + 1}. $s", style = MaterialTheme.typography.bodyLarge) }
                        Button({ onOpen(g.open) }) { Text("Deschide ecranul") }
                    }
                }
            }
        } else {
            if (terms.isEmpty()) Text("Niciun cuvânt pentru „$query”. Întreabă asistentul.")
            terms.forEach { t -> InfoCard(title = t.name) { Text(t.explanation, style = MaterialTheme.typography.bodyLarge) } }
        }
    }
}
