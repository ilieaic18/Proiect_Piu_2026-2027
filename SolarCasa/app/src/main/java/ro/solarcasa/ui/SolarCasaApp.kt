package ro.solarcasa.ui

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.window.core.layout.WindowSizeClass.Companion.WIDTH_DP_EXPANDED_LOWER_BOUND
import ro.solarcasa.R
import ro.solarcasa.data.AlertStatus
import ro.solarcasa.data.HouseRepository
import ro.solarcasa.data.OPEN_ALERT
import ro.solarcasa.data.OPEN_APPLIANCES
import ro.solarcasa.data.OPEN_AUTOMATIONS
import ro.solarcasa.data.OPEN_BOILER
import ro.solarcasa.data.OPEN_EMERGENCY
import ro.solarcasa.data.OPEN_GARAGE
import ro.solarcasa.data.ProfileId
import ro.solarcasa.data.UserMessage
import ro.solarcasa.navigation.AlertDetail
import ro.solarcasa.navigation.Alerts
import ro.solarcasa.navigation.Appliances
import ro.solarcasa.navigation.AppSettingsRoute
import ro.solarcasa.navigation.BatterySettings
import ro.solarcasa.navigation.ConsumerDetail
import ro.solarcasa.navigation.Consumers
import ro.solarcasa.navigation.DemoScenarios
import ro.solarcasa.navigation.Essentials
import ro.solarcasa.navigation.Garage
import ro.solarcasa.navigation.HelpCenter
import ro.solarcasa.navigation.History
import ro.solarcasa.navigation.Navigator
import ro.solarcasa.navigation.ProfileDetail
import ro.solarcasa.navigation.ProsumerReport
import ro.solarcasa.navigation.RuleBuilder
import ro.solarcasa.navigation.ServiceRequest
import ro.solarcasa.navigation.Simulations
import ro.solarcasa.navigation.Tab
import ro.solarcasa.ui.alerts.AlertDetailScreen
import ro.solarcasa.ui.alerts.AlertsScreen
import ro.solarcasa.ui.alerts.ServiceRequestScreen
import ro.solarcasa.ui.assistant.AssistantSheet
import ro.solarcasa.ui.automations.AutomationsScreen
import ro.solarcasa.ui.automations.ProfileDetailScreen
import ro.solarcasa.ui.automations.RuleBuilderScreen
import ro.solarcasa.ui.components.LocalTopBarActions
import ro.solarcasa.ui.emergency.EmergencyScreen
import ro.solarcasa.ui.energy.BatterySettingsScreen
import ro.solarcasa.ui.energy.ConsumerDetailScreen
import ro.solarcasa.ui.energy.ConsumersScreen
import ro.solarcasa.ui.energy.EnergyScreen
import ro.solarcasa.ui.garage.GarageScreen
import ro.solarcasa.ui.home.AppliancesScreen
import ro.solarcasa.ui.home.HomeScreen
import ro.solarcasa.ui.more.DemoScreen
import ro.solarcasa.ui.more.EssentialsScreen
import ro.solarcasa.ui.more.HelpScreen
import ro.solarcasa.ui.more.HistoryScreen
import ro.solarcasa.ui.more.MoreScreen
import ro.solarcasa.ui.more.SettingsScreen
import ro.solarcasa.ui.planning.PlanningScreen
import ro.solarcasa.ui.planning.SimulationsScreen
import ro.solarcasa.ui.prosumer.ProsumerReportScreen
import ro.solarcasa.ui.prosumer.ProsumerScreen
import ro.solarcasa.ui.reports.ReportsScreen
import ro.solarcasa.ui.theme.EmergencyColors

class AppViewModel(private val repository: HouseRepository) : ViewModel() {
    data class UiState(val newAlerts: Int, val message: UserMessage?, val emergency: Boolean)

    val uiState = repository.uiState(viewModelScope) { h ->
        UiState(h.alerts.count { it.status == AlertStatus.New }, h.message, h.gridDown && !h.emergencyMinimized)
    }

