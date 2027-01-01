package ro.solarcasa.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicLong

/**
 * Data layer: the single source of truth for the demo house.
 * In a real app this class would read the inverter, the battery and the smart relays.
 */
class HouseRepository(initial: House = DemoData.house(Scenario.SunnyNoon)) {
    private val state = MutableStateFlow(initial)
    private val ids = AtomicLong(1)

    val house: StateFlow<House> = state.asStateFlow()

    private val pushFlow = MutableSharedFlow<Push>(extraBufferCapacity = 16)

    /** Phone notifications. The application shows them; the data layer does not know Android. */
    val pushes: SharedFlow<Push> = pushFlow.asSharedFlow()

    fun push(push: Push) {
        pushFlow.tryEmit(push)
    }

    /** Changes the house without a history entry (form edits, navigation-only state). */
    fun set(change: (House) -> House) = state.update(change)

    /**
     * Runs a user action. The action goes to "Istoric acțiuni"; with [undo] it can be undone
     * from the message ("Anulează") or from the history.
     */
    fun perform(label: String, message: String? = label, undo: ((House) -> House)? = null, change: (House) -> House) {
        val id = ids.getAndIncrement()
        state.update { h ->
            change(h).copy(
                history = listOf(ActionRecord(id, label, h.clock, undo)) + h.history,
                message = message?.let { UserMessage(id, it, undoId = id.takeIf { undo != null }) },
            )
        }
    }

    fun undo(actionId: Long) = state.update { h ->
        val record = h.history.find { it.id == actionId && !it.undone } ?: return@update h
        val undo = record.undo ?: return@update h
        undo(h).copy(
            history = h.history.map { if (it.id == actionId) it.copy(undone = true) else it },
            message = UserMessage(ids.getAndIncrement(), "Anulat: ${record.label}"),
        )
    }

    /** Stops an appliance that waits for its start. "Anulează" in the notification calls this too. */
    fun cancelSchedule(applianceId: String) {
        val a = house.value.appliances.firstOrNull { it.id == applianceId && it.state == RunState.Scheduled } ?: return
        perform("Programarea a fost anulată: ${a.name}", undo = { it.withAppliance(a) }) {
            it.withAppliance(a.copy(state = RunState.Off, scheduledAt = null))
        }
    }

    /** Sends the service requests that waited for the connection (Sarcina 5, E3). */
    fun setOnline(online: Boolean) {
        val waiting = house.value.alerts.filter { it.pendingSlot != null }
        state.update { h ->
            h.copy(
                online = online,
                commandFailed = h.commandFailed && !online,
                alerts = if (!online) h.alerts else h.alerts.map {
                    if (it.pendingSlot == null) it
                    else it.copy(statusNote = "Service programat: ${it.pendingSlot}", pendingSlot = null)
                },
            )
        }
        if (online) waiting.forEach {
            push(Push(12, "Cererea de service a fost trimisă", "Service programat: ${it.pendingSlot}.", OPEN_ALERT + it.id))
        }
    }

    fun show(text: String) = state.update { it.copy(message = UserMessage(ids.getAndIncrement(), text)) }

    fun messageShown(id: Long) = state.update { if (it.message?.id == id) it.copy(message = null) else it }

    /** Loads a demo moment and keeps the user's own settings and history. */
    fun loadScenario(scenario: Scenario) = state.update { old ->
        DemoData.house(scenario).copy(
            rules = old.rules,
            reservePercent = old.reservePercent,
            seasonalReserve = old.seasonalReserve,
            car = old.car,
            savedPlans = old.savedPlans,
            savedSimulations = old.savedSimulations,
            prosumerReport = old.prosumerReport,
            history = old.history,
            settings = old.settings,
            online = old.online,
            newSystem = old.newSystem,
            // The battery stays above the reserve that the user chose, so the time left is never zero.
            batteryPercent = DemoData.house(scenario).batteryPercent.coerceAtLeast(old.reservePercent + 8),
            boilerScheduled = old.boilerScheduled,
            boilerVerified = old.boilerVerified,
            boilerFeedbackWrong = old.boilerFeedbackWrong,
        ).withEssentials(old.circuits.filter { it.essential }.map { it.id }.toSet())
    }

    /** Maps the house to the UI state of one screen (see 02_architecture_recommendations). */
    fun <T> uiState(scope: CoroutineScope, map: (House) -> T): StateFlow<T> =
        house.map(map).stateIn(scope, SharingStarted.WhileSubscribed(5_000), map(house.value))
}

/** Values of [Push.open]: the screens that a notification can open. */
const val OPEN_EMERGENCY = "emergency"
const val OPEN_ALERT = "alert:"
const val OPEN_APPLIANCES = "appliances"
const val OPEN_AUTOMATIONS = "automations"
const val OPEN_GARAGE = "garage"
const val OPEN_BOILER = "boiler"
const val OPEN_HOME = "home"

fun House.withAppliance(a: Appliance) = copy(appliances = appliances.map { if (it.id == a.id) a else it })

fun House.withAlert(a: Alert) = copy(alerts = alerts.map { if (it.id == a.id) a else it })

/** The grid works again and all the consumers are on. */
fun House.withNormalSupply() = copy(
    gridDown = false, gridReturned = false, awayFromHome = false, reserveReached = false, commandFailed = false, emergencyApplied = false,
    baseLoadKw = 2.1, circuits = circuits.map { it.copy(on = true) }, notices = notices - Notice.SupplyOff,
)

/** The grid works again, but the user keeps the consumers off for now. "Acasă" keeps the question. */
fun House.withSupplyLater() = withNormalSupply().let {
    if (circuits.all { c -> c.on }) it else it.copy(circuits = circuits, notices = it.notices + Notice.SupplyOff)
}

/** Applies the selection of the emergency mode. A relay that does not answer cannot turn its circuit off (Sarcina 6, E1). */
fun House.withCircuits(selected: Map<String, Boolean>) = copy(
    circuits = circuits.map { it.copy(on = selected.getValue(it.id) || (it.on && !it.responds)) },
)

/** The family chooses the essential consumers before an outage (Etapa 5, sarcina 6: "configurată anterior"). */
fun House.withEssentials(ids: Set<String>) = copy(
    circuits = circuits.map { it.copy(essential = it.id in ids, on = if (scenario == Scenario.LongOutage) it.id in ids else it.on) },
)
