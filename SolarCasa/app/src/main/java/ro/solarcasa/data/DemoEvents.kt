package ro.solarcasa.data

/**
 * Events that take hours or days in a real house (Etapa 5: error cases and scenarios B).
 * The presenter plays them from "Mai mult > Scenarii demo"; each one changes the house and sends the notification
 * that the user would get.
 */
enum class DemoEvent(val task: Int, val title: String, val note: String) {
    SurplusStarts(2, "12:41 – apare surplusul", "Scenariul B: aparatul programat pornește singur, din soare."),
    LateStart(2, "15:00 – tot nu este surplus", "Scenariul B, E1: aparatul pornește la limita aleasă, cu costul afișat."),
    ProgramDone(2, "Programul s-a terminat", "Confirmarea finală pentru aparatul pornit (Etapa 6, problema 3)."),
    ForecastMissing(3, "Prognoza nu este disponibilă", "E3: regula nu se aplică azi, iar aplicația spune acest lucru."),
    UnknownCause(5, "Cauză necunoscută", "E1: încredere sub 50%, trei cauze posibile."),
    SnowOnPanels(5, "Zăpadă pe panouri", "E2: cauză temporară, cu „Amintește-mi mâine dacă nu revine”."),
    RainCame(5, "A plouat, producția a revenit", "Scenariul B: alerta se închide cu +11%."),
    RainMissing(5, "Ploaia nu a venit", "Scenariul B, E2: întrebare pe „Acasă”, pierderea a ajuns la 9 lei."),
    NotRecovered(5, "Producția nu a revenit după ploaie", "Scenariul B, E1: alerta trece la prioritate ridicată."),
    Battery30(6, "Bateria a ajuns la 30%", "Notificarea promisă în modul urgență."),
    Battery15(6, "Bateria a ajuns la 15%", "A doua notificare din modul urgență."),
    ReserveReached(6, "Rezerva minimă a fost atinsă", "Scenariul B, E1: rămâne pornit doar frigiderul."),
    GridReturns(6, "Rețeaua a revenit", "Întrebarea „Restabilesc alimentarea normală?”."),
    ChargingStarted(8, "Mașina începe să se încarce din soare", "Notificarea promisă la salvarea programului."),
    LowSurplus(8, "Surplus insuficient pentru stație", "E2: doar 4 kWh încărcați; aplicația propune modul Inteligent (AI)."),
    ArrivedHome(9, "Te-ai întors mai devreme", "E2: „Ai ajuns acasă? Revin la profilul Normal?”."),
    BoilerVerified(12, "Au trecut 5 nopți cu noul program", "Verificarea rezultatului: boilerul nu mai consumă noaptea."),
}

private const val RAIN_LOSS_LEI = 9

/** The reason why the event makes no sense now, or null when it can be played. */
fun DemoEvent.blocked(h: House): String? = when (this) {
    DemoEvent.SurplusStarts, DemoEvent.LateStart ->
        "Programează întâi un aparat din „Ce pot porni?”.".takeIf { h.appliances.none { it.state == RunState.Scheduled } }
    DemoEvent.ProgramDone ->
        "Pornește întâi un aparat din „Ce pot porni?”.".takeIf { h.appliances.none { it.state == RunState.RunningSolar || it.state == RunState.RunningGrid } }
    DemoEvent.RainCame, DemoEvent.RainMissing, DemoEvent.NotRecovered ->
        "Alege întâi „Așteaptă ploaia” în alerta „Producție în scădere lentă”."
            .takeIf { h.alerts.none { it.id == DemoData.dustAlert.id && it.rain != null } }
    DemoEvent.Battery30, DemoEvent.Battery15, DemoEvent.ReserveReached, DemoEvent.GridReturns ->
        "Alege întâi momentul „Seara, 20:15 – pană de curent”.".takeIf { !h.gridDown }
    DemoEvent.ChargingStarted, DemoEvent.LowSurplus ->
        "Conectează mașina la stație (comutatorul de mai jos).".takeIf { !h.car.connected }
    DemoEvent.ArrivedHome -> "Activează întâi profilul Vacanță.".takeIf { h.profile != ProfileId.Vacation }
    DemoEvent.BoilerVerified -> "Aplică întâi programul boilerului din „Energie” > „Consumatori”.".takeIf { !h.boilerScheduled }
    else -> null
}