    fun messageShown(id: Long) = repository.messageShown(id)
    fun undo(actionId: Long) = repository.undo(actionId)
    fun openEmergency() = repository.set { it.copy(emergencyMinimized = false) }
}

@Composable
fun SolarCasaApp(openRequest: String?, onOpenHandled: () -> Unit) {
    val navigator: Navigator = viewModel()
    val app = screenViewModel { AppViewModel(it) }
    val ui by app.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var assistantOpen by rememberSaveable { mutableStateOf(false) }
    val wide = currentWindowAdaptiveInfo().windowSizeClass.isWidthAtLeastBreakpoint(WIDTH_DP_EXPANDED_LOWER_BOUND)

    // User messages are state: show, then report them as shown (02_architecture_recommendations).
    LaunchedEffect(ui.message) {
        val message = ui.message ?: return@LaunchedEffect
        val result = snackbar.showSnackbar(
            message.text,
            actionLabel = if (message.undoId != null) "Anulează" else null,
            duration = if (message.undoId != null) SnackbarDuration.Long else SnackbarDuration.Short,
        )
        if (result == SnackbarResult.ActionPerformed) message.undoId?.let(app::undo)
        app.messageShown(message.id)
    }

    LaunchedEffect(openRequest) {
        when {
            openRequest == null -> return@LaunchedEffect
            openRequest == OPEN_EMERGENCY -> app.openEmergency()
            else -> navigator.open(openRequest)
        }
        onOpenHandled()
    }

    if (ui.emergency) {
        // Emergency mode replaces the whole app: no navigation bar, so no accidental exit (Etapa 6).
        MaterialTheme(colorScheme = EmergencyColors) {
            Box(Modifier.fillMaxSize()) {
                EmergencyScreen()
                SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 140.dp)) // above the pinned confirmation
            }
        }
        return
    }

    val topBarActions: @Composable RowScope.() -> Unit = {
        IconButton({ navigator.navigate(HelpCenter) }) { Icon(painterResource(R.drawable.ic_help), contentDescription = "Ajutor") }
        AlertsBell(ui.newAlerts) { navigator.navigate(Alerts) }
    }
    CompositionLocalProvider(LocalTopBarActions provides topBarActions) {
        NavigationSuiteScaffold(
            navigationSuiteItems = {
                Tab.entries.filter { wide || !it.wideOnly }.forEach { tab ->
                    item(
                        selected = tab == navigator.currentTab || (!wide && tab == Tab.More && navigator.currentTab.wideOnly),
                        onClick = { navigator.selectTab(tab) },
                        icon = { Icon(painterResource(tab.icon), contentDescription = null) },
                        label = {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                // Large text must not cut "Automatizări".
                                val size = LocalTextStyle.current.fontSize
                                Text(tab.label, maxLines = 1, autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = size))
                                if (wide && tab.hint != null) Text(tab.hint, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                        },
                    )
                }
            },
        ) {
            // The full label of the assistant button hides while the user scrolls down, so it does not cover the content.
            var scrolledDown by remember(navigator.backStack.lastOrNull()) { mutableStateOf(false) }
            val scrollWatcher = remember(navigator.backStack.lastOrNull()) {
                object : NestedScrollConnection {
                    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                        if (consumed.y != 0f) scrolledDown = consumed.y < 0
                        return Offset.Zero
                    }
                }
            }
            Box(Modifier.fillMaxSize().nestedScroll(scrollWatcher)) {
                NavDisplay(
                    backStack = navigator.backStack,
                    onBack = { navigator.back() },
                    entryDecorators = listOf(
                        rememberSaveableStateHolderNavEntryDecorator(),
                        rememberViewModelStoreNavEntryDecorator(),
                    ),
                    entryProvider = { key -> NavEntry(key) { Destination(it, navigator, wide) } },
                )
                // Full label on "Acasă"; on the other screens only the icon, so it does not cover the buttons (Etapa 8).
                // The demo screen is only for the presenter; there the button would cover the "Redă" buttons.
                if (navigator.backStack.lastOrNull() != DemoScenarios) ExtendedFloatingActionButton(
                    onClick = { assistantOpen = true },
                    expanded = navigator.backStack.lastOrNull() == Tab.Home && !scrolledDown,
                    icon = { Icon(painterResource(R.drawable.ic_auto_awesome), contentDescription = "Întreabă asistentul") },
                    text = { Text("Întreabă asistentul") },
                    modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
                )
                SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 80.dp))
            }
        }
    }

    if (assistantOpen) {
        AssistantSheet(
            onDismiss = { assistantOpen = false },
            onEditRule = { draft ->
                assistantOpen = false
                navigator.selectTab(Tab.Automations)
                navigator.navigate(RuleBuilder(draft))
            },
        )
    }
}

