# Raport de verificare: SolarCasa, Echipa 6 (PIU 2026-2027)

Data: 01.01.2027. Cod verificat: commit `105389f` din depozitul de lucru. Folderul `SolarCasa/` din acest depozit are același conținut la commit-ul `567aed1` (arbore git `7de213ae07aa8050021dee8bf74ff0f71f9dc8b0`).

Verificarea a folosit și arhivele de predare `Echipa_6_app.zip` și `Echipa_6_doc.zip`, care nu sunt în acest depozit. Observațiile despre confidențialitate și despre organizarea echipei nu sunt în acest fișier.

## Corecturi după verificare (01.01.2027)

Restul raportului descrie starea dinaintea acestor corecturi.

| Problema | Corectura | Dovadă |
|---|---|---|
| P2: grafic lipsă în PDF-uri | planul sistemului și raportul pentru furnizor au grafic lunar; parametrul `chart` este acum obligatoriu | [plan](dovezi/07_corecturi/pdf_plan_print.png), [furnizor](dovezi/07_corecturi/pdf_furnizor_print.png) |
| P3: APK-ul nu provine din ultimul commit | APK compilat dintr-o clonă curată, arhiva refăcută | [compilare și APK](dovezi/07_corecturi/build_si_apk.txt) |
| P4: titlu greșit noaptea | „Producția acoperă consumul” apare numai dacă panourile dau cel puțin 80% din consum | [captură](dovezi/07_corecturi/acasa_noaptea.png) |

## Corecturi după testarea pe ecran (01.01.2027)

Testarea cu APK-ul livrat, într-un emulator vizibil, a găsit alte trei probleme. Ele sunt corectate.

| Problema | Corectura | Dovadă |
|---|---|---|
| Sarcina 6, ora 02:15: „Doar strictul necesar” promitea ≈ 3 h și dădea ≈ 50 min | un cuptor oprit, cu releu defect, rămâne oprit; rezultatul este ≈ 3 h | [înainte de aplicare](dovezi/09_corecturi/p1_inainte.png), [după](dovezi/09_corecturi/p1_dupa.png), [releu defect, cuptor pornit](dovezi/09_corecturi/p1_seara_releu.png) |
| Sarcina 8: „Garaj” arăta modul vechi după „Folosește Inteligent (AI)” | formularul și planul urmează modul ales pe „Acasă” și „Anulează” | [întrebarea](dovezi/09_corecturi/p2_acasa_intrebare.png), [garajul](dovezi/09_corecturi/p2_garaj_inteligent.png) |
| „Ce pot porni?” oferea energie din rețea în timpul unei pene | lista arată cât ar ține bateria și nu mai are butoane de pornire | [lista](dovezi/09_corecturi/p3_ce_pot_porni_in_pana.png) |

Compilarea, testele și APK-ul: [build_si_apk.txt](dovezi/09_corecturi/build_si_apk.txt).

## Testul pe telefon (01.01.2027)

APK-ul din `Echipa_6_app.zip` a fost instalat pe un telefon Samsung cu Android 17 (1080 × 2340, tema întunecată).

| Test | Rezultat pe telefon | Verdict | Dovadă |
|---|---|---|---|
| Pana de la 02:15, „Doar strictul necesar” | promite ≈ 3 h și dă ≈ 3 h, cu 2 consumatori | TRECUT | [înainte](dovezi/10_telefon/02_pana_0215_inainte.png), [după](dovezi/10_telefon/03_pana_0215_dupa.png) |
| Pana de la 20:15, cu releul cuptorului defect | promite ≈ 20 ore; releul nu răspunde, deci rămân ≈ 6 ore și apare „Oprește-l manual de la tablou” (cazul de eroare planificat) | TRECUT | [înainte](dovezi/10_telefon/08_pana_seara.png), [după](dovezi/10_telefon/09_pana_seara_releu.png) |
| „Ce pot porni?” în pană | lista arată cât ar ține bateria, fără butoane de pornire | TRECUT | [lista](dovezi/10_telefon/04_ce_pot_porni_in_pana.png) |
| „Folosește Inteligent (AI)” pe „Acasă”, apoi „Garaj” | modul „Inteligent (AI)” este selectat; planul ajunge la ≈ 87% | TRECUT | [întrebarea](dovezi/10_telefon/05_acasa_intrebare.png), [modul](dovezi/10_telefon/06_garaj_inteligent.png), [rezultatul](dovezi/10_telefon/07_garaj_rezultat.png) |
| Titlul balanței noaptea | „Consumi mai mult decât produci” | TRECUT | [acasă](dovezi/10_telefon/05_acasa_intrebare.png) |
| Pornire, cele cinci file, repornire | pornire în 0,28 s; nicio oprire neașteptată | TRECUT | [pornire](dovezi/10_telefon/01_pornire.png) |