/** Changes the house and sends the notification of the event. A blocked event only shows its reason. */
fun HouseRepository.play(event: DemoEvent) {
    val h = house.value
    event.blocked(h)?.let { show(it); return }
    when (event) {
        DemoEvent.SurplusStarts -> {
            set { it.startScheduled(RunState.RunningSolar).copy(clock = "12:41", solarKw = 4.2, baseLoadKw = 1.2, surplusUntil = "15:30") }
            h.scheduled().forEach { push(Push(21, "${it.name} a pornit", "A pornit la 12:41 cu energie solară, cum ai cerut.", OPEN_APPLIANCES)) }
        }
        DemoEvent.LateStart -> {
            set { it.startScheduled(RunState.RunningGrid).copy(clock = "15:00") }
            h.scheduled().forEach {
                val cost = "%.2f".format(java.util.Locale.forLanguageTag("ro-RO"), it.cycleKwh * EnergyMath.PRICE_LEI_PER_KWH)
                push(Push(21, "${it.name} a pornit", "Am pornit-o la 15:00, cum ai cerut. Cost: ≈ $cost lei.", OPEN_APPLIANCES))
            }
        }
        DemoEvent.ProgramDone -> {
            val solar = h.appliances.filter { it.state == RunState.RunningSolar }
            val running = solar + h.appliances.filter { it.state == RunState.RunningGrid }
            set { house ->
                house.copy(
                    savedTodayLei = EnergyMath.savedTodayLei(house),
                    appliances = house.appliances.map { if (it in running) it.copy(state = RunState.Off, scheduledAt = null) else it },
                )
            }
            running.forEach { a ->
                val lei = "%.2f".format(java.util.Locale.forLanguageTag("ro-RO"), a.cycleKwh * EnergyMath.PRICE_LEI_PER_KWH)
                push(Push(21, "${a.name}: program terminat", if (a in solar) "100% energie solară. Ai economisit $lei lei." else "A folosit și rețeaua. Cost: ≈ $lei lei.", OPEN_APPLIANCES))
            }
        }
        DemoEvent.ForecastMissing -> {
            val rule = h.rules.lastOrNull { it.enabled && it.condition.startsWith("Prognoza") }
            val name = rule?.name ?: "Economic în zile înnorate"
            set { house -> house.copy(rules = house.rules.map { if (it.id == rule?.id) it.copy(note = "Azi nu s-a aplicat: prognoza nu a fost disponibilă.") else it }) }
            push(Push(31, "Prognoza nu este disponibilă", "Nu am putut verifica prognoza – regula „$name” nu s-a aplicat azi.", OPEN_AUTOMATIONS))
        }
        DemoEvent.UnknownCause -> addAlert(DemoData.unknownAlert)
        DemoEvent.SnowOnPanels -> addAlert(DemoData.snowAlert)
        DemoEvent.RainCame -> {
            rain(RainPhase.Recovered) { it.copy(status = AlertStatus.Resolved, statusNote = "Producția a revenit la normal (+11%).") }
            push(Push(51, "Producția a revenit la normal (+11%)", "Ploaia a curățat panourile. Nu trebuie să faci nimic.", OPEN_ALERT + "dust"))
        }
        DemoEvent.RainMissing -> {
            rain(RainPhase.Missing) { it.copy(statusNote = "Ploaia nu a venit. Pierderea a ajuns la $RAIN_LOSS_LEI lei.") }
            set { it.copy(notices = it.notices + Notice.RainMissing) }
        }
        DemoEvent.NotRecovered -> {
            rain(RainPhase.NotRecovered) {
                it.copy(
                    severity = Severity.High, status = AlertStatus.New,
                    statusNote = "A plouat, dar producția nu a revenit. Recomandăm verificarea de către service.",
                )
            }
            push(Push(52, "Producția nu a revenit după ploaie", "Praful nu este cauza. Recomandăm verificarea de către service.", OPEN_ALERT + "dust", PushChannel.Critical))
        }
        DemoEvent.Battery30 -> battery(30)
        DemoEvent.Battery15 -> battery(15)
        DemoEvent.ReserveReached -> {
            set { house ->
                house.copy(
                    batteryPercent = house.reservePercent, reserveReached = true, emergencyApplied = true, emergencyMinimized = false,
                    circuits = house.circuits.map { it.copy(on = it.vital) },
                )
            }
            push(Push(2, "Rezerva de siguranță a fost atinsă", "Bateria are ${h.reservePercent}%. Rămâne pornit doar frigiderul.", OPEN_EMERGENCY, PushChannel.Critical))
        }
        DemoEvent.GridReturns -> {
            set { it.copy(gridReturned = true, emergencyMinimized = false) }
            push(Push(2, "Rețeaua a revenit", "Restabilesc alimentarea normală?", OPEN_EMERGENCY, PushChannel.Critical))
        }
        DemoEvent.ChargingStarted -> {
            set { it.copy(clock = "10:04", car = it.car.copy(charging = "Se încarcă din soare de la 10:04, cu 2,2 kW")) }
            push(Push(81, "Mașina se încarcă din soare", "Încărcarea a pornit la 10:04. Rețeaua nu este folosită.", OPEN_GARAGE))
        }
        DemoEvent.LowSurplus -> {
            set {
                it.copy(
                    car = it.car.copy(percent = (it.car.percent + 400 / it.car.capacityKwh).coerceAtMost(100), charging = null),
                    notices = it.notices + Notice.LowSurplus,
                )
            }
            push(Push(82, "Surplus insuficient azi", "Mașina s-a încărcat doar 4 kWh. Pentru zilele următoare îți propunem modul Inteligent (AI).", OPEN_GARAGE))
        }
        DemoEvent.ArrivedHome -> {
            set { it.copy(notices = it.notices + Notice.ArrivedHome) }
            push(Push(91, "Ai ajuns acasă?", "Profilul Vacanță este activ. Revin la profilul Normal?", OPEN_HOME))
        }
        DemoEvent.BoilerVerified -> {
            set { it.copy(boilerVerified = true) }
            push(Push(121, "Boilerul nu mai consumă noaptea", "După 5 nopți cu noul program economisești ≈ 58 lei pe lună.", OPEN_BOILER))
        }
    }
}

