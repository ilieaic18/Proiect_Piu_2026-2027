package ro.solarcasa.data

/** Demo moments from the Etapa 5 scenarios. The presenter switches them in "Mai mult > Scenarii demo". */
enum class Scenario(val title: String, val clock: String) {
    SunnyNoon("Sâmbătă, 12:30 – cer senin", "12:30"),
    CloudyMorning("Marți, 09:30 – cer înnorat", "09:30"),
    ProductionFault("Miercuri, 14:00 – producție scăzută", "14:00"),
    GridOutage("Seara, 20:15 – pană de curent", "20:15"),
    EveningCar("Seara, 22:30 – mașina este în garaj", "22:30"),
    LongOutage("Noaptea, 02:15 – pană de 6 ore", "02:15"),
}

enum class Balance { Surplus, Even, Deficit }

enum class ApplianceKind { Washer, Dryer, Dishwasher, Oven }

enum class RunState { Off, RunningSolar, RunningGrid, Scheduled }

data class Appliance(
    val id: String,
    val name: String,
    val kind: ApplianceKind,
    val kw: Double,
    val runHours: Double,
    val smart: Boolean,
    val state: RunState = RunState.Off,
    val scheduledAt: String? = null,
    /** Energy of one program. The power is not constant, so this can be less than power × hours. */
    val cycleKwh: Double = kw * runHours,
)

/** A relay-controlled circuit used in emergency mode (Sarcina 6). */
data class Circuit(
    val id: String,
    val name: String,
    val room: String,
    val kw: Double,
    val essential: Boolean,
    val strictlyNeeded: Boolean = false,
    val vital: Boolean = false,
    val responds: Boolean = true,
    val on: Boolean = true,
    /** Number of earlier outages in which the family kept this circuit on (Etapa 5a, problema 4). */
    val usedBefore: Int = 0,
)

data class Rule(
    val id: String,
    val name: String,
    val condition: String,
    val action: String,
    val window: String,
    val enabled: Boolean = true,
    val byAssistant: Boolean = false,
    /** The answers from the builder. Null for the rules that came with the house. */
    val draft: RuleDraft? = null,
    val note: String? = null,
)

/** Editable rule in the "DACĂ … ATUNCI …" builder (Sarcina 3). */
data class RuleDraft(
    val condition: String? = null,
    val device: String? = null,
    val temperature: Int = 20,
    val from: String = "06:00",
    val to: String = "22:00",
    val byAssistant: Boolean = false,
    val name: String? = null,
    /** Id of the rule that the user changes, or null for a new rule. */
    val ruleId: String? = null,
)

enum class ProfileId(val title: String) { Normal("Normal"), Night("Noapte"), Vacation("Vacanță"), Eco("Economic") }

enum class Severity { High, Medium }

enum class AlertStatus(val label: String) {
    New("Nouă"), InProgress("În curs"), Monitored("Monitorizată"), Resolved("Rezolvată")
}

/** What happened after the user chose "Așteaptă ploaia" (Sarcina 5, scenariul B). */
enum class RainPhase { Waiting, Missing, NotRecovered, Recovered }

data class Alert(
    val id: String,
    val title: String,
    val summary: String,
    val severity: Severity,
    val status: AlertStatus = AlertStatus.New,
    val statusNote: String? = null,
    val rain: RainPhase? = null,
    /** Service visit that waits for the internet connection (Sarcina 5, E3). */
    val pendingSlot: String? = null,
)

enum class ChargeMode(val label: String, val explanation: String) {
    Normal("Normal", "Mașina se încarcă imediat, din orice sursă: soare, baterie sau rețea."),
    SolarOnly(
        "Doar surplus solar",
        "Mașina se încarcă doar când panourile produc mai mult decât consumă casa. Rețeaua nu este folosită.",
    ),
    Smart(
        "Inteligent (AI)",
        "Asistentul folosește soarele când există și rețeaua doar cât trebuie pentru nivelul minim.",
    ),
}