Notificările „Pană de curent” și „Surplus insuficient azi” au ajuns în sistem. Deschiderea lor din panoul telefonului nu a fost testată.
Pe telefon nu au fost repetate: toate cele 12 sarcini, PDF-urile, widgetul, TalkBack. Bara de stare este tăiată din capturi.

## Verdict scurt

**Aplicația funcționează, dar verificarea nu trece integral.**

- Aplicația compilează din surse curate, 42 din 42 de teste trec, iar cele 12 sarcini funcționează pe emulator.
- Există 2 probleme grave: tabelul gol de testare cu utilizatori și o corectură declarată în Etapa 8 care nu există.
- Mai sunt probleme medii (APK-ul din arhivă, titlu greșit noaptea, cerință lipsă la Etapa 3).

## Rezultatul verificărilor

| # | Verificare | Verdict | Cifre principale | Dovezi |
|---|---|---|---|---|
| 1 | Compilare din surse curate | trecut | cod de ieșire 0; 42/42 teste, 0 eșuate, 0 sărite; lint 0 erori, 31 avertismente; APK 1.942.885 octeți | [build](dovezi/01_build.txt), [teste și lint](dovezi/01_teste_lint.txt), [APK și SHA-256](dovezi/01_apk.txt) |
| 2 | `Echipa_6_app.zip` | parțial | surse identice (134/134); compilează; `ro.solarcasa` 2.0 (cod 2), semnătură v2 cu cheia de depanare; APK-ul nu provine din HEAD | [comparație](dovezi/02_app_zip.txt), [APK](dovezi/01_apk.txt) |
| 3 | `Echipa_6_doc.zip` | trecut | 18 fișiere identice cu originalele; `CITESTE-MA.txt` corespunde | [hash-uri](dovezi/03_doc_zip.txt) |
| 4 | Cerințe pe etape | parțial | vezi tabelele de mai jos | [date](dovezi/04_cerinte.txt) |
| 5 | Consecvența documentelor | parțial | 67 de probleme; 65 declarate corectate; 16 din 17 corecturi verificate se confirmă | [numărare](dovezi/05_numarare_probleme_etapa8.txt), [cod](dovezi/05_corecturi_in_cod.txt), [sarcini](dovezi/05_cele_12_sarcini.txt), [prezentare](dovezi/05_prezentare.txt) |
| 6 | Cele 12 sarcini pe emulator | trecut, cu observații | 12/12; jurnalul de erori fatale este gol | [capturi](dovezi/06_capturi/), [logcat](dovezi/06_logcat_crash.txt), [emulator](dovezi/06_emulator.txt) |

## Cerințe pe etape

Sursa: `PIU_specificatii_proiecte_2026.pdf` (9 pagini). Notațiile „p.” indică pagina.

**Limite de format și dimensiune.** Specificația cere română cu diacritice (p. 1) și numele arhivelor (p. 7). Nu conține nicio limită în MB. PDF-urile etapelor 2-6 sunt sub 2 MB. PDF-ul Etapei 8 are 3.605.790 octeți. Specificația nu spune nimic despre el, iar limita Moodle pentru Etapa 8 nu a fost verificată: **neverificabil**.

### Etapele 2, 2a, 2b (spec. p. 1-2)

Fișier: `documentatie/Etapa_2_3_Specificatie_si_sarcini/Etapa_2_3_Echipa_6.pdf` (8 pagini).

| Cerință | Verdict | Loc |
|---|---|---|
| Cuprins și structură | îndeplinit | cuprins |
| Domeniul aplicației | îndeplinit | §1 |
| Utilizatori, cunoștințe, dispozitiv, cazuri speciale | îndeplinit | §1 |
| Contexte (zgomot, întreruperi, timp) și interconectare | îndeplinit | §1 |
| Probleme principale și motivație | îndeplinit | §1 |
| Soluții folosite în prezent | îndeplinit | §1, tabel cu 6 aplicații |
| Bonus de documentare | parțial | numai referințe, fără discuții cu utilizatori |
| 2a: exemple la ora de proiect | neverificabil | activitate în clasă |
| 2b: calendarul rotațiilor | îndeplinit (document) | §3 |

