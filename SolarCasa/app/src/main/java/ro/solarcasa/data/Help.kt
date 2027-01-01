package ro.solarcasa.data

/** Texts of "Ajutor" (Nielsen #10): a glossary in plain words and one short guide for each of the 12 tasks. */
object Help {
    data class Term(val name: String, val explanation: String)

    val glossary = listOf(
        Term("kW", "Puterea folosită chiar acum. Un cuptor electric are ≈ 3 kW, un bec LED ≈ 0,01 kW."),
        Term("kWh", "Energia folosită în timp. Un aparat de 1 kW pornit o oră consumă 1 kWh. Factura se calculează în kWh."),
        Term("kWp", "Puterea maximă a panourilor, în condiții ideale. Un sistem de 6 kWp are 13 – 14 panouri."),
        Term("Surplus", "Energia pe care panourile o produc în plus față de consumul casei. Merge în baterie, apoi în rețea."),
        Term("Deficit", "Casa consumă mai mult decât produc panourile. Diferența vine din baterie sau din rețea."),
        Term("Autonomie", "Cât timp poate funcționa casa numai din baterie, la consumul de acum."),
        Term("Rezervă minimă", "Partea din baterie care nu se folosește zilnic. Ea rămâne pentru o pană de curent."),
        Term("Acoperire", "Partea din consumul anual pe care o produc panourile tale."),
        Term("Invertor", "Aparatul care transformă curentul panourilor în curentul de la priză. Este de obicei lângă tablou."),
        Term("Șir", "Un grup de panouri legate unul după altul. Casa ta are 2 șiruri. Dacă o legătură se întrerupe, tot șirul se oprește."),
        Term("Siguranță", "Un întrerupător mic din tablou. Oprește curentul când apare o problemă. Declanșată înseamnă cu maneta în jos."),
        Term("Conector", "Mufa care leagă panourile între ele și cu invertorul. O verifică numai un electrician."),
        Term("Prosumator", "O persoană care produce energie pentru casa ei și trimite surplusul în rețea."),
        Term("Regularizare", "Calculul furnizorului: energia trimisă în rețea se scade din energia cumpărată."),
        Term("POD", "Codul locului de consum. Are 15 caractere, începe cu RO și este pe factura de energie."),
        Term("Pană de curent", "Rețeaua nu mai furnizează energie. Casa trece singură pe baterie."),
    )

    fun term(name: String): Term = glossary.first { it.name == name }

    /** [open] is the key of the screen where the task starts (see Destination in SolarCasaApp). */
    data class Guide(val task: Int, val title: String, val steps: List<String>, val open: String)

    val guides = listOf(
        Guide(
            1, "Aflu de câte panouri are nevoie o casă nouă",
            listOf("Deschide „Planificare” și verifică profilul casei.", "Apasă „Calculează sistemul necesar”.", "Mută cursorul „Buget maxim” și compară variantele.", "Salvează varianta și exportă PDF-ul pentru instalator."),
            "planning",
        ),
        Guide(
            2, "Aflu dacă pot porni un aparat acum",
            listOf("Pe „Acasă”, citește titlul cardului: verde înseamnă surplus.", "Apasă „Ce pot porni?”.", "Pornește aparatul acum sau la momentul potrivit."),
            "appliances",
        ),
        Guide(
            3, "Creez o regulă după vreme",
            listOf("Deschide „Automatizări” și apasă „+ Regulă nouă”.", "Alege condiția (DACĂ) și acțiunea (ATUNCI).", "Citește previzualizarea pentru 3 zile, apoi salvează."),
            "rule",
        ),
        Guide(
            4, "Compar consumul din rețea al unei luni",
            listOf("Deschide „Rapoarte” > „Financiar”.", "Alege luna cu care compari.", "Apasă „De ce a crescut?” pentru explicație.", "Exportă PDF sau CSV."),
            "reports",
        ),
        Guide(
            5, "Aflu de ce a scăzut producția",
            listOf("Apasă pe clopoțel sau pe notificare.", "Citește cauza probabilă și încrederea.", "Apasă „Ce pot face?” și urmează pașii."),
            "alerts",
        ),
        Guide(
            6, "Prelungesc bateria la o pană de curent",
            listOf("„Mod urgență” apare singur când cade rețeaua.", "Apasă „Prelungește bateria”.", "Pornește sau oprește alți consumatori din listă.", "Glisează pentru a aplica. Poți și ține apăsat 1 secundă."),
            "essentials",
        ),
        Guide(
            7, "Fac raportul pentru furnizor",
            listOf("Deschide „Prosumator” și apasă „Generează raport pentru furnizor”.", "Alege perioada și verifică datele din contract.", "Compară indexul cu cel de pe contor.", "Trimite PDF-ul pe e-mail."),
            "report",
        ),
        Guide(
            8, "Încarc mașina doar din soare",
            listOf("Deschide „Mai mult” > „Garaj”.", "Alege „Doar surplus solar”.", "Alege nivelul minim și ora, apoi citește rezultatul estimat.", "Salvează."),
            "garage",
        ),
        Guide(
            9, "Las casa în modul Vacanță",
            listOf("Deschide „Automatizări” > „Profiluri” > „Vacanță”.", "Alege data și ora întoarcerii.", "Activează profilul. Pe „Acasă” rămâne o bandă cu butonul „Oprește”."),
            "vacation",
        ),
        Guide(
            10, "Văd efectul unui consumator mare",
            listOf("Deschide „Planificare” > „Simulări”.", "Alege aparatul și puterea lui.", "Rulează simularea și compară înainte și după.", "Schimbă ipotezele, dacă ai alte prețuri."),
            "simulations",
        ),
        Guide(
            11, "Schimb rezerva bateriei",
            listOf("Deschide „Energie” > „Bateria” > „Setări baterie”.", "Mută cursorul și citește consecința în ore și kWh.", "Acceptă sugestia sezonieră sau păstrează valoarea ta.", "Salvează."),
            "battery",
        ),
        Guide(
            12, "Găsesc aparatul care consumă prea mult",
            listOf("Deschide „Energie” > „Consumatori”.", "Caută eticheta „! Neobișnuit”.", "Deschide aparatul și citește cauza.", "Aplică programul propus sau marchează „Nu e corect”."),
            "consumers",
        ),
    )
}

/** Search without diacritics and capitals: "vacanta" finds "Vacanță". */
fun Help.Guide.matches(query: String) = plain(query).trim().let { q -> q in plain(title) || steps.any { q in plain(it) } }

fun Help.Term.matches(query: String) = plain(query).trim().let { q -> q in plain(name) || q in plain(explanation) }
