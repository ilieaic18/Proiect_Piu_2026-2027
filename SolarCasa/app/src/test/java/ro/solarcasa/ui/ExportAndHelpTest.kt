package ro.solarcasa.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ro.solarcasa.data.Help
import ro.solarcasa.data.matches
import ro.solarcasa.navigation.Tab

class ExportAndHelpTest {
    @Test
    fun `CSV uses semicolons and quotes only the cells that need them`() {
        assertEquals("Luna;kWh\r\nnov;312\r\n", ReportExport.csv(listOf(listOf("Luna", "kWh"), listOf("nov", "312"))))
        assertEquals("\"a;b\";\"spune \"\"da\"\"\"\r\n", ReportExport.csv(listOf(listOf("a;b", "spune \"da\""))))
    }

    @Test
    fun `long PDF lines are wrapped at spaces and no word is lost`() {
        val text = "Boilerul a consumat mai mult deoarece încălzirea a pornit noaptea"
        val lines = ReportExport.wrap(text, 20f) { it.length.toFloat() }
        assertTrue(lines.size > 1)
        assertTrue(lines.all { it.length <= 20 })
        assertEquals(text, lines.joinToString(" "))
        assertEquals(listOf(""), ReportExport.wrap("", 20f) { it.length.toFloat() })
    }

    @Test
    fun `help covers the 12 tasks and every guide opens its own screen`() {
        assertEquals((1..12).toList(), Help.guides.map { it.task })
        Help.guides.forEach { assertNotEquals("Sarcina ${it.task}", Tab.Home, destinationOf(it.open)) }
        assertEquals(12, Help.guides.map { destinationOf(it.open) }.distinct().size)
    }

    @Test
    fun `help search ignores diacritics and capitals`() {
        assertEquals(listOf(9), Help.guides.filter { it.matches("VACANTA") }.map { it.task })
        assertTrue(Help.glossary.any { it.matches("siguranta") })
        assertTrue(Help.guides.none { it.matches("xyz") })
    }

    @Test
    fun `every term of the help chips is in the glossary`() {
        listOf(
            "kW", "kWh", "kWp", "Acoperire", "Surplus", "Rezervă minimă", "Autonomie", "Șir", "Siguranță", "Conector", "Invertor",
            "Prosumator", "Regularizare", "POD",
        ).forEach { assertEquals(it, Help.term(it).name) }
    }
}