### Etapa 3 (spec. p. 3)

Fișier: `documentatie/Etapa_2_3_Specificatie_si_sarcini/Etapa_2_3_Echipa_6.pdf`, §2.

| Cerință | Verdict | Loc |
|---|---|---|
| 12 sarcini | îndeplinit | §2 |
| Scop și motivație (2 p) | îndeplinit | 12/12 sarcini |
| Context (1 p) | îndeplinit | 12/12 |
| Punct de start (1 p) | îndeplinit | 12/12 |
| Pași (3 p) | îndeplinit | 12/12 |
| **Relevanță și complexitate (2 p)** | **parțial** | nu există câmp sau text explicit pe sarcină |
| Fără referințe la elemente de interfață (1 p) | îndeplinit | §2, căutare de termeni |

### Etapa 4 (spec. p. 3-4)

Fișier: `documentatie/Etapa_4_Prototip/Prototip_SolarCasa_Echipa_6.pdf` (17 pagini).

| Cerință | Verdict | Loc |
|---|---|---|
| Minimum 5 sarcini simulabile | îndeplinit | toate cele 12 |
| Componente, pași, afișarea datelor (8 p) | îndeplinit | ecranele prototipului |
| Interacțiuni, gesturi, recomandări de platformă | îndeplinit | ecranele și notele |
| Soluții inovative (bonus) | îndeplinit | prototip |
| **Testare cu utilizatori de test** | **neîndeplinit** | tabelul „Rezultatele testării” este gol (8 sarcini) |
| Prezentare intermediară 27.10 | neverificabil | activitate în clasă |

### Etapele 4a și 5 (spec. p. 4-5)

| Cerință | Verdict | Loc |
|---|---|---|
| 4a: 2 scenarii | îndeplinit | `documentatie/Etapa_4a_Exemple_scenarii/Etapa_4a_Scenarii_Echipa_6.pdf`, sarcinile 2 și 6 |
| Scenariu pentru fiecare din 12 sarcini | îndeplinit | `documentatie/Etapa_5_Scenarii/Etapa_5_Scenarii_Echipa_6.pdf` |
| Punct de start, elemente de interfață, reacții | îndeplinit | fiecare scenariu |
| Cazuri de succes și eroare | îndeplinit | fiecare scenariu |
| Motivarea designului | îndeplinit | §3, §4 |
| 4 sarcini cu un al doilea scenariu | îndeplinit | scenariile B: 2, 3, 5, 6 |
| 5a: exemple de evaluare | îndeplinit (document) | §5 |

### Etapa 6 (spec. p. 5-6)

Fișier: `documentatie/Etapa_6_Evaluare_simulare/Etapa_6_Evaluare_Simulare_Echipa_6.pdf`.

| Cerință | Verdict | Loc |
|---|---|---|
| 8 sarcini: 2, 6, 5, 3, 8, 9, 11, 12 | îndeplinit | §2.1-2.8 |
| Fiecare pas (37) | îndeplinit | §2 |
| Cele 5 întrebări, cu motivare | îndeplinit | fiecare pas |
| Analiza rezultatelor și îmbunătățiri | îndeplinit | §3 |

### Etapele 7 și 7a (spec. p. 6)

| Cerință | Verdict | Loc |
|---|---|---|
| Prototip de nivel înalt, cu prioritate pe interfață | îndeplinit | `SolarCasa/`, verificarea 6 |
| Platformă de gestiune a codului | îndeplinit | depozit git cu origin pe GitHub |
| **Evaluarea contribuțiilor individuale** | **parțial** | commit-uri de la un singur autor |
| Demonstrație intermediară 08.12 | neverificabil | activitate în clasă |
| 7a: un grup de 3 sarcini | îndeplinit | `documentatie/Etapa_7a_Exemple_evaluare_euristica/Etapa_7a_Exemple_Evaluare_Euristica_Echipa_6.pdf` (sarcinile 2, 4, 8; 10 euristici) |

### Etapa 8 (spec. p. 6-7)

Fișier: `documentatie/Etapa_8_Evaluare_euristica/Etapa_8_Evaluare_Euristica_Echipa_6.pdf` (31 de pagini).

| Cerință | Verdict | Loc |
|---|---|---|
| Cele 10 euristici (8 p), pentru 4 grupuri | îndeplinit | §3-§6 |
| Motivare, exemple, probleme, soluții, experiență | îndeplinit | 40 de subsecțiuni |
| Analiza rezultatelor și îmbunătățiri (2 p) | parțial | §7; soluția 4.5 nu este implementată |
| Bonus de documentare | parțial | referințe, fără utilizatori |
| Limita de dimensiune | neverificabil | vezi mai sus |