/** Notification of a demo moment that starts from one (Etapa 5: punct de start). */
fun HouseRepository.pushFor(scenario: Scenario) {
    val h = house.value
    when (scenario) {
        Scenario.ProductionFault -> DemoData.stringAlert.let { push(Push(1, it.title, it.summary, OPEN_ALERT + it.id, PushChannel.Critical)) }
        Scenario.GridOutage ->
            push(Push(2, "Pană de curent", "Casa funcționează pe baterie (${h.batteryPercent}%).", OPEN_EMERGENCY, PushChannel.Critical))
        Scenario.LongOutage -> {
            val left = SolarAssistant.hours(EnergyMath.autonomyHours(h.batteryPercent, h.reservePercent, EnergyMath.houseLoad(h)))
            push(
                Push(
                    2, "Bateria: ${h.batteryPercent}% – $left rămase",
                    "Casa este în pană de curent de 6 ore. Funcționează doar consumatorii esențiali.", OPEN_EMERGENCY, PushChannel.Critical,
                ),
            )
        }
        Scenario.SunnyNoon, Scenario.CloudyMorning, Scenario.EveningCar -> Unit
    }
}

private fun House.scheduled() = appliances.filter { it.state == RunState.Scheduled }

private fun House.startScheduled(state: RunState) =
    copy(appliances = appliances.map { if (it.state == RunState.Scheduled) it.copy(state = state, scheduledAt = null) else it })

private fun HouseRepository.addAlert(alert: Alert) {
    set { h -> h.copy(alerts = listOf(alert) + h.alerts.filter { it.id != alert.id }) }
    show("Alertă nouă: ${alert.title}. Apasă pe clopoțel.") // medium priority: no push, so no "alert fatigue"
}

private fun HouseRepository.rain(phase: RainPhase, change: (Alert) -> Alert) = set { h ->
    val old = h.alerts.first { it.id == DemoData.dustAlert.id }
    h.withAlert(change(old).copy(rain = phase)).copy(notices = h.notices - Notice.RainMissing)
}

private fun HouseRepository.battery(percent: Int) {
    if (percent <= house.value.reservePercent) return play(DemoEvent.ReserveReached)
    set { it.copy(batteryPercent = percent) }
    val h = house.value
    val left = SolarAssistant.hours(EnergyMath.autonomyHours(percent, h.reservePercent, EnergyMath.houseLoad(h)))
    push(Push(2, "Bateria: $percent% – $left rămase", "Pana de curent continuă. Poți reduce consumul din modul urgență.", OPEN_EMERGENCY, PushChannel.Critical))
}