@Composable
private fun AlertsBell(count: Int, onClick: () -> Unit) {
    IconButton(onClick) {
        BadgedBox(badge = { if (count > 0) Badge { Text("$count") } }) {
            Icon(painterResource(R.drawable.ic_notifications), contentDescription = if (count > 0) "Alerte, $count noi" else "Alerte")
        }
    }
}

/** The tab or the screen of a key: from a notification (Push.open) or from a guide in "Ajutor" (Help.Guide.open). */
internal fun destinationOf(key: String): Any = when {
    key.startsWith(OPEN_ALERT) -> AlertDetail(key.removePrefix(OPEN_ALERT))
    else -> when (key) {
        "planning" -> Tab.Planning
        "reports" -> Tab.Reports
        OPEN_AUTOMATIONS -> Tab.Automations
        OPEN_APPLIANCES -> Appliances
        "rule" -> RuleBuilder()
        "alerts" -> Alerts
        "essentials" -> Essentials
        "report" -> ProsumerReport
        OPEN_GARAGE -> Garage
        "vacation" -> ProfileDetail(ProfileId.Vacation)
        "simulations" -> Simulations
        "battery" -> BatterySettings
        "consumers" -> Consumers
        OPEN_BOILER -> ConsumerDetail("boiler")
        else -> Tab.Home
    }
}

private fun Navigator.open(key: String) {
    val destination = destinationOf(key)
    if (destination is Tab) return selectTab(destination)
    if (destination is AlertDetail) selectTab(Tab.Home) // "Înapoi" from an alert always goes to "Acasă"
    navigate(destination)
}

/** Maps a back stack key to its screen. */
@Composable
private fun Destination(key: Any, nav: Navigator, wide: Boolean) {
    val back = nav::back
    val open: (Any) -> Unit = nav::navigate
    val backIfHidden = if (wide) null else back // Planning and Prosumer are in "Mai mult" on phones
    when (key) {
        Tab.Home -> HomeScreen(open)
        Tab.Energy -> EnergyScreen(open)
        Tab.Automations -> AutomationsScreen(open)
        Tab.Reports -> ReportsScreen(open)
        Tab.Planning -> PlanningScreen(open, backIfHidden)
        Tab.Prosumer -> ProsumerScreen(open, backIfHidden)
        Tab.More -> MoreScreen(open, nav::selectTab)
        Appliances -> AppliancesScreen(back)
        BatterySettings -> BatterySettingsScreen(back)
        is ConsumerDetail -> ConsumerDetailScreen(key.id, back)
        Consumers -> ConsumersScreen(open, back)
        HelpCenter -> HelpScreen(nav::open, back)
        AppSettingsRoute -> SettingsScreen(open, back)
        Essentials -> EssentialsScreen(back)
        is RuleBuilder -> RuleBuilderScreen(key.draft, back)
        is ProfileDetail -> ProfileDetailScreen(key.id, back)
        Alerts -> AlertsScreen(open, back)
        is AlertDetail -> AlertDetailScreen(key.id, open, back)
        is ServiceRequest -> ServiceRequestScreen(key.alertId, back)
        Garage -> GarageScreen(back)
        Simulations -> SimulationsScreen(back)
        ProsumerReport -> ProsumerReportScreen(back)
        History -> HistoryScreen(back)
        DemoScenarios -> DemoScreen(back)
        else -> error("Ecran necunoscut: $key")
    }
}