### Etapa 9 (spec. p. 7)

| Cerință | Verdict | Loc |
|---|---|---|
| PowerPoint de 5 minute cu temele cerute | îndeplinit | `.pptx`: 7 diapozitive + 2 de rezervă; note = 300 s |
| Demonstrație de 15 minute | îndeplinit (plan) | scenariul intern: 900 s |
| Arhiva `_app.zip` cu surse și executabil | îndeplinit, dar vezi P3 | verificarea 2 |
| Arhiva `_doc.zip` cu documentația completă | îndeplinit | verificarea 3 |
| Interfață ca a aplicațiilor reale | îndeplinit | capturi |
| Succes și eroare | îndeplinit | capturi `*_eroare_*` |
| Prezentare pe situație reală | îndeplinit | scenariul demonstrației |
| Date verosimile | îndeplinit | capturi |
| Coeziune și bune practici mobile | îndeplinit, cu observațiile P4 și P7 | capturi |
| Soluții inovative (bonus) | îndeplinit | asistent simulat, reguli, propuneri |
| 12 sarcini implementate | îndeplinit | tabelul următor |
| Susținerea propriu-zisă | neverificabil | are loc după 12.01 |

## Cele 12 sarcini în aplicație

APK compilat din HEAD, Android 17, 1080 × 2400, date demonstrative.

| # | Sarcina | Verdict | Stare finală observată | Capturi |
|---|---|---|---|---|
| 1 | Dimensionare sistem | trecut | 12 panouri, 68%, 4,8 ani; export PDF; eroare fără orientare | [rezultat](dovezi/06_capturi/01_sarcina01_comparatie.png), [eroare](dovezi/06_capturi/01d_sarcina01_eroare_banner.png) |
| 2 | Pornire din surplus | trecut | economie 2,50 → 6,40 lei; programare și pornire automată | [pornit](dovezi/06_capturi/02_sarcina02_pornit.png), [programat](dovezi/06_capturi/02b_sarcina02_eroare_programat.png) |
| 3 | Regulă de automatizare | trecut | previzualizare, conflict, salvare | [salvată](dovezi/06_capturi/03c_sarcina03_salvata.png), [conflict](dovezi/06_capturi/03b_sarcina03_conflict.png) |
| 4 | Raport lunar | trecut | +38%, +112 lei, cauze; notă pentru date lipsă | [cauze](dovezi/06_capturi/04_sarcina04_cauze.png), [grafic](dovezi/06_capturi/04b_sarcina04_grafic.png) |
| 5 | Diagnostic producție | trecut | alertă, schiță, cerere de service; cauză necunoscută | [trimis](dovezi/06_capturi/05d_sarcina05_trimis.png), [eroare](dovezi/06_capturi/05e_sarcina05_eroare_cauza_necunoscuta.png) |
| 6 | Pană de curent | trecut | 5 ore, releu defect, revenirea rețelei, „Mai târziu” | [aplicat](dovezi/06_capturi/06c_sarcina06_aplicat.png), [mai târziu](dovezi/06_capturi/06e_sarcina06_mai_tarziu.png) |
| 7 | Raport pentru furnizor | trecut | index diferit cu 27 kWh, PDF | [raport](dovezi/06_capturi/07_sarcina07_raport.png), [eroare](dovezi/06_capturi/07b_sarcina07_index_diferit.png) |
| 8 | Încărcare mașină | trecut | salvat; surplus mic; mod Inteligent | [salvat](dovezi/06_capturi/08_sarcina08_salvat.png), [eroare](dovezi/06_capturi/08b_sarcina08_eroare_surplus_mic.png) |
| 9 | Profil Vacanță | trecut (vezi P4) | activ până la 11.01; întoarcere mai devreme | [activ](dovezi/06_capturi/09c_sarcina09_activ.png), [eroare](dovezi/06_capturi/09d_sarcina09_eroare_intoarcere.png) |
| 10 | Simulare consumator | trecut | 5900 → 9400 kWh, 87% → 61%; 80 kW blocat | [simulare](dovezi/06_capturi/10_sarcina10_simulare.png), [eroare](dovezi/06_capturi/10b_sarcina10_eroare_80kW.png) |
| 11 | Rezerva bateriei | trecut | 25%; oprire la minimul de 5% | [salvat](dovezi/06_capturi/11_sarcina11_salvat.png), [eroare](dovezi/06_capturi/11b_sarcina11_eroare_minim.png) |
| 12 | Consum anormal | trecut | boiler programat; după 5 nopți 3,0 → 0,1 kWh | [aplicat](dovezi/06_capturi/12c_sarcina12_aplicat.png), [după 5 nopți](dovezi/06_capturi/12d_sarcina12_dupa5nopti.png) |

