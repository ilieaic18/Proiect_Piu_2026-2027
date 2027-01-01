package ro.solarcasa.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The events of "Scenarii demo" (Etapa 5: error cases and scenarios B). */
class DemoEventsTest {
    private fun repo(scenario: Scenario = Scenario.SunnyNoon) = HouseRepository(DemoData.house(scenario))

    private fun HouseRepository.washer(state: RunState) =
        set { h -> h.withAppliance(h.appliances.first { it.id == "washer" }.copy(state = state, scheduledAt = "12:40")) }

    private val House.washer get() = appliances.first { it.id == "washer" }
    private val House.dust get() = alerts.first { it.id == DemoData.dustAlert.id }

    private fun HouseRepository.waitForRain() =
        set { it.copy(alerts = listOf(DemoData.dustAlert.copy(status = AlertStatus.Monitored, rain = RainPhase.Waiting))) }

    @Test
    fun `a blocked event changes nothing except the message`() {
        DemoEvent.entries.forEach { event ->
            val repo = repo()
            val before = repo.house.value
            val reason = event.blocked(before) ?: return@forEach
            repo.play(event)
            assertEquals(event.name, before, repo.house.value.copy(message = before.message))
            assertEquals(event.name, reason, repo.house.value.message?.text)
        }
    }

    @Test
    fun `a scheduled appliance starts from the sun or from the grid, then ends (Sarcina 2)`() {
        val sun = repo(Scenario.CloudyMorning)
        assertNotNull(DemoEvent.SurplusStarts.blocked(sun.house.value))
        sun.washer(RunState.Scheduled)
        sun.play(DemoEvent.SurplusStarts)
        assertEquals(RunState.RunningSolar, sun.house.value.washer.state)
        assertEquals("12:41", sun.house.value.clock)

        val saved = EnergyMath.savedTodayLei(sun.house.value)
        sun.play(DemoEvent.ProgramDone)
        assertEquals(RunState.Off, sun.house.value.washer.state)
        assertEquals(saved, EnergyMath.savedTodayLei(sun.house.value), 0.01) // the savings stay after the program

        val late = repo(Scenario.CloudyMorning)
        late.washer(RunState.Scheduled)
        late.play(DemoEvent.LateStart)
        assertEquals(RunState.RunningGrid, late.house.value.washer.state)
    }

    @Test
    fun `the rain closes the alert or raises its priority (Sarcina 5, scenariul B)`() {
        val good = repo().apply { waitForRain(); play(DemoEvent.RainCame) }
        assertEquals(AlertStatus.Resolved, good.house.value.dust.status)

        val none = repo().apply { waitForRain(); play(DemoEvent.RainMissing) }
        assertEquals(RainPhase.Missing, none.house.value.dust.rain)
        assertTrue(Notice.RainMissing in none.house.value.notices)

        none.play(DemoEvent.NotRecovered)
        assertEquals(Severity.High, none.house.value.dust.severity)
        assertFalse(Notice.RainMissing in none.house.value.notices)
    }

    @Test
    fun `new alerts appear once (Sarcina 5, E1 and E2)`() {
        val repo = repo()
        repeat(2) { repo.play(DemoEvent.UnknownCause); repo.play(DemoEvent.SnowOnPanels) }
        val ids = repo.house.value.alerts.map { it.id }
        assertEquals(ids.distinct(), ids)
        assertTrue(ids.containsAll(listOf(DemoData.unknownAlert.id, DemoData.snowAlert.id)))
    }

    @Test
    fun `the battery goes down to the reserve and only the vital consumers stay on (Sarcina 6)`() {
        val repo = repo(Scenario.GridOutage)
        repo.play(DemoEvent.Battery30)
        assertEquals(30, repo.house.value.batteryPercent)
        repo.play(DemoEvent.Battery15)
        assertEquals(15, repo.house.value.batteryPercent)
        repo.play(DemoEvent.ReserveReached)
        val h = repo.house.value
        assertEquals(h.reservePercent, h.batteryPercent)
        assertEquals(h.circuits.filter { it.vital }, h.circuits.filter { it.on })
        assertTrue(h.circuits.any { it.on })
        // During the outage no appliance may promise energy from the grid ("Ce pot porni?").
        h.appliances.forEach { assertFalse(SolarAssistant.fit(it, h), "rețea" in SolarAssistant.fit(it, h)) }
        repo.play(DemoEvent.GridReturns)
        assertTrue(repo.house.value.gridReturned)
    }

    @Test
    fun `a battery event below the reserve becomes the reserve event (Sarcina 6)`() {
        val repo = repo(Scenario.GridOutage)
        repo.set { it.copy(reservePercent = 20) }
        repo.play(DemoEvent.Battery15)
        assertTrue(repo.house.value.reserveReached)
        assertEquals(20, repo.house.value.batteryPercent)
    }

    @Test
    fun `car, return home, forecast and boiler events change the house`() {
        val car = repo(Scenario.EveningCar)
        val before = car.house.value.car.percent
        car.play(DemoEvent.ChargingStarted)
        assertNotNull(car.house.value.car.charging)
        car.play(DemoEvent.LowSurplus)
        assertTrue(car.house.value.car.percent > before)
        assertNull(car.house.value.car.charging)
        assertTrue(Notice.LowSurplus in car.house.value.notices)

        val home = repo().apply { set { it.copy(profile = ProfileId.Vacation) }; play(DemoEvent.ArrivedHome) }
        assertTrue(Notice.ArrivedHome in home.house.value.notices)

        val boiler = repo().apply { set { it.copy(boilerScheduled = true) }; play(DemoEvent.BoilerVerified) }
        assertTrue(boiler.house.value.boilerVerified)

        val rules = repo().apply { play(DemoEvent.ForecastMissing) }
        val weather = rules.house.value.rules.lastOrNull { it.enabled && it.condition.startsWith("Prognoza") }
        if (weather != null) assertTrue(weather.note.orEmpty().startsWith("Azi nu s-a aplicat"))
    }

    @Test
    fun `after Mai târziu the grid works and the question stays on Acasă (Sarcina 6)`() {
        val repo = repo(Scenario.GridOutage)
        repo.set { h -> h.copy(circuits = h.circuits.map { it.copy(on = it.essential) }, emergencyApplied = true) }
        repo.play(DemoEvent.GridReturns)
        repo.set { it.withSupplyLater() }

        val later = repo.house.value
        assertFalse(later.gridDown)
        assertTrue(Notice.SupplyOff in later.notices)
        assertEquals(0.38, EnergyMath.houseLoad(later), 0.001) // only the essential circuits use energy

        val normal = later.withNormalSupply()
        assertTrue(normal.circuits.all { it.on })
        assertFalse(Notice.SupplyOff in normal.notices)

        // Nothing was off, so there is no question.
        assertTrue(DemoData.house(Scenario.GridOutage).withSupplyLater().notices.isEmpty())
    }
}
