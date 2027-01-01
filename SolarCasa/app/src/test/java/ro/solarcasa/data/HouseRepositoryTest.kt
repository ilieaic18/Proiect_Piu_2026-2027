package ro.solarcasa.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HouseRepositoryTest {
    @Test
    fun `undo from the history restores the house and marks the action`() {
        val repo = HouseRepository()
        repo.perform("Rezervă 30%", undo = { it.copy(reservePercent = 10) }) { it.copy(reservePercent = 30) }
        val id = repo.house.value.history.first().id

        repo.undo(id)
        assertEquals(10, repo.house.value.reservePercent)
        assertTrue(repo.house.value.history.first().undone)

        repo.set { it.copy(reservePercent = 40) }
        repo.undo(id) // a second undo changes nothing
        assertEquals(40, repo.house.value.reservePercent)
    }

    @Test
    fun `a demo scenario keeps the history and the car (Scenarii demo)`() {
        val repo = HouseRepository()
        repo.perform("Acțiune") { it }
        repo.set { it.copy(car = it.car.copy(connected = false)) }

        repo.loadScenario(Scenario.LongOutage)
        val h = repo.house.value
        assertEquals(1, h.history.size)
        assertFalse(h.car.connected)
        assertTrue(h.gridDown)
        assertFalse(h.emergencyMinimized)
    }

    @Test
    fun `long outage keeps only the essentials on, about 2 hours left (Sarcina 6, scenariul B)`() {
        val h = DemoData.house(Scenario.LongOutage)
        assertEquals(18, h.batteryPercent)
        assertEquals(h.circuits.filter { it.essential }, h.circuits.filter { it.on })
        assertEquals(2.1, EnergyMath.autonomyHours(h.batteryPercent, h.reservePercent, EnergyMath.houseLoad(h)), 0.1)

        // "Doar strictul necesar" gives the ≈ 3 hours that it promises: the oven was off and stays off.
        val strict = h.withCircuits(h.circuits.associate { it.id to it.strictlyNeeded })
        assertEquals(strict.circuits.filter { it.strictlyNeeded }, strict.circuits.filter { it.on })
        assertEquals(3.0, EnergyMath.autonomyHours(strict.batteryPercent, strict.reservePercent, EnergyMath.houseLoad(strict)), 0.1)
        // An oven that is on stays on, because its relay does not answer (E1).
        val evening = DemoData.house(Scenario.GridOutage)
        assertTrue(evening.withCircuits(evening.circuits.associate { it.id to it.essential }).circuits.first { it.id == "oven" }.on)
    }

    @Test
    fun `a service request without internet is sent when the connection returns (Sarcina 5, E3)`() {
        val repo = HouseRepository(DemoData.house(Scenario.ProductionFault))
        val alert = repo.house.value.alerts.first()
        repo.setOnline(false)
        repo.set { it.withAlert(alert.copy(pendingSlot = "mâine, 9:00 – 12:00")) }
        assertEquals("mâine, 9:00 – 12:00", repo.house.value.alerts.first().pendingSlot)

        repo.setOnline(true)
        assertEquals(null, repo.house.value.alerts.first().pendingSlot)
        assertTrue(repo.house.value.alerts.first().statusNote.orEmpty().contains("mâine, 9:00 – 12:00"))
    }

    @Test
    fun `a scheduled appliance can be cancelled and the cancel can be undone (Sarcina 2)`() {
        val repo = HouseRepository()
        val washer = repo.house.value.appliances.first { it.id == "washer" }
        repo.set { it.withAppliance(washer.copy(state = RunState.Scheduled, scheduledAt = "12:40")) }

        repo.cancelSchedule("washer")
        assertEquals(RunState.Off, repo.house.value.appliances.first { it.id == "washer" }.state)
        repo.undo(repo.house.value.history.first().id)
        assertEquals("12:40", repo.house.value.appliances.first { it.id == "washer" }.scheduledAt)

        repo.cancelSchedule("oven") // not scheduled: nothing happens
        assertEquals(1, repo.house.value.history.size)
    }

    @Test
    fun `the family chooses the essential consumers and a new outage keeps the choice (Sarcina 6)`() {
        val repo = HouseRepository()
        val ids = repo.house.value.circuits.take(2).map { it.id }.toSet()
        repo.set { it.withEssentials(ids) }
        repo.loadScenario(Scenario.LongOutage)
        assertEquals(ids, repo.house.value.circuits.filter { it.on }.map { it.id }.toSet())
    }
}
