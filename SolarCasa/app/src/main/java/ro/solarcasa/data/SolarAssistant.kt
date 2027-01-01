package ro.solarcasa.data

import java.text.Normalizer
import kotlin.math.roundToInt

/**
 * Simulated AI ("Asistentul Solar"). It works offline on the demo data.
 * Design rule (Microsoft HAX G2, G9, G11): every answer shows why, with a confidence level,
 * and nothing runs without the user's confirmation.
 */
object SolarAssistant {
    const val CLOUDY_CONDITION = "Prognoza pentru mâine: zi înnorată (mai puțin de o treime din producția normală)"
    const val RAIN_CONDITION = "Prognoza pentru mâine: ploaie"
    const val COLD_CONDITION = "Temperatura exterioară sub 0\u00A0°C"
    const val HEAT_PUMP = "Pompa de căldură (split living)"

    data class Tip(val title: String, val text: String, val why: String)

    fun homeTip(h: House): Tip {
        val surplus = EnergyMath.surplusKw(h)
        val washer = h.appliances.first { it.id == "washer" }
        return when {
            h.gridDown -> Tip("Mod urgență", "Casa funcționează pe baterie.", "Rețeaua nu răspunde de la 20:15.")
            h.profile == ProfileId.Vacation -> Tip(
                "Casa este în modul Vacanță",
                if (surplus > 0.3) "Surplusul de ${fmt(surplus)} kW se vinde în rețea. Nu trebuie să faci nimic."
                else "Casa folosește doar ${fmt(EnergyMath.houseLoad(h))} kW. Nu trebuie să faci nimic.",
                "Profilul Vacanță oprește boilerul și prizele neesențiale. Alarma și frigiderul rămân pornite.",
            )
            surplus >= washer.kw && washer.state == RunState.Off -> Tip(
                "Poți porni mașina de spălat",
                "Acum e momentul bun pentru aparatele mari. Surplusul de ${fmt(surplus)} kW mai durează ≈ 3 ore " +
                    "(prognoză: senin până la ${h.surplusUntil}).",
                "Prognoza meteo pentru Cluj-Napoca: senin până la ${h.surplusUntil} (încredere 86%). " +
                    "Consumul casei la această oră este ${fmt(EnergyMath.houseLoad(h))} kW, ca în ultimele 4 sâmbete.",
            )
            surplus > 0.3 -> Tip(
                "Ai surplus",
                "Produci cu ${fmt(surplus)} kW mai mult decât consumi. Bateria se încarcă.",
                "Măsurătorile invertorului din ultimul minut.",
            )
            h.solarKw == 0.0 -> Tip(
                "Cel mai bun moment: mâine, 12:30 – 14:30",
                "Acum panourile nu produc. Mâine la prânz energia pentru aparatele mari este gratuită.",
                "Prognoza meteo pentru mâine: soare între 10:00 și 15:30 (încredere 71%).",
            )
            else -> Tip(
                "Cel mai bun moment azi: 12:30 – 14:30",
                "Acum consumi mai mult decât produci. Între 12:30 și 14:30 energia pentru aparatele mari este gratuită.",
                "Prognoza meteo arată soare între 12:00 și 15:00 (încredere 71%).",
            )
        }
    }

    /** The appliance that fits first; a second one can fit too, but not at the same time (Etapa 5, sarcina 2). */
    fun firstFit(appliances: List<Appliance>, surplusKw: Double): Appliance? =
        appliances.firstOrNull { it.state == RunState.Off && it.smart && surplusKw >= it.kw }

    /** During an outage only the battery is left, and it is kept for the house (Sarcina 6). */
    fun needsGridInOutage(a: Appliance, h: House): Boolean = h.gridDown && EnergyMath.surplusKw(h) < a.kw

    /** "Ce pot porni?": how an appliance fits in the current surplus. */
    fun fit(a: Appliance, h: House, first: Appliance? = null): String {
        val surplusKw = EnergyMath.surplusKw(h)
        return when {
            needsGridInOutage(a, h) -> "pană de curent: cu aparatul pornit, bateria ar ține doar " +
                hours(EnergyMath.autonomyHours(h.batteryPercent, h.reservePercent, EnergyMath.houseLoad(h) + a.kw))
            surplusKw >= a.kw && first != null && first.id != a.id && surplusKw < first.kw + a.kw -> "încape și el, dar nu simultan"
            surplusKw >= a.kw -> "încape în surplus ✓"
            surplusKw > 0.3 -> "parțial din rețea (≈ ${fmt((1 - surplusKw / a.kw) * a.cycleKwh * EnergyMath.PRICE_LEI_PER_KWH)} lei)"
            else -> "acum ar folosi rețeaua (≈ ${fmt(a.cycleKwh * EnergyMath.PRICE_LEI_PER_KWH)} lei)"
        }
    }

