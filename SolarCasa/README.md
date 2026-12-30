# SolarCasa

Aplicație Android pentru proiectarea, planificarea și monitorizarea unei case inteligente cu energie solară.
Prototip de nivel înalt pentru proiectul PIU (UTCN, 2026–2027), Echipa 6: Călăcean Titus, Sărăndan Vlad,
Boldor Alexandru, Arion Ilie.

Utilizatorul nu are cunoștințe tehnice. De aceea, fiecare ecran începe cu o propoziție care răspunde la întrebarea lui,
iar valorile în kW și kWh vin după ea.

## Sarcinile și ecranele lor

| Sarcina | Drumul în aplicație |
|---|---|
| 1. Dimensionarea sistemului | Mai mult > Planificare |
| 2. Producție și consum acum | Acasă, „Ce pot porni?” |
| 3. Regulă bazată pe vreme | Automatizări > Regulă nouă, sau asistentul |
| 4. Compararea consumului lunar din rețea | Rapoarte |
| 5. Scăderea producției | Alerte (clopoțelul) |
| 6. Pană de curent | Modul urgență, se deschide singur |
| 7. Raport pentru furnizor | Mai mult > Prosumator |
| 8. Încărcarea mașinii din surplus | Acasă > Mașina electrică, sau Mai mult > Garaj |
| 9. Profilul Vacanță | Automatizări > Profiluri, sau Acasă > Profiluri rapide |
| 10. Consumator mare nou | Mai mult > Planificare > Simulări |
| 11. Rezerva bateriei | Energie > Bateria > Setări baterie |
| 12. Consum anormal | Energie > Consumatori |

## Rulare

```bash
./gradlew assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease      # app/build/outputs/apk/release/app-release.apk (R8, semnat cu cheia de debug)
./gradlew testDebugUnitTest    # 42 de teste unitare
./gradlew lintDebug
```

Este nevoie de JDK 17 sau mai nou și de Android SDK 37. Aplicația rulează de la Android 8.0 (API 26).

## Prezentare

„Mai mult” > „Scenarii demo” schimbă momentul zilei, pornește cazurile de eroare și redă evenimentele care durează ore sau
zile într-o casă reală (pană de curent, ploaie, întoarcerea din vacanță). La prima deschidere, permiteți notificările.

## Structura codului

```
data/    House (starea casei), HouseRepository (o singură sursă de date, StateFlow),
         EnergyMath (calcule), SolarAssistant (recomandări), DemoData, DemoEvents, Help
ui/      câte un pachet pentru fiecare zonă: home, energy, automations, reports, alerts,
         emergency, garage, planning, prosumer, more, assistant, components, theme;
         tot aici: widgetul „Balanța acum”, notificările, exportul PDF și CSV
navigation/  ecranele și stiva de navigare pentru fiecare filă
```

- Kotlin, Jetpack Compose, Material 3, Navigation 3, ViewModel + StateFlow. Fără biblioteci terțe.
- Bară de navigare jos pe telefon, bară laterală pe tabletă (`NavigationSuiteScaffold`).
- Orice acțiune se poate anula din mesajul de confirmare sau din „Istoric acțiuni”.

## Datele

Casa și familia sunt fictive. Valorile sunt realiste:

- producția: PVGIS 5.3, Cluj-Napoca, 6 kWp;
- prețurile: energie și echipamente din 2026, curs BNR 5,35 lei/€;
- „Asistentul Solar” este simulat în aplicație, fără internet. El doar propune; utilizatorul confirmă.

Aplicația nu comandă aparate reale. Ea nu trimite singură date; utilizatorul alege unde partajează un raport.