data class Car(
    val connected: Boolean = true,
    val percent: Int = 35,
    val capacityKwh: Int = 60,
    val mode: ChargeMode = ChargeMode.Normal,
    val minPercent: Int = 50,
    val minTime: String = "07:30",
    val acceptGrid: Boolean = false,
    val plan: String? = null,
    /** Text of the current charge, for example "Se încarcă din soare de la 10:04". */
    val charging: String? = null,
)

data class FamilyMember(val id: String, val name: String, val role: String, val notify: Boolean = true)

/** Preferences of the app user. The app saves them on the phone. */
data class AppSettings(
    val largeText: Boolean = false,
    val highContrast: Boolean = false,
    val reduceMotion: Boolean = false,
    val notifyAppliances: Boolean = true,
    val notifyCar: Boolean = true,
    val family: List<FamilyMember> = listOf(
        FamilyMember("andrei", "Andrei", "Administrator"),
        FamilyMember("elena", "Elena", "Administrator"),
        FamilyMember("bunica", "Bunica", "Doar notificări"),
    ),
)

/** A question or a fact that stays on "Acasă" until the user answers. */
enum class Notice { ArrivedHome, RainMissing, LowSurplus, SupplyOff }

data class ActionRecord(
    val id: Long,
    val label: String,
    val time: String,
    val undo: ((House) -> House)? = null,
    val undone: Boolean = false,
)

/** A message for the user. It is UI state: the UI shows it, then calls `messageShown`. */
data class UserMessage(val id: Long, val text: String, val undoId: Long? = null)

/** The whole state of the demo house: the single source of truth of the app. */
data class House(
    val scenario: Scenario,
    val clock: String = scenario.clock,
    val solarKw: Double,
    val baseLoadKw: Double,
    val batteryPercent: Int,
    val surplusUntil: String?,
    val dataAgeMin: Int = 0,
    /** The phone has internet. Without it, the app talks to the house on the local network. */
    val online: Boolean = true,
    val awayFromHome: Boolean = false,
    /** The system is new: less than 3 months of history and no data from last year. */
    val newSystem: Boolean = false,
    val gridDown: Boolean = false,
    /** The grid is back, but the user did not restore the normal supply yet. */
    val gridReturned: Boolean = false,
    val appliances: List<Appliance>,
    val circuits: List<Circuit>,
    val emergencyApplied: Boolean = false,
    val emergencyMinimized: Boolean = false,
    /** The last emergency command did not reach the house (Sarcina 6, scenariul B, E2). */
    val commandFailed: Boolean = false,
    val reserveReached: Boolean = false,
    val reservePercent: Int = 10,
    val seasonalReserve: Boolean = false,
    val rules: List<Rule>,
    val profile: ProfileId = ProfileId.Normal,
    val vacationUntil: String? = null,
    val alerts: List<Alert>,
    val car: Car = Car(),
    val boilerScheduled: Boolean = false,
    val boilerVerified: Boolean = false,
    val boilerFeedbackWrong: Boolean = false,
    /** Savings of today without the programs that run now. */
    val savedTodayLei: Double = 2.5,
    val tipHidden: Boolean = false,
    val notices: Set<Notice> = emptySet(),
    val settings: AppSettings = AppSettings(),
    val savedPlans: List<String> = emptyList(),
    val savedSimulations: List<String> = emptyList(),
    val prosumerReport: String? = null,
    val history: List<ActionRecord> = emptyList(),
    val message: UserMessage? = null,
)

enum class PushChannel { Critical, Info }

/** A phone notification. [open] is the screen that a tap opens; [cancelAppliance] adds the "Anulează" action. */
data class Push(
    val id: Int,
    val title: String,
    val text: String,
    val open: String,
    val channel: PushChannel = PushChannel.Info,
    val cancelAppliance: String? = null,
)