    /** Tomorrow's forecast: sun from 10:00, ≈ 22 kWh of surplus until 15:00 (demo data). */
    private const val TOMORROW_SURPLUS_KWH = 22.0

    fun carPlan(c: Car) = EnergyMath.carPlan(
        c.copy(acceptGrid = c.acceptGrid || c.mode == ChargeMode.Smart), TOMORROW_SURPLUS_KWH, sunStartsAfterMinTime = c.minTime < "10:00",
    )

    /** What the station will do with the settings of [c]. */
    fun carPlanText(c: Car): String {
        val p = carPlan(c)
        return when {
            c.mode == ChargeMode.Normal -> "Mașina se încarcă acum, din orice sursă."
            c.mode == ChargeMode.Smart || c.acceptGrid ->
                "Până la ${c.minTime} mașina ajunge la ${c.minPercent.coerceAtLeast(c.percent)}% (≈ ${p.gridCostLei.roundToInt()} lei din rețea), " +
                    "apoi se încarcă din soare până la ${p.finalPercent}%."
            else -> "Mașina se va încărca mâine între ~10:00 și ~15:00, estimat până la ${p.finalPercent}%. Te anunțăm când pornește încărcarea."
        }
    }

    /** A comparison from daily life for a power value (Etapa 5, 2.4: "echivalente ușor de înțeles"). */
    fun equivalent(kw: Double): String = when {
        kw >= 3.5 -> "cât un cuptor electric pornit"
        kw >= 2.0 -> "cât mașina de spălat pornită"
        kw >= 1.2 -> "cât un aspirator pornit"
        kw >= 0.5 -> "cât un cuptor cu microunde pe treapta mică"
        else -> "cât televizorul și luminile"
    }

    sealed interface Reply {
        data class Draft(val draft: RuleDraft, val summary: String) : Reply
        data class Clarify(val question: String, val options: List<String>) : Reply
        data class Answer(val text: String) : Reply
    }

    /** Interprets a text or voice command. A rule is only proposed, never saved directly. */
    fun interpret(command: String, h: House): Reply {
        val c = plain(command)
        val temperature = Regex("""(\d{2})\s*(°|grade)""").find(c)?.groupValues?.get(1)?.toInt() ?: 20
        fun draft(condition: String) = RuleDraft(condition, HEAT_PUMP, temperature, byAssistant = true).let {
            Reply.Draft(it, "DACĂ ${it.condition} ATUNCI ${it.device} → mod economic (${it.temperature}\u00A0°C), ${it.from} – ${it.to}")
        }
        return when {
            "vecin" in c -> Reply.Answer(
                "Nu pot folosi energia altei case. Pot crea o regulă care păstrează bateria ta pentru zilele înnorate.",
            )
            "urat" in c -> Reply.Clarify(
                "Te referi la cer înnorat, ploaie sau temperatură scăzută?",
                listOf("Cer înnorat", "Ploaie", "Temperatură scăzută"),
            )
            "economi" in c && ("azi" in c || "cat" in c) -> Reply.Answer(
                "Azi ai economisit ${"%.2f".format(java.util.Locale.forLanguageTag("ro-RO"), EnergyMath.savedTodayLei(h))} lei: " +
                    "energia panourilor a înlocuit energia cumpărată din rețea.",
            )
            "vacanta" in c || "plec" in c -> Reply.Answer(
                "Pentru o plecare folosește profilul Vacanță: „Automatizări” > „Profiluri” > „Vacanță”. " +
                    "Îți arată ce se oprește, ce rămâne pornit și cât economisești.",
            )
            listOf("innorat", "nor").any { it in c } -> draft(CLOUDY_CONDITION)
            "ploaie" in c || "ploua" in c -> draft(RAIN_CONDITION)
            "frig" in c || "inghet" in c -> draft(COLD_CONDITION)
            "pornesc" in c || "pot porni" in c -> Reply.Answer(h.appliances.joinToString("\n") { "${it.name}: ${fit(it, h)}" })
            "baterie" in c || "bateria" in c -> {
                val hours = EnergyMath.autonomyHours(h.batteryPercent, h.reservePercent, EnergyMath.houseLoad(h))
                Reply.Answer("Bateria are ${h.batteryPercent}%. La consumul actual ajunge pentru ${hours(hours)}.")
            }
            else -> Reply.Answer(
                "Pot crea reguli (de exemplu: „Când mâine e înnorat, pune încălzirea pe economic”), " +
                    "îți pot spune ce aparate poți porni sau cât mai ține bateria.",
            )
        }
    }