APK-ul livrat a fost pornit separat: corectura „Mai târziu” există ([captura](dovezi/06_capturi/06g_apk_livrat_mai_tarziu.png)). Cele 12 sarcini nu au fost repetate pe APK-ul livrat.

## Probleme, în ordinea gravității

### Grave

1. **P1. Testarea cu utilizatori din Etapa 4 lipsește.** Tabelul este gol, iar „Concluzii” vorbește despre „problemele observate în timpul testării”. Nu există un test documentat.
2. **P2. Corectură declarată, dar inexistentă (Etapa 8, problema 4.5).** Raportul spune: „Toate PDF-urile au același antet, tabel cu coloane și grafic lunar”. Numai raportul lunar trimite parametrul `chart` (`ui/reports/Reports.kt:151`). PDF-ul planului (`ui/planning/Planning.kt:251`) și raportul furnizorului (`ui/prosumer/Prosumer.kt:207`) nu au grafic. Cifra „65 corectate” este deci supraevaluată cu cel puțin una.

### Medii

3. **P3. APK-ul livrat nu provine din commit-ul final.** Metadatele indică `ddb6ae8` (HEAD~1), iar `classes.dex` diferă de cel compilat din HEAD. Refaceți APK-ul și arhiva din HEAD ([dovadă](dovezi/02_app_zip.txt)).
4. **P4. Titlu greșit pe „Acasă” noaptea.** Cu panouri 0,0 kW și casa 0,2 kW din baterie, ecranul spune „Producția acoperă consumul”, cu bifă. Cauza: `data/EnergyMath.kt:71` tratează orice diferență sub 0,3 kW ca echilibru. Widgetul folosește același text ([captură](dovezi/06_capturi/09d_sarcina09_eroare_intoarcere.png), [cod](dovezi/06_defect_balanta.txt)).
5. **P5. Etapa 3 nu descrie explicit relevanța și complexitatea (2 puncte).**

### Mici

6. **P6.** `README.md` și `CITESTE-MA.txt` cer „JDK 17 sau mai nou”, dar `gradle-daemon-jvm.properties` cere JDK 25.
7. **P7.** Interfață: după urgență, „Acasă” a arătat „Alerta a fost închisă.” până la o nouă atingere ([captură](dovezi/06_capturi/06f_acasa_alerta_inchisa.png)). Sarcina 11 repropune schimbarea sezonieră deja activă ([captură](dovezi/06_capturi/11c_sarcina11_sugestie_repetata.png)). Sarcina 1, fără orientare, arată două variante identice de 5,9 kWp.
8. **P8.** Demonstrație: după a doua atingere pe „Mai mult”, „Planificare” nu se vede fără derulare. La sarcina 12, prezentatorul trebuie să deruleze până la „Aplică”.
9. **P9.** Etapa 8, §4.5: „Nu urca pe acoperiș” nu apare în alerta principală a sarcinii 5, ci numai în variantele zăpadă și „ploaia nu a ajutat”.
10. **P10.** Etapa 3 cere rezervă de 20% la sarcina 11, iar Etapa 5 și aplicația recomandă 25% iarna. Etapa 5 descrie o aplicație web pentru unele sarcini, dar există numai Android.
11. **P11.** Pe pagina de titlu a Etapelor 2-3, numele nu au diacritice.

## Ce nu a fost verificat și de ce

- Limita de dimensiune de pe Moodle la Etapa 8.
- Activitățile din clasă (2a, 2b, 27.10, 08.12, susținerea).
- Telefon fizic, TalkBack, text mare, contrast, tabletă, widget: nu au fost testate. Afirmațiile despre ele sunt „neverificat”.
- 48 din cele 65 de corecturi (au fost verificate 17). Unele dintre cele 16 confirmate au dovadă numai în cod.
- Compilarea cu JDK 17 (există numai JDK 25).
- Conținutul vizual al fiecărei pagini PDF: verificarea documentelor s-a făcut în principal pe textul extras.
- Fișierul `.penpot` nu a fost deschis.