    fun clarified(option: String, h: House): Reply = interpret(
        when (option) {
            "Ploaie" -> "ploaie"
            "Temperatură scăzută" -> "frig"
            else -> "innorat"
        },
        h,
    )

    /** A possible cause with its verification step. */
    data class Cause(val text: String, val confidence: Int, val step: String)

    /** Several [causes], ordered by probability, mean that no cause reaches 50% confidence. */
    data class Diagnosis(val causes: List<Cause>, val steps: List<String>) {
        val sure = causes.first().confidence >= 50
        val cause = causes.first().text
        val confidence = causes.first().confidence
    }

    fun diagnosis(alertId: String): Diagnosis = when (alertId) {
        "string2" -> Diagnosis(
            listOf(
                Cause(
                    "Panourile din șirul 2 produc 0 W de la ora 10:12. Șirul 1 funcționează normal. " +
                        "Posibil: siguranță declanșată sau conector defect.",
                    82, "",
                ),
            ),
            listOf(
                "Verifică siguranța de curent continuu din tabloul invertorului (vezi schița).",
                "Dacă problema persistă, contactează service-ul.",
            ),
        )
        "unknown" -> Diagnosis(
            listOf(
                Cause("Umbră nouă pe panouri (copac, antenă, schelă)", 41, "Uită-te la acoperiș între 11:00 și 13:00. Caută o umbră pe panouri."),
                Cause("Conector slăbit la invertor", 33, "Verifică dacă pe ecranul invertorului apare un mesaj. Nu desface conectorii."),
                Cause("Senzorul de măsură transmite valori greșite", 26, "Oprește și pornește routerul, apoi așteaptă 15 minute."),
            ),
            listOf("Verifică pe rând cauzele de mai sus, începând cu prima.", "Dacă nu găsești cauza, contactează service-ul."),
        )
        "snow" -> Diagnosis(
            listOf(Cause("Cauză probabilă: zăpadă pe panouri. Producția ar trebui să revină după topire.", 88, "")),
            listOf("Așteaptă topirea zăpezii (prognoză: +3\u00A0°C mâine la prânz).", "Nu urca pe acoperiș. Zăpada nu strică panourile."),
        )
        else -> Diagnosis(
            listOf(Cause("Praf pe panouri. Nu a plouat de 36 de zile, iar producția scade la fel pe ambele șiruri.", 74, "")),
            listOf("Așteaptă ploaia prognozată peste 2 zile (pierdere estimată: 6 lei).", "Sau programează curățarea (≈ 250 lei)."),
        )
    }

    /** "De ce a crescut?" (Sarcina 4). The percentages come from the demo data, so they match the charts. */
    fun reportExplanation(): String {
        val solar = ((DemoData.production(10) / DemoData.production(9) - 1) * 100).roundToInt()
        fun change(id: String) = DemoData.consumers.first { it.id == id }.changePercent
        return "Principalele cauze: producția solară a fost cu ${-solar}% mai mică (zile mai scurte, 9 zile înnorate) " +
            "și pompa de căldură a funcționat cu ${change("heatpump")}% mai mult. " +
            "Boilerul electric a consumat cu ${change("boiler")}% mai mult, ceea ce este neobișnuit. " +
            "Consumul celorlalte aparate a rămas aproape constant."
    }

    const val BOILER_FINDING =
        "Boilerul încălzește apa noaptea, între 01:00 și 05:00, deși nu folosiți apă caldă atunci. " +
            "Probabil termostatul a fost resetat după pana de curent din 28.10. Cost suplimentar: ≈ 58 lei/lună."

    const val BOILER_PROPOSAL = "Încălzire doar între 11:00 și 15:00 (din soare) și între 18:00 și 19:00."

    fun hours(h: Double): String {
        if (h.isInfinite()) return "mult timp"
        val minutes = (h * 6).roundToInt() * 10
        return when {
            minutes < 60 -> "≈ $minutes min"
            minutes < 240 -> "≈ ${minutes / 60} h" + if (minutes % 60 != 0) " ${minutes % 60} min" else ""
            else -> "≈ ${h.roundToInt()} ore"
        }
    }

    private fun fmt(x: Double) = "%.1f".format(java.util.Locale.forLanguageTag("ro-RO"), x)

}

/** Lower case, without diacritics: "Vacanță" → "vacanta". */
internal fun plain(s: String) =
    Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")
