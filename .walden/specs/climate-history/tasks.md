---
walden_schema_version: v1alpha1
status: approved
approved_at: 2026-12-23T16:44:24Z
last_modified: 2026-12-23T16:44:24Z
approved_fingerprint: sha256:60f1b0e9e7f443ff5d3275bb72e38c328adf7e7ea4021b2637d71cafdaeb8f58
source_design_approved_at: 2026-12-23T16:26:45Z
source_design_fingerprint: sha256:fd038221b3d7cafc03fc7fc4f563735889404f05186901519236c9b53880f0a3
---

# Implementation Plan

## Execution Contract

Il piano applica il Design riapprovato il 23 dicembre 2026: ricerca direttamente in home, calendario nativo unico per il range e storico con lista per anno e tab dinamici per tutte le variabili climatiche giornaliere ricevute, con temperatura media predefinita. Mantiene il perimetro Android-first, allineato ai requisiti con R8.AC1 conservato nella sola roadmap web, fuori dal catalogo AC attivo. **Solo Android è nello scope attivo**; KMP e i sorgenti iOS/web sono preservati. La baseline resta Gradle 9.5.1, Kotlin 2.4.21, AGP 9.1.0, JDK/target JVM 17, minSdk 26 e compileSdk/targetSdk 36, Compose/MVI e Koin 4.1.1 nel solo androidApp. Nessun aggiornamento implicito, installazione automatica o modifica dei file locali non pertinenti.

Il piano separa tre categorie:

- **Storia completata:** 0.1, 2.1–2.3, 10.1, 1.1–1.2 conservano testo, ID, checkbox e prove originarie. Le loro citazioni di gate Apple/Native e sezioni del vecchio Design sono riferimenti storici, non dipendenze operative del nuovo percorso. Non sono una certificazione attuale dopo la revisione delle specifiche.
- **Percorso attivo:** gate 11.1–11.3 → data 3.1–3.3 → orchestrazione 4.1 → bootstrap Android 12.1 → modulo query 5.1 (completamenti preservati) → nuovi task 14.1–14.5 → confronto 5.2 → revisione compatta 15.1 → accettazione/accessibilità 13.1–13.2. L'ordine è quello dichiarato, non quello numerico. Ogni gruppo mantiene sottotask contigui.
- **Roadmap differita:** 1.3, 9.1, 4.2, 6.1–6.2, 7.1–7.2, 8.1–8.2 sono descritti in una tabella non eseguibile, senza checkbox pending e senza fingere completamento. Le porzioni Android di 4.2 e 8.1–8.2 sono sostituite da nuovi ID; le porzioni iOS/web richiederanno una nuova pianificazione approvata.

<!-- assumed: mantenere integralmente i contratti dei task completati, nuovi ID per i gate Android e roadmap non eseguibile per i target congelati (source: design.md / Sequenza di consegna e storia delle evidenze) -->

Prima dell'esecuzione ispezionare stato/evidenze tramite CLI e applicare le regole Walden di riverifica; non cancellare o riscrivere evidenze stale. Le vecchie suite Android/web mantengono i propri prerequisiti quando vengono eseguite e non possono essere trasformate in PASS Android. Il nuovo percorso misura direttamente le capacità Android con i gate 11, non dichiara di riverificare JS/Native. Un eventuale blocco del CLI sulle evidenze storiche va riportato e risolto con gli strumenti supportati, mai aggirato modificando ledger, fingerprint, checkbox o implementazioni dei test. Non presumere che la revisione del piano sani le evidenze. Questa fase non esegue task né certifica release.

I 22 task già completati, inclusi 14.1–14.5 e 5.2, mantengono integralmente testo, ID, checkbox e comandi di verifica. Il nuovo 15.1 applica il Design riapprovato il 23 dicembre 2026 alle righe compatte e alla paginazione da 20 con chevron; non riapre o modifica retroattivamente 5.2. Le prove precedenti restano storia verificabile, non attestazioni automatiche del contratto revisionato. Il codice attuale usa ancora le etichette precedenti e pagine da 5: nessuna implementazione delle nuove modifiche è eseguita da questa pianificazione.

### Contratto delle verifiche attive

- `tools/verify.py` resta il runner unico; helper riutilizzati, non un nuovo framework. Le nuove suite sono deliverable dei rispettivi task, non comandi già implementati. Suite assente/sconosciuta, test obbligatori assenti, zero test o soli skip falliscono.
- Nuovo profilo esplicito `verificationTargets=android`, propagato a tutte le build autonome/composite Android; nessuna richiesta di Node, browser, Xcode o Kotlin/Native per i gate attivi. `all` e `android-web` restano disponibili con il contratto originario.
- Prove read-only: output/cache di progetto/report/APK/AAR e bytecode Python fuori dal repository, directory nuove per invocazione, lock congelati e sorgenti invariati. Report freschi, test mirati realmente rieseguiti e controllo degli artefatti non vuoti. Lock generati/revisionati solo durante implementazione autorizzata, mai durante una prova.
- Python 3.11+ senza pacchetti aggiuntivi. API 26 e 36 obbligatorie dove dichiarate; runtime mancanti falliscono, niente installazioni o selezioni globali automatiche.
- Fixture deterministiche, Ktor MockEngine e clock/scheduler fake; nessuna API live obbligatoria. Smoke live separato e opt-in. Test mirati durante sviluppo; regressione Android finale nel task 13.1.
- Una riga `PASS <suite>` è emessa solo dopo tutti gli exit code e le asserzioni; compilare non prova il rendering. Nomi test/report attesi devono impedire il successo vacuo.
- I test data/orchestrazione provano il comportamento comune; i relativi AC che richiedono messaggi visibili sono dimostrati end-to-end da 5.1/5.2/13.1. Un test di dominio non certifica la UI.
- CI e README devono distinguere piattaforme attive, storicamente provate e differite. Nessun PASS di una matrice inter-target incompleta. Nessun waiver di release implicito.
- Nuove suite da implementare nei task 14: `domain-metrics-android`, `data-metrics-android`, `android-date-range`, `android-home`, `android-metric-state`. Sono estensioni del runner esistente con gli stessi controlli su report, casi attesi e successo non vacuo; i nomi non implicano che siano già disponibili. Le fixture aggiuntive non ampliano le variabili richieste all'API live: il catalogo è aperto sui dati ricevuti, non una richiesta automatica di tutte le variabili offerte dal provider.

La nuova suite `android-compact-results` è un deliverable di 15.1, non un comando già disponibile. Riusa runner/helper, profilo Android e protocollo strumentato esistenti, con controllo di classi/casi/conteggi e report freschi; nessun PASS su prove mancanti o sole skip. Le suite esistenti vengono adeguate alla nuova interazione senza eliminare casi o indebolire gli assert su valori, rete e lifecycle.

## Tasks

- [x] 0. Migrare e riverificare la baseline approvata prima dello smoke test
  - [x] 0.1 Migrare toolchain, DSL Android e prove Android/web alla nuova matrice
    - Fissare Gradle 9.5.1 e checksum ufficiale, Kotlin/KMP/serialization/Compose compiler/DOM compat 2.4.21, AGP 9.1.0 e Build Tools 36.0.0; mantenere JDK e target JVM 17, minSdk 26 e compileSdk/targetSdk 36. Non aggiornare automaticamente le librerie applicative.
    - Migrare shared a `com.android.kotlin.multiplatform.library` e `kotlin { android { ... } }`; abilitare test host e adattare source set, task e report da androidUnitTest ad androidHostTest. Nell'app Android usare Kotlin integrato di AGP, rimuovere `org.jetbrains.kotlin.android`, allineare il KGP risolto a 2.4.21 e configurare compilerOptions senza fallback legacy.
    - Preservare build autonome e composite build; riallineare convenzioni, plugin e output esterni nelle build Android/web. Rigenerare e revisionare i lockfile esercitati soltanto durante l'implementazione; aggiornare README, CI e probe. Documentare separatamente i lock Native non ancora riallineati: configurazione Xcode e migrazione Apple appartengono a 1.3.
    - Estendere i test architetturali per la nuova matrice, checksum, plugin/DSL e isolamento delle build senza indebolire le fixture negative. Aggiungere test del runner per task/report host rinominati, runtime/versione errati e assenza di artefatti, con fallimenti espliciti.
    - Completare la suite esistente `toolchain-android-web`: verificare versioni effettive di wrapper, JVM e KGP/AGP risolti; eseguire separatamente dalla rispettiva directory build Android della libreria shared, test host mirati, test unitari mirati e assembleDebug Android, bundle JS web e test browser mirati. Usare il profilo esplicito Android/web, output nuovi esterni, lockfile frozen e report con test eseguiti; controllare AAR, APK e bundle non vuoti. Mancanze o versioni errate fanno fallire la prova. Dichiarare Apple non eseguito senza richiedere Xcode per questa suite. La suite non sostituisce le prove UI di 1.2.
    - Requirements: `R2.AC1`, `R2.AC2`, `R2.AC3`, `R2.AC4`, `NFR1`
    - Design: Architecture / Stack e compatibilità / Migrazione coordinata e gate di recupero; Architecture / Stack e compatibilità / Esecuzione incrementale con Apple differito; Architecture / Moduli e dipendenze; Testing Strategy
    - Verification:
      - command: ["python3", "-B", "tools/verify.py", "architecture"]
        expect_output: "PASS architecture"
        covers: ["R2.AC2", "R2.AC3", "R2.AC4"]
        timeout: 10m
      - command: ["python3", "-B", "tools/verify.py", "toolchain-android-web"]
        expect_output: "PASS toolchain-android-web"
        covers: ["R2.AC1", "R2.AC2", "R2.AC3", "R2.AC4"]
        timeout: 45m

- [x] 2. Implementare il dominio condiviso con prove iniziali Android/web

  - [x] 2.1 Implementare input validati e Clock iniettato su Android/web
  - Introdurre Location, ComparisonQuery, errori per campo e ValidateComparisonQuery in commonMain. Gestire selezione assente, date mancanti/inesistenti/invertite, N nullo/frazionario/enorme e anni fuori 1–9999, fuso mancante/non supportato e data futura nella località.
  - Creare `QueryValidationTest` in commonTest con repository spy per provare zero richieste meteo in ogni caso invalido, validità del singolo giorno e differenza tra data della località e data del dispositivo. Lo spy implementa un contratto minimo di dominio, senza anticipare l'HTTP del task 3.2.
  - Implementare `domain-validation-android-web`: test mirati host Android/JVM e Kotlin/JS nel browser Chromium/Chrome disponibile dalla build shared autonoma, con profilo Android/web, output/report nuovi esterni e lock frozen. Verificare per ciascun runtime che il test mirato sia eseguito; zero test, soli skip o browser assente falliscono. Native viene recuperato in 9.1, non dichiarato passed.
    - Requirements: `R4.AC2`, `R4.AC3`, `R4.AC4`, `R4.AC5`, `R4.AC6`, `R4.AC7`, `R3.AC4`, `NFR2`
    - Design: Components And Interfaces / Validazione e pianificazione; Data Models; Open-Meteo Integration / Geocoding; Architecture / Stack e compatibilità / Anticipo del dominio Android/web con gate differiti
    - Verification:
      - command: ["python3", "-B", "tools/verify.py", "domain-validation-android-web"]
        expect_output: "PASS domain-validation-android-web"
        covers: ["R4.AC2", "R4.AC3", "R4.AC4", "R4.AC5", "R4.AC6", "R4.AC7", "R3.AC4"]
        timeout: 20m

  - [x] 2.2 Implementare pianificazione N+1, bisestili e posizioni di confronto lazy su Android/web
  - Creare SeriesDescriptor, CalendarPosition e BuildComparisonPlan con estremi nominali, spostamento per anno, date inclusive, unione delle posizioni e paginazione senza matrice eager in commonMain.
  - `ComparisonPlanTest` in commonTest: agosto 2025/N=20 dà 21 serie con 30 giorni ciascuna; attraversamento dicembre-gennaio; solo 29 febbraio; bisestile presente solo nello storico; periodi multi-anno senza collisioni; stessi anni di riferimento con Clock diverso; descrittori conservati fuori copertura.
  - Estendere il runner con `domain-calendar-android-web`, usando lo stesso contratto di prove mirate JVM/JS di 2.1, senza Firefox/WebKit o avvio dell'app web. Stesse fixture predisposte per Native in 9.1, nessuna copia della logica per piattaforma.
    - Requirements: `R5.AC1`, `R5.AC2`, `R5.AC3`, `R5.AC4`, `R5.AC5`, `R6.AC1`, `NFR1`, `NFR2`
    - Design: Data Models / Calendario, bisestili e allineamento; Components And Interfaces / Validazione e pianificazione; Architecture / Stack e compatibilità / Anticipo del dominio Android/web con gate differiti
    - Verification:
      - command: ["python3", "-B", "tools/verify.py", "domain-calendar-android-web"]
        expect_output: "PASS domain-calendar-android-web"
        covers: ["R5.AC1", "R5.AC2", "R5.AC3", "R5.AC4", "R5.AC5", "R6.AC1"]
        timeout: 20m

  - [x] 2.3 Implementare modelli meteo, stati del dato e mapping WMO su Android/web
  - Introdurre DailyWeather, DataProvenance, CellStatus, errori tipizzati e condizioni semantiche; distinguere zero valido, null, giorno non applicabile e codice ignoto. Nessuna stringa UI nel domain.
  - Aggiungere `WeatherSemanticsTest` in commonTest con mapping dei codici documentati, codice sconosciuto, media indipendente da min/max e provenienza ERA5. Le prove del rendering arrivano nei task UI.
  - Estendere il runner con `domain-weather-android-web`: prove mirate JVM/JS come 2.1; mantenere le fixture comuni per il recupero Native. Il task completa soltanto il lavoro Android/web, non il gruppo dominio.
    - Requirements: `R3.AC1`, `R3.AC2`, `R3.AC5`, `R3.AC6`, `R6.AC5`, `NFR2`
    - Design: Data Models; Open-Meteo Integration / Archivio storico; Architecture / Stack e compatibilità / Anticipo del dominio Android/web con gate differiti
    - Verification:
      - command: ["python3", "-B", "tools/verify.py", "domain-weather-android-web"]
        expect_output: "PASS domain-weather-android-web"
        covers: ["R3.AC1", "R3.AC2", "R3.AC5", "R3.AC6", "R6.AC5"]
        timeout: 20m

- [x] 10. Migrare la presentation Android a Koin e MVI
  - [x] 10.1 Introdurre Koin/MVI nella vertical slice Android e provarne l'avvio
    - Fissare nel catalogo Koin koin-android 4.1.1, koin-test-junit4 4.1.1, lifecycle-runtime-compose 2.9.4 e coroutines-test 1.10.2. Aggiungere le dipendenze solo ad androidApp; non aggiornare Kotlin, AGP, Compose o altre librerie preesistenti. Usare DSL Kotlin senza KSP, annotazioni o framework MVI aggiuntivi. Generare e revisionare i lock applicativi/test durante l'implementazione, poi mantenerli congelati nelle prove.
    - Creare Application Android con avvio Koin unico e dichiarazione nel manifest; definire moduli espliciti nel composition root androidApp/di usando soltanto bootstrap/API pubbliche shared. Sostituire AppContainer e ViewModelProvider.Factory manuali con binding Koin e delegate ViewModel lifecycle-aware al confine Activity. Scope application per grafo/risorse condivise e scope ViewModel per job; nessun service locator o KoinComponent nei ViewModel e nessuna dipendenza Koin in shared/iOS/web.
    - Migrare HomeViewModel e la schermata informativa a HomeIntent, HomeUiState immutabile, messaggi interni distinti dagli Intent utente e reducer puro. MutableStateFlow privato, StateFlow read-only e collectAsStateWithLifecycle; composable puro con state/onIntent separato dal wiring. Constructor injection di GetAppInfo, logica comune e sentinella preservate. Non aggiungere loading, retry o Effect artificiali alla lettura locale; non anticipare ricerca o confronto non ancora implementati.
    - Aggiungere AndroidKoinGraphTest con KoinApplication isolata e fake: risoluzione di casi d'uso/ViewModel, binding mancante, identità delle risorse application-scoped, istanze ViewModel corrette e chiusura del container. HomeMviTest prova reducer puro, stato iniziale, Intent/transizioni deterministiche e assenza di side effect nel reducer. Il ViewModel deve restare testabile via costruttore senza avviare Koin globale; dispatcher di test ripristinati e risorse chiuse a fine test.
    - Estendere i test architetturali e le fixture negative per rifiutare Koin/annotazioni DI o presentation Intent/UiState/reducer Android in shared, senza vietare erroneamente classi di dominio. Controllare constructor injection e posizione dei moduli Android. Aggiornare README/CI con wiring, lifecycle e suite di migrazione, senza dichiarare completi browser o Apple.
    - Implementare android-koin-mvi nel runner: build androidApp autonoma con profilo Android/web, verifica delle versioni risolte e APK non vuoto, esecuzione mirata di AndroidKoinGraphTest e HomeMviTest con report nuovi e test realmente eseguiti. Avviare Application/Activity su API 26 e 36 e verificare la sentinella tramite UI, riusando/estendendo il runner Android senza trasformare una prova parziale in PASS complessivo. Zero test, skip, grafo errato, versione errata, runtime mancante o sentinella assente fanno fallire. Nessuna installazione automatica di runtime, nessun requisito Firefox/WebKit/Xcode per questo gate Android. Output/cache esterni e lock frozen restano obbligatori.
    - Requirements: `R2.AC1`, `R2.AC2`, `R2.AC3`, `R2.AC4`, `NFR1`
    - Design: Components And Interfaces / Android — Koin e MVI; Components And Interfaces / Presentation e composizione; Architecture / Moduli e dipendenze; Testing Strategy; Verification Plan / Prove da implementare nei task
    - Verification:
      - command: ["python3", "-B", "tools/verify.py", "architecture"]
        expect_output: "PASS architecture"
        covers: ["R2.AC2", "R2.AC3", "R2.AC4"]
        timeout: 10m
      - command: ["python3", "-B", "tools/verify.py", "android-koin-mvi"]
        expect_output: "PASS android-koin-mvi"
        covers: ["R2.AC1", "R2.AC2", "R2.AC3", "R2.AC4"]
        timeout: 30m

- [x] 1. Conservare la base KMP e l'integrazione iniziale Android/web completate
  - [x] 1.1 Creare moduli, version catalog, wrapper e verifiche dei confini architetturali
    - Implementare `shared`, `androidApp`, `webApp` e progetto `iosApp` con le versioni approvate; predisporre package domain/data, visibilità internal e bootstrap senza UI condivisa.
    - Creare configurazione output esterni, lockfile, `tools/verify.py` con suite `architecture` e test del runner per suite sconosciuta, zero test, test fallito e pass legittimo. Il controllo architetturale deve rifiutare import vietati e fallire su una fixture negativa; vietare Compose/SwiftUI/DOM nel modulo comune.
    - Registrare anche Python nei probe di `.walden/environment.md`, senza cambiare approvazioni o fingerprint degli artefatti.
    - Requirements: `R2.AC2`, `R2.AC3`, `R2.AC4`, `NFR1`
    - Design: Architecture / Moduli e dipendenze; Architecture / Stack e compatibilità; Simplicity And Elegance Review; Testing Strategy
    - Verification:
      - command: ["python3", "-B", "tools/verify.py", "architecture"]
        expect_output: "PASS architecture"
        covers: ["R2.AC2", "R2.AC3", "R2.AC4"]
        timeout: 10m
  - [x] 1.2 Collegare il caso d'uso fake agli entry point Android/web e provarne l'avvio
    - Dopo 10.1 verificato e riverifica delle prove precedenti, completare schermata Compose Koin/MVI e pagina DOM, entrambe capaci di invocare lo stesso caso d'uso fake in shared e renderizzarne la sentinella. Preservare i binding e il flusso MVI Android; non ripristinare AppContainer/Factory manuali. Il codice SwiftUI esistente resta preservato ma non certificato da questo task.
    - Collegare variante JS a webApp e libreria Android ad androidApp. Implementare `integration-smoke-android-web` con profilo Android/web: compilare e avviare entrambe le app e verificare la sentinella tramite test UI Android e test browser. I soli test di stato/unitari non sostituiscono le prove di avvio.
    - Eseguire i test UI su Android API 26/36 e browser Chromium/Firefox/WebKit. Runtime mancanti, zero test o soli skip fanno fallire la suite; non installare runtime automaticamente. Nessun requisito Xcode per questa prova. Su incompatibilità sostanziale fermarsi al Design prima di costruire i flussi.
    - Requirements: `R2.AC1`, `R2.AC2`, `R2.AC3`, `NFR1`
    - Design: Architecture / Stack e compatibilità; Components And Interfaces / Presentation e composizione; Verification Plan / Prove da implementare nei task
    - Verification:
      - command: ["python3", "-B", "tools/verify.py", "integration-smoke-android-web"]
        expect_output: "PASS integration-smoke-android-web"
        covers: ["R2.AC1", "R2.AC2", "R2.AC3"]
        timeout: 45m

- [x] 11. Implementare il percorso di verifica Android autonomo
  - [x] 11.1 Introdurre il profilo Android e i controlli architetturali senza runtime differiti
    - Prerequisiti: catena approvata e richiesta esplicita di esecuzione. Ispezionare stato/evidenze storiche senza trattarle come certificazione attuale; nessuna nuova feature applicativa.
    - Aggiungere `verificationTargets=android` mantenendo all/android-web, coordinate e build standalone/composite. Configurare solo Android in shared; condizionare source set, dipendenze engine, configurazioni e output JS/Native senza cancellarli. Nessun Node/browser/Xcode/Native configurato o scaricato dal percorso Android.
    - Implementare `architecture-android`: stessi controlli su domain puro, data internal, UI/DI confinati, moduli e baseline; fixture negative realmente fallite. Separare discovery di esecuzioni browser/Apple senza cancellare test o ridurre le asserzioni comuni. Test runner per suite sconosciute, report vuoti, test falliti, zero test e skip-only.
    - Aggiungere test della selezione/propragazione del profilo nelle build root, shared e androidApp; i profili storici conservano i target originali. Aggiornare README e CI Android, preservando workflow/file locali non pertinenti e dichiarando roadmap separata.
    - Requirements: `R2.AC2`, `R2.AC3`, `R2.AC4`, `NFR1`
    - Design: Architecture / Profilo di verifica Android autonomo; Architecture / Moduli e dipendenze; Testing Strategy
    - Verification:
      - command: ["python3", "-B", "tools/verify.py", "architecture-android"]
        expect_output: "PASS architecture-android"
        covers: ["R2.AC2", "R2.AC3", "R2.AC4"]
        timeout: 10m

  - [x] 11.2 Implementare e provare baseline, grafo e avvio Android autonomi
    - Dopo 11.1, implementare `toolchain-android`: versioni effettive e plugin risolti, build standalone shared e androidApp con profilo android, test host/unitari mirati, AAR/APK non vuoti. Testare la propagazione anche nella composite build; assenza di qualunque dipendenza eseguibile dai runtime differiti, non solo omissione dei loro task.
    - Implementare `integration-smoke-android` riusando helper Android, AndroidKoinGraphTest, HomeMviTest e fixture sentinella; avvio reale Application/Activity/Compose su API 26/36 con Koin e MVI. Nessun nuovo sviluppo web/Apple e nessuna modifica al contratto originario android-koin-mvi.
    - Test negativi di runner per versioni errate, APK mancante, runtime assente, sentinella mancante e report vuoti; output esterni nuovi e lock frozen. Aggiornare probe/CI/README Android senza rendere Node/Xcode un prerequisito.
    - Requirements: `R2.AC1`, `R2.AC2`, `R2.AC3`, `R2.AC4`, `NFR1`
    - Design: Architecture / Stack e compatibilità; Architecture / Profilo di verifica Android autonomo; Components And Interfaces / Android — Koin e MVI; Verification Plan
    - Verification:
      - command: ["python3", "-B", "tools/verify.py", "toolchain-android"]
        expect_output: "PASS toolchain-android"
        covers: ["R2.AC1", "R2.AC2", "R2.AC3", "R2.AC4"]
        timeout: 30m
      - command: ["python3", "-B", "tools/verify.py", "integration-smoke-android"]
        expect_output: "PASS integration-smoke-android"
        covers: ["R2.AC1", "R2.AC2", "R2.AC3"]
        timeout: 30m

  - [x] 11.3 Aggiungere le prove Android-host delle fixture comuni già implementate
    - Dopo 11.2, aggiungere domain-validation-android, domain-calendar-android e domain-weather-android. Eseguire QueryValidationTest, ComparisonPlanTest e WeatherSemanticsTest in commonTest su Android-host/JVM con profilo android, senza copiare logica/fixture o ridurre casi già presenti.
    - Provare input invalidi/zero HTTP, Clock/fuso, calendario N+1, bisestili/cross-year, anno stabile, paginazione lazy e semantica WMO/null/zero/ignoto/provenienza. Correggere eventuali regressioni reali, non ridurre assert o fare passare i vecchi gate con runtime esclusi.
    - Nuovi report con nomi test attesi e almeno un test eseguito per classe; test negativi del runner contro classe assente/report vecchio/skip-only. Le tre suite certificano Android-host, non la UI o la compatibilità JS/Native.
    - Requirements: `R4.AC2`, `R4.AC3`, `R4.AC4`, `R4.AC5`, `R4.AC6`, `R4.AC7`, `R3.AC1`, `R3.AC2`, `R3.AC4`, `R3.AC5`, `R3.AC6`, `R5.AC1`, `R5.AC2`, `R5.AC3`, `R5.AC4`, `R5.AC5`, `R6.AC1`, `R6.AC5`, `NFR1`, `NFR2`
    - Design: Components And Interfaces / Validazione e pianificazione; Data Models / Calendario, bisestili e allineamento; Testing Strategy; Architecture / Sequenza di consegna e storia delle evidenze
    - Verification:
      - command: ["python3", "-B", "tools/verify.py", "domain-validation-android"]
        expect_output: "PASS domain-validation-android"
        covers: ["R4.AC2", "R4.AC3", "R4.AC4", "R4.AC5", "R4.AC6", "R4.AC7", "R3.AC4"]
        timeout: 15m
      - command: ["python3", "-B", "tools/verify.py", "domain-calendar-android"]
        expect_output: "PASS domain-calendar-android"
        covers: ["R5.AC1", "R5.AC2", "R5.AC3", "R5.AC4", "R5.AC5", "R6.AC1"]
        timeout: 15m
      - command: ["python3", "-B", "tools/verify.py", "domain-weather-android"]
        expect_output: "PASS domain-weather-android"
        covers: ["R3.AC1", "R3.AC2", "R3.AC5", "R3.AC6", "R6.AC5"]
        timeout: 15m

- [x] 3. Implementare il layer data Open-Meteo con test contrattuali Android-host
  - [x] 3.1 Implementare geocoding e caso d'uso di ricerca
    - Dopo 11.3, creare/completare LocationRepository, DTO internal, mapping e SearchLocations nel codice comune senza duplicare i contratti esistenti. Parametri codificati, risultati/coordinate/contesto preservati, nessuna ricerca vuota.
    - GeocodingContractTest con MockEngine: omonimi, selezione, caratteri speciali, vuoto/risultati assenti, rete, campi opzionali e fuso non utilizzabile. Implementare data-geocoding-android, mirata Android-host; i messaggi visibili restano nel task 5.1.
    - Requirements: `R1.AC1`, `R1.AC2`, `R1.AC3`, `R1.AC4`, `R1.AC5`, `R1.AC6`, `NFR2`, `NFR3`
    - Design: Components And Interfaces / Ricerca geografica; Open-Meteo Integration / Geocoding; Error Handling
    - Verification:
      - command: ["python3", "-B", "tools/verify.py", "data-geocoding-android"]
        expect_output: "PASS data-geocoding-android"
        covers: ["R1.AC1", "R1.AC2", "R1.AC3", "R1.AC4", "R1.AC5", "R1.AC6"]
        timeout: 15m

  - [x] 3.2 Implementare archivio ERA5, parsing rigoroso e provenienza
    - Dopo 3.1, completare WeatherRepository/implementazione con quattro variabili giornaliere, Celsius e fuso selezionato. Validare date, unità, array e numeri; preservare coordinate griglia e rianalisi ERA5. Media dal provider, non calcolata da min/max.
    - ArchiveContractTest con fixture comuni: richiesta esatta, zero/null/array opzionale assente, codice ignoto, campi aggiuntivi, array incoerenti, duplicati/date fuori finestra, fuso errato, fuso dispositivo diverso e valori non finiti. Suite data-archive-android su Android-host, senza rete reale.
    - Requirements: `R3.AC1`, `R3.AC2`, `R3.AC3`, `R3.AC4`, `R3.AC5`, `R3.AC6`, `R6.AC5`, `NFR2`
    - Design: Open-Meteo Integration / Archivio storico; Data Models; Security And Service Conditions
    - Verification:
      - command: ["python3", "-B", "tools/verify.py", "data-archive-android"]
        expect_output: "PASS data-archive-android"
        covers: ["R3.AC1", "R3.AC2", "R3.AC3", "R3.AC4", "R3.AC5", "R3.AC6", "R6.AC5"]
        timeout: 15m

  - [x] 3.3 Implementare copertura, finestre, scheduler ed errori HTTP
    - Dopo 3.2, unione/deduplicazione finestre, chunk di massimo 366 date, massimo due richieste in volo e almeno un secondo fra avvii. Scheduler condiviso da geocoding e archivio; Clock e attese finti.
    - Gestire timeout 30 secondi, 429/Retry-After e pausa coda, offline/5xx, pre-1940 e coda recente non pubblicata. Un 400 non interpretabile resta errore, nessun fallback forecast o taglio silenzioso.
    - RetrievalPolicyTest su contatori, intervalli sovrapposti, descrittori conservati e zero HTTP fuori copertura. Suite data-policy-android con profilo Android e prove mirate host.
    - Requirements: `R7.AC2`, `R7.AC3`, `R7.AC4`, `R7.AC7`, `NFR2`, `NFR3`
    - Design: Components And Interfaces / Recupero del confronto; Open-Meteo Integration / Copertura, pubblicazione e risorse; Error Handling
    - Verification:
      - command: ["python3", "-B", "tools/verify.py", "data-policy-android"]
        expect_output: "PASS data-policy-android"
        covers: ["R7.AC2", "R7.AC3", "R7.AC4", "R7.AC7"]
        timeout: 15m

- [x] 4. Comporre i casi d'uso condivisi per la consegna Android
  - [x] 4.1 Implementare snapshot progressivi e recupero parziale della query
    - Dopo 3.3, GetWeatherComparison con query inviata immutabile, risultati per finestra, progressi, parziale leggibile e retry esplicito solo delle finestre fallite/non caricate. Cancellazione strutturata, CancellationException non convertita in errore.
    - ComparisonExecutionTest con repository/scheduler fake: N+1 anche con errori, parziale, draft modificato ma non inviato, retry query originale, timeout e cancellazione. Suite comparison-execution-android su Android-host; nessun engine/bridge Apple o JS.
    - Requirements: `R5.AC1`, `R6.AC3`, `R7.AC1`, `R7.AC2`, `R7.AC3`, `R7.AC4`, `R7.AC5`, `R7.AC6`, `NFR3`
    - Design: Components And Interfaces / Recupero del confronto; Components And Interfaces / Presentation e composizione; Error Handling
    - Verification:
      - command: ["python3", "-B", "tools/verify.py", "comparison-execution-android"]
        expect_output: "PASS comparison-execution-android"
        covers: ["R5.AC1", "R6.AC3", "R7.AC1", "R7.AC2", "R7.AC3", "R7.AC4", "R7.AC5", "R7.AC6"]
        timeout: 15m

- [x] 12. Collegare bootstrap ed engine Android senza bridge differiti
  - [x] 12.1 Implementare grafo applicativo, ownership e cancellazione Android
    - Dopo 4.1, collegare OkHttp e bootstrap shared manuale alle API pubbliche usate dai moduli Koin Android. Risorse application-scoped, ViewModel con injection da costruttore, nessun Koin in shared; nessuna nuova implementazione Darwin/Js/façade Swift.
    - BootstrapTest e AndroidBootstrapTest: risoluzione dei casi d'uso con engine di test, chiusura idempotente, cancellazione e isolamento di due grafi/sessioni; distruggere un ViewModel non chiude il client condiviso né interrompe l'altro consumer. Verificare sul runtime Android anche la factory dell'engine reale senza API live.
    - Implementare bootstrap-android con test host e strumentati mirati su API 26/36, report nuovi e lock frozen. Deriva la sola porzione Android del vecchio 4.2; non certifica platform-bridges multipiattaforma.
    - Requirements: `R2.AC1`, `R2.AC2`, `R2.AC3`, `R2.AC4`, `R7.AC8`, `NFR1`, `NFR3`
    - Design: Components And Interfaces / Presentation e composizione; Components And Interfaces / Android — Koin e MVI; Architecture / Riattivazione futura di iOS e web
    - Verification:
      - command: ["python3", "-B", "tools/verify.py", "bootstrap-android"]
        expect_output: "PASS bootstrap-android"
        covers: ["R2.AC1", "R2.AC2", "R2.AC3", "R2.AC4", "R7.AC8"]
        timeout: 30m

- [x] 14. Allineare dati e presentation al Design del 23 dicembre 2026
  - [x] 14.1 Estendere i modelli domain per un catalogo aperto di metriche giornaliere
    - Dopo i completamenti 12.1/5.1 e il preflight Walden, introdurre DailyMetricDescriptor, DailyMetricValue e ID stabili nel solo shared/domain. Preservare valori numerici, testuali, codici e dati temporali secondo il descrittore, unità e stati mancanti/non interpretabili. Nessun enum chiuso di quattro metriche, JSON grezzo, stringa UI o dipendenza di presentation nel domain.
    - Estendere DailyWeather senza duplicare l'origine delle metriche note: gli accessori compatibili di min/media/max/WMO devono concordare con il valore canonico. Conservare zero/null/ignoto, date e provenienza senza calcolare medie o aggregazioni del periodo.
    - Aggiungere DailyMetricModelTest in commonTest eseguito su Android-host/JVM: variabile aggiuntiva, ID univoci, tipi/unità, stati per metrica, compatibilità dei campi noti e copie immutabili. Implementare domain-metrics-android con controllo della classe/casi eseguiti e regressione WeatherSemanticsTest; nessuna duplicazione JS/Native o nuova dipendenza commonTest implicita.
    - Requirements: `R2.AC2`, `R2.AC4`, `R3.AC1`, `R3.AC2`, `R3.AC3`, `R3.AC4`, `R3.AC5`, `R3.AC6`, `NFR1`, `NFR2`
    - Design: Data Models; Components And Interfaces / Presentation e composizione; Open-Meteo Integration / Archivio storico
    - Verification:
      - command: ["python3", "-B", "tools/verify.py", "domain-metrics-android"]
        expect_output: "PASS domain-metrics-android"
        covers: ["R2.AC2", "R2.AC4", "R3.AC1", "R3.AC2", "R3.AC3", "R3.AC4", "R3.AC5", "R3.AC6"]
        timeout: 15m

  - [x] 14.2 Preservare tutte le variabili giornaliere dal parser agli snapshot
    - Dopo 14.1, estendere parser/mapper Data e proiezioni domain degli snapshot per conservare tutte le serie climatiche di daily con unità da daily_units, senza scarto tramite ignoreUnknownKeys. Escludere daily.time e metadati tecnici dal catalogo; non modificare l'URL per richiedere nuove variabili, modello ERA5 o politica delle finestre.
    - Validare asse delle date, lunghezze, tipi/unità e coerenza dei descrittori dello stesso ID fra finestre. Distinguere variabile non interpretabile da errore strutturale malformedResponse; niente conversioni inventate o indebolimento dei controlli sulle metriche note. Le variabili aggiuntive devono sopravvivere a paginazione del giorno, deduplicazione, snapshot progressivi e retry, con i parziali già ricevuti invariati.
    - Implementare data-metrics-android: DailyMetricArchiveTest con MockEngine e DailyMetricSnapshotTest con repository fake. Fixture con una quinta variabile non nota alla UI, testo/codice/tempo, soli null, variabile solo in alcuni anni o arrivata tardi, unità assente/incompatibile, tipo non interpretabile, array malformato e metadati da escludere. Assert sui valori fino a snapshot.day, non sul solo DTO. Riusare i test contrattuali archivio/orchestrazione come regressione mirata senza rete reale.
    - Requirements: `R3.AC1`, `R3.AC2`, `R3.AC3`, `R3.AC4`, `R3.AC5`, `R3.AC6`, `R6.AC1`, `R6.AC5`, `R7.AC4`, `R7.AC5`, `R7.AC6`, `NFR2`, `NFR3`
    - Design: Open-Meteo Integration / Archivio storico; Data Models; Components And Interfaces / Recupero del confronto; Testing Strategy
    - Verification:
      - command: ["python3", "-B", "tools/verify.py", "data-metrics-android"]
        expect_output: "PASS data-metrics-android"
        covers: ["R3.AC1", "R3.AC2", "R3.AC3", "R3.AC4", "R3.AC5", "R3.AC6", "R6.AC1", "R6.AC5", "R7.AC4", "R7.AC5", "R7.AC6"]
        timeout: 20m

  - [x] 14.3 Completare e provare il calendario nativo unico di intervallo Android
    - Dopo 14.2 e con 5.1 preservato, ispezionare/riusare QueryDateRangePicker già presente. Completare Material 3 DateRangePicker a schermo intero: riapertura dal draft, conferma atomica tramite SelectDateRange, Annulla/Back senza modifiche e conferma disabilitata su selezione incompleta. Niente due picker indipendenti o campi liberi come modalità primaria.
    - Verificare e correggere i limiti di anni del controllo per non restringere silenziosamente il calendario di dominio 1–9999. Riepilogo locale e adapter ISO da mezzanotte UTC, indipendente dal fuso dispositivo; validazione futura nel fuso della località resta shared. Nessuna richiesta meteo alla sola selezione delle date.
    - Implementare android-date-range con QueryDateRangeTest host e AndroidDateRangeFlowTest strumentato su API 26/36: selezione reale dei giorni, singolo giorno, cambio mese/anno, bisestile, UTC/cambio ora, annullamento/Back, selezione incompleta, riapertura, rotazione e focus. Mantenere le prove di validazione dei casi impossibili via intent; non usarle al posto dell'interazione con il calendario. Test automatici di semantics/testo ingrandito; certificazione umana TalkBack resta 13.2.
    - Requirements: `R4.AC1`, `R4.AC3`, `R4.AC4`, `R4.AC6`, `R4.AC7`, `R8.AC2`, `NFR2`, `NFR4`
    - Design: Presentation And Accessibility / Calendario nativo per la selezione dell'intervallo; Components And Interfaces / Android — Koin e MVI; Testing Strategy
    - Verification:
      - command: ["python3", "-B", "tools/verify.py", "android-date-range"]
        expect_output: "PASS android-date-range"
        covers: ["R4.AC1", "R4.AC3", "R4.AC4", "R4.AC6", "R4.AC7", "R8.AC2"]
        timeout: 30m

  - [x] 14.4 Rendere la ricerca la home iniziale e le informazioni una destinazione secondaria
    - Dopo 14.3, modificare il wiring di MainActivity per aprire direttamente ClimateScreen con ClimateViewModel, senza pagina introduttiva o pulsante obbligatorio per entrare nella ricerca. Mantenere località, calendario, N, invio e risultati nel contesto della home; nessuna richiesta automatica al solo avvio.
    - Conservare HomeScreen/HomeViewModel come informazioni tecniche facoltative: ritorno con draft/query e snapshot invariati, rotazione senza rilancio; Back dalla home non conduce alla pagina introduttiva. Non introdurre nuovi framework di navigazione, duplicazione del form o persistenza oltre il lifecycle già previsto.
    - Implementare android-home con AndroidHomeFlowTest su API 26/36, avviando la vera MainActivity e senza sostituire il suo content con il solo composable. Verificare destinazione iniziale, controlli raggiungibili, zero chiamate all'avvio, selezione/query, andata/ritorno dalle informazioni, Back e rotazione con stato e contatori preservati. Completare gli assert sui risultati e sulla metrica nel successivo 5.2.
    - Adeguare il driver dei test di avvio/sentinella alla destinazione informativa secondaria, senza eliminare l'assert sulla sentinella o indebolire le prove storiche. Le checkbox dei vecchi task restano storia, non nuova attestazione; la prova della home diretta è aggiuntiva. Aggiornare README/CI Android.
    - Requirements: `R2.AC1`, `R1.AC1`, `R1.AC3`, `R4.AC1`, `R6.AC3`, `R8.AC2`, `NFR1`, `NFR4`
    - Design: Presentation And Accessibility / Home e navigazione del flusso principale; Components And Interfaces / Presentation e composizione; Testing Strategy
    - Verification:
      - command: ["python3", "-B", "tools/verify.py", "android-home"]
        expect_output: "PASS android-home"
        covers: ["R2.AC1", "R1.AC1", "R1.AC3", "R4.AC1", "R6.AC3", "R8.AC2"]
        timeout: 30m

  - [x] 14.5 Implementare catalogo e selezione dinamica della metrica nello stato MVI
    - Dopo 14.4, introdurre selectedMetricId e SelectMetric su Android, non in shared. Derivare il catalogo dall'unione delle variabili di tutta la query, non dal primo anno/giorno o dalla pagina corrente. Conservare le metriche richieste ma assenti e quelle ricevute con soli null; nessun enum chiuso di quattro tab. Ordine: media, massima, minima, meteo, poi aggiuntive per ID; niente duplicati o rimozioni durante gli aggiornamenti della query.
    - Default temperatura media all'inizio e dopo nuova query valida; invio invalido lascia la selezione precedente. Preservare metrica e pagina su cambio giorno, selezione, snapshot progressivi e retry; cambio tab non modifica query/posizione/pagina né chiama repository, HTTP o ricostruzione del piano. Le nuove query non ereditano il catalogo della precedente e le risposte obsolete non lo contaminano.
    - Implementare android-metric-state con AndroidMetricStateTest host su reducer/ViewModel e contatori fake: default, invio valido/invalido, ID non nel catalogo, scoperta tardiva di una metrica, null, assenza per anno, ordine stabile, reset nuova query e assenza di chiamate al cambio tab. Il renderer e la verifica dei tab effettivi restano in 5.2.
    - Requirements: `R3.AC1`, `R3.AC2`, `R3.AC5`, `R6.AC1`, `R6.AC3`, `R7.AC4`, `R7.AC5`, `R7.AC6`, `R7.AC8`, `NFR2`, `NFR3`
    - Design: Components And Interfaces / Presentation e composizione; Presentation And Accessibility / Storico per anno e tab della tipologia di dato; Testing Strategy
    - Verification:
      - command: ["python3", "-B", "tools/verify.py", "android-metric-state"]
        expect_output: "PASS android-metric-state"
        covers: ["R3.AC1", "R3.AC2", "R3.AC5", "R6.AC1", "R6.AC3", "R7.AC4", "R7.AC5", "R7.AC6", "R7.AC8"]
        timeout: 15m

- [x] 5. Implementare e testare la presentation Android
  - [x] 5.1 Implementare ricerca, selezione località e modulo query Compose
    - Dopo 12.1, ClimateViewModel MVI, ClimateIntent/ClimateUiState e reducer puro con constructor injection dai moduli Koin. Form completo, errori per campo, selezione esplicita, etichette contestuali, N e date comprensive di anno. Compose emette Intent e osserva StateFlow con collectAsStateWithLifecycle; niente accessi ai repository nella logica di presentation o regole calendario duplicate.
    - AndroidQueryFlowTest con fake: ricerca, omonimi, selezione, vuoto/rete, edit/Submit, input invalido con messaggio e zero HTTP. Reducer, grafo isolato e ViewModel testabile direttamente; suite android-query con UI Compose su API 26/36. Side effect in viewModelScope e messaggi interni ordinati, scarto risposte geografiche obsolete.
    - Requirements: `R1.AC1`, `R1.AC2`, `R1.AC3`, `R1.AC4`, `R1.AC5`, `R1.AC6`, `R4.AC1`, `R4.AC2`, `R4.AC3`, `R4.AC4`, `R4.AC5`, `R4.AC6`, `R4.AC7`, `NFR1`
    - Design: Components And Interfaces / Android — Koin e MVI; Components And Interfaces / Presentation e composizione; Presentation And Accessibility
    - Verification:
      - command: ["python3", "-B", "tools/verify.py", "android-query"]
        expect_output: "PASS android-query"
        covers: ["R1.AC1", "R1.AC2", "R1.AC3", "R1.AC4", "R1.AC5", "R1.AC6", "R4.AC1", "R4.AC2", "R4.AC3", "R4.AC4", "R4.AC5", "R4.AC6", "R4.AC7"]
        timeout: 30m

  - [x] 5.2 Implementare confronto Compose, stati degradati e semantica accessibile
    - Dopo 5.1 e 14.1–14.5, completare il codice WIP senza trattarlo come verificato. Nella home renderizzare lista N+1, anno a sinistra e una sola metrica a fianco: riferimento per primo, poi anni decrescenti, paginazione senza tagli. Mantenere sopra i tab il selettore della posizione giornaliera; etichette con data/anni effettivi anche per periodi cross-year/multi-anno, nessun aggregato del periodo.
    - Renderizzare tab Material dinamici per tutte le variabili climatiche ricevute, inclusa almeno una quinta metrica non nota alla UI. Default media, formattatori noti °C/WMO e fallback testuale per ID/unità delle altre; stato esplicito per unità assente o dato non interpretabile. Escludere date/metadati dai tab. Cambiare tab aggiorna tutta la lista senza nuove richieste e senza perdita di selezione/pagina; tab scorrevoli quando necessario, lista senza scroll orizzontale obbligatorio.
    - Conservare tutti i motivi di indisponibilità per metrica/anno, loading/progressi e risultati parziali. Media nulla non nasconde una massima valida; codice ignoto resta condizione sconosciuta. Draft distinto dalla query inviata; attribuzioni con link, rianalisi e informativa restano disponibili indipendentemente dal tab. Effect solo se necessari, senza replay.
    - AndroidComparisonFlowTest: partire dalla home reale e provare dati da risposta MockEngine fino alla riga visibile, non soltanto stato UI iniettato. Controllare quinta metrica preservata end-to-end, scoperta tardiva, null/zero/ignoto, dati solo per alcuni anni, assenza delle metriche non selezionate nelle righe, ordine e default. Verificare contatori HTTP invariati al cambio tab, query immutabile, parziale e motivi, retry, completamenti invertiti, requestId/cancel, rotazione e ritorno dalle informazioni senza rilancio o perdita di metrica/pagina. Semantica TalkBack, annunci, testo ingrandito e distinzioni non basate sul solo colore; suite android-comparison su API 26/36 con fake e grafo isolato.
    - Requirements: `R3.AC1`, `R3.AC2`, `R3.AC3`, `R3.AC5`, `R3.AC6`, `R6.AC1`, `R6.AC2`, `R6.AC3`, `R6.AC4`, `R6.AC5`, `R7.AC1`, `R7.AC2`, `R7.AC3`, `R7.AC4`, `R7.AC5`, `R7.AC6`, `R7.AC7`, `R7.AC8`, `R8.AC2`, `R8.AC3`, `R8.AC4`, `NFR2`, `NFR3`, `NFR4`
    - Design: Components And Interfaces / Android — Koin e MVI; Presentation And Accessibility / Storico per anno e tab della tipologia di dato; Presentation And Accessibility / Home e navigazione del flusso principale; Error Handling; Security And Service Conditions
    - Verification:
      - command: ["python3", "-B", "tools/verify.py", "android-comparison"]
        expect_output: "PASS android-comparison"
        covers: ["R3.AC1", "R3.AC2", "R3.AC3", "R3.AC5", "R3.AC6", "R6.AC1", "R6.AC2", "R6.AC3", "R6.AC4", "R6.AC5", "R7.AC1", "R7.AC2", "R7.AC3", "R7.AC4", "R7.AC5", "R7.AC6", "R7.AC7", "R7.AC8", "R8.AC2", "R8.AC3", "R8.AC4"]
        timeout: 30m

- [ ] 15. Applicare la revisione delle righe e della paginazione
  - [ ] 15.1 Mostrare data e solo valore, heading della metrica e pagine da 20 con chevron
    - Dopo 5.2 e il preflight Walden, aggiornare la presentation Android senza modificare query, provider, modello condiviso o set di variabili richieste. Ogni riga mostra la data completa locale effettiva senza «Storico + anno» o doppione anno/data, e solo il valore con unità o motivo di indisponibilità senza prefissi «Meteo:», «Temperatura media:» o «dato:». Per giorni non esistenti indicare chiaramente la posizione nominale non applicabile, senza inventare una data valida.
    - Mantenere un indicatore testuale separato per la sola serie di riferimento. Dopo i tab e sopra la lista mostrare come heading il nome della metrica selezionata, aggiornato insieme ai valori. Conservare nelle semantics data, metrica, riferimento quando pertinente e valore/unità o motivo, anche se il nome della metrica non è più ripetuto visivamente nella riga. Mantenere default media e catalogo aperto per tutte le variabili ricevute.
    - Impostare `SERIES_PAGE_SIZE = 20` in un'unica fonte usata da renderer e navigazione MVI. Sostituire «Anni prima»/«Anni dopo» con IconButton a chevron sinistro e destro ai lati del testo centrale `Serie a-b di n`; sinistro = pagina precedente, destro = successiva, offset a passi di 20. Il totale include tutte le N+1 serie, riferimento e indisponibili compresi. Con 21 serie mostrare 1-20 e poi 21-21; disabilitare le icone ai limiti senza nasconderle, non circolare, evitare intervalli invalidi nello stato vuoto.
    - Esporre «Pagina precedente»/«Pagina successiva» e stato abilitato alle tecnologie assistive; target di almeno 48 dp, riepilogo centrato e leggibile con testo ingrandito. Conservare tag stabili, selezione della metrica, giorno, query e risultati su cambio pagina, retry, rotazione e ritorno dalle informazioni. Il cambio tab o pagina non deve avviare HTTP.
    - Aggiungere AndroidCompactResultsTest host e AndroidCompactResultsFlowTest strumentato sulla vera MainActivity con MockEngine. Provare 0/1/19/20/21/39/40/41 elementi, limiti, ultime pagine ridotte e navigazione senza duplicati/salti; usare fixture di sola presentation per 0/1 quando non rappresentabili da una query valida con N positivo. Verificare date cross-year/bisestili, valori senza prefissi per metriche note e aggiuntive, heading aggiornato, indicatore del riferimento e semantics complete.
    - Implementare `android-compact-results` riusando gli helper del runner: test host mirati e tutti i casi UI su API 26/36, nessuna API live. Controllare nomi e stati delle icone, loro posizione ai lati del riepilogo, assenza dei vecchi pulsanti testuali, font ingrandito realmente applicato, contatori HTTP invariati e conservazione dello stato. Adeguare le fixture di paginazione di confronto/stato affinché superino 20 elementi: non limitarsi a sostituire i valori attesi da 5 a 20 in scenari che non cambiano più pagina. Mantenere tutti i casi di regressione esistenti e aggiornare README/CI.
    - Requirements: `R3.AC1`, `R3.AC2`, `R3.AC3`, `R3.AC4`, `R3.AC5`, `R6.AC1`, `R6.AC2`, `R6.AC3`, `R7.AC4`, `R8.AC2`, `R8.AC3`, `R8.AC4`, `NFR2`, `NFR3`, `NFR4`
    - Design: Presentation And Accessibility / Storico per anno e tab della tipologia di dato; Options Considered / Righe compatte: data e valore contro etichette ripetute; Testing Strategy; Verification Plan
    - Verification:
      - command: ["python3", "-B", "tools/verify.py", "android-compact-results"]
        expect_output: "PASS android-compact-results"
        covers: ["R3.AC1", "R3.AC2", "R3.AC3", "R3.AC4", "R3.AC5", "R6.AC1", "R6.AC2", "R6.AC3", "R7.AC4", "R8.AC2", "R8.AC3", "R8.AC4"]
        timeout: 30m
      - command: ["python3", "-B", "tools/verify.py", "android-comparison"]
        expect_output: "PASS android-comparison"
        covers: ["R3.AC1", "R3.AC2", "R3.AC3", "R3.AC5", "R6.AC1", "R6.AC2", "R6.AC3", "R7.AC4", "R8.AC2", "R8.AC3", "R8.AC4"]
        timeout: 30m

- [ ] 13. Consolidare accettazione e accessibilità della sola release Android
  - [ ] 13.1 Implementare scenari di accettazione Android e regressione della release
    - Dopo 14.1–14.5, 5.2 e 15.1, fixture comuni e test AndroidAcceptanceTest end-to-end dall'avvio reale in home → ricerca → calendario nativo → query → confronto su API 26/36. Legnano 1–30 agosto 2025/N=20: navigare e verificare tutte le 21 serie e le 30 date attraverso ogni tab generato, con una fixture aggiuntiva che produca più di quattro metriche. Assert su data completa, solo valore/unità o motivo, heading della metrica e riferimento separato. Per le 21 serie verificare pagine da 20 e 1 riga con chevron ai lati di `Serie 1-20 di 21`/`Serie 21-21 di 21`, stati disabilitati ai limiti e default media; cambio tab e pagina non incrementano HTTP. Nessuna verifica limitata al numero di invocazioni del caso d'uso.
    - Coprire selezione fra omonimi, input invalidi, cross-year, bisestili, anno stabile con Clock diverso, fuso dispositivo diverso, null/ignoto, pre-1940, coda non pubblicata, rete/429/parziale/retry e vecchia risposta tardiva. Assert su etichette, fonte/link/rianalisi e query inviata distinta dal draft.
    - Implementare acceptance-android che riesegue la regressione Android di questa release (suite attive 11–12, 3–5, 14.1–14.5, 15.1 e scenari finali), senza invocare suite storiche JS/Apple. Riusare output/helper e controllare test realmente eseguiti; test piano lazy e deduplicazione sotto N/intervalli grandi, senza tetto arbitrario. Aggiornare CI/README al perimetro dimostrato.
    - Requirements: `R1.AC1`, `R1.AC2`, `R1.AC3`, `R1.AC4`, `R1.AC5`, `R1.AC6`, `R2.AC1`, `R3.AC1`, `R3.AC2`, `R3.AC3`, `R3.AC4`, `R3.AC5`, `R3.AC6`, `R4.AC1`, `R4.AC2`, `R4.AC3`, `R4.AC4`, `R4.AC5`, `R4.AC6`, `R4.AC7`, `R5.AC1`, `R5.AC2`, `R5.AC3`, `R5.AC4`, `R5.AC5`, `R6.AC1`, `R6.AC2`, `R6.AC3`, `R6.AC4`, `R6.AC5`, `R7.AC1`, `R7.AC2`, `R7.AC3`, `R7.AC4`, `R7.AC5`, `R7.AC6`, `R7.AC7`, `R7.AC8`, `NFR1`, `NFR2`, `NFR3`
    - Design: Testing Strategy; Verification Plan / Prove da implementare nei task; Failure Modes And Tradeoffs
    - Verification:
      - command: ["python3", "-B", "tools/verify.py", "acceptance-android"]
        expect_output: "PASS acceptance-android"
        covers: ["R1.AC1", "R1.AC2", "R1.AC3", "R1.AC4", "R1.AC5", "R1.AC6", "R2.AC1", "R3.AC1", "R3.AC2", "R3.AC3", "R3.AC4", "R3.AC5", "R3.AC6", "R4.AC1", "R4.AC2", "R4.AC3", "R4.AC4", "R4.AC5", "R4.AC6", "R4.AC7", "R5.AC1", "R5.AC2", "R5.AC3", "R5.AC4", "R5.AC5", "R6.AC1", "R6.AC2", "R6.AC3", "R6.AC4", "R6.AC5", "R7.AC1", "R7.AC2", "R7.AC3", "R7.AC4", "R7.AC5", "R7.AC6", "R7.AC7", "R7.AC8"]
        timeout: 120m

  - [ ] 13.2 Completare accessibilità Android con verbale umano TalkBack
    - Dopo 13.1, estendere test di semantics, focus, nomi/valori, annunci e testo non basato solo sul colore; correggere difetti su controlli e risultati. Test con testo ingrandito su API 26/36.
    - Un operatore esegue con TalkBack il flusso completo su API 26 e 36: home diretta, ricerca/selezione, calendario nativo con conferma/annullamento, N, validazione, loading/errori, tab dinamici compresa una metrica aggiuntiva, paginazione giorni/anni, parziale e retry, ritorno dalle informazioni e attribuzioni. Verificare heading della metrica, nomi/stato selezionato dei tab, lettura di data/metrica/unità o motivo anche senza prefissi visivi, indicatore del riferimento, nomi/stati dei chevron e riepilogo della pagina, focus preservato e target interattivi accessibili. Registrare casi, dispositivo/OS, tecnologia assistiva, data ed esito in tests/manual/accessibility-android.json; non generare attestazioni umane dal runner.
    - Implementare accessibility-android: rieseguire test automatici mirati e validare il verbale contro hash dei sorgenti Android/shared/build/fixture verificati, escluso il verbale stesso e senza dipendere da sorgenti/bridge congelati. Verbale assente/stale, casi non eseguiti o difetti aperti falliscono. Aggiornare matrice README senza dichiarare VoiceOver, browser o Safari verificati.
    - Requirements: `R8.AC2`, `R8.AC3`, `R8.AC4`, `R2.AC1`, `NFR1`, `NFR4`
    - Design: Presentation And Accessibility; Testing Strategy; Verification Plan; Architecture / Riattivazione futura di iOS e web
    - Verification:
      - command: ["python3", "-B", "tools/verify.py", "accessibility-android"]
        expect_output: "PASS accessibility-android"
        covers: ["R8.AC2", "R8.AC3", "R8.AC4", "R2.AC1"]
        timeout: 45m

## Roadmap differita — non eseguibile e fuori dal contratto della release Android

Questi elementi **non sono task completati né foglie pending attive**. La riattivazione richiede revisione di scope, matrice e piano approvati; nessun nuovo sviluppo specifico è autorizzato ora. Gli ID originari restano riferimenti storici riservati, non assegnati ad altro lavoro.

Alla riattivazione, i task UI iOS/web dovranno includere ricerca direttamente in home, lista per anno e catalogo aperto di tab con default media, usando tutte le variabili giornaliere preservate da shared. Per il range unico occorre verificare le API native delle piattaforme supportate; in particolare non assumere un controllo HTML nativo di intervallo e non sostituirlo silenziosamente con due date picker o una UI custom. Tale verifica e l'eventuale revisione restano lavoro futuro, non prerequisiti Android.

| Riferimento originario | Sviluppo congelato | Prove future da recuperare | Prerequisiti alla riattivazione |
| --- | --- | --- | --- |
| 1.3 | Migrazione/toolchain Apple, lock Native, framework statico ClimateShared ARM64, import e entry point SwiftUI | toolchain-apple e integration-smoke-apple: framework non vuoto, import Swift e XCUITest della sentinella, output esterni e lock frozen | Rivalidare baseline storica Xcode 26.4/simulatore 26.4/deployment iOS 16; installazioni con consenso distinto; nessun PASS senza runtime |
| 9.1 | Recupero commonTest sui runtime JS/Native e dei nuovi test data/orchestrazione condivisi | domain-validation, domain-calendar, domain-weather e contratti dati su tutti i runtime riattivati, stesse fixture, report per runtime, zero test/skip-only falliscono | Dopo toolchain e smoke dei target riattivati; correggere incompatibilità senza copie della logica o assert ridotti |
| 4.2, porzione iOS/web | Engine Darwin/Js, bootstrap specifici, façade Apple a callback, DTO/enum esportabili/date ISO e handle cancel | platform-bridges: XCTest SharedBridgeTests, main thread, errore come valore, cancel doppio, rilascio risorse e sessioni isolate | API comuni riallineate e gate runtime recuperati; porzione Android ora nel nuovo 12.1 |
| 6.1 | ObservableObject MainActor e modulo ricerca/query SwiftUI | ios-query: omonimi, vuoto/rete, selezione/input, invalidi senza HTTP, XCTest/XCUITest | Bridge e toolchain Apple verificati, nessuna logica calendario duplicata |
| 6.2 | Confronto SwiftUI, paginazione, errori/parziale/retry, fonte e attribuzioni, Dynamic Type/VoiceOver | ios-comparison: snapshot stabile, race/cancel, main thread, valori/indisponibilità e semantica | Dopo ricerca/query iOS; VoiceOver umano nella futura matrice assistiva |
| 7.1 | Form DOM Kotlin/JS, label/controlli nativi, textContent, controller con scope | web-query: omonimi, vuoto/rete, selezione, invalidi zero HTTP, focus e invio senza mouse | Rivalidare toolchain JS/browser e tre engine Chromium/Firefox/WebKit; riferimento storico R8.AC1 conservato nella sola roadmap, fuori dal catalogo AC attivo |
| 7.2 | Confronto DOM accessibile, aria-live, tabella e paginazione, requestId/cleanup | web-comparison: valori/date/serie, query stabile, retry/null/ignoto/rate limit/parziale/race, tastiera e albero accessibile | Dopo form web, niente proxy implicito; CORS provato realmente, non dedotto da header storici |
| 8.1, porzione inter-target | Equivalenza del rendering Android/iOS/web con fixture comuni e scenari pluriennali | acceptance-matrix: tutte le 21 serie e 30 date, calendario/fuso, dati incompleti/race, fallimento se manca target | Dopo UI e runtime riattivati; accettazione Android corrente nel nuovo 13.1 |
| 8.2, porzione iOS/web | Correzioni assistive e matrice umana VoiceOver, screen reader web e Safari reale | accessibility-matrix: test automatici e verbale umano completo legato ai sorgenti; runtime/casi non eseguiti non sono passed | Tutti i flussi disponibili; rivalidare minimi supportati; parte TalkBack corrente nel nuovo 13.2 |

## Review Notes

- **Correzione del blocco precedente:** Requirements e Design riapprovati il 22 dicembre 2026 conservano il riferimento storico R8.AC1 nella sola roadmap web, fuori dal catalogo AC attivo. Il piano non gli assegna copertura Android sostitutiva e non introduce prove web fittizie o waiver impliciti. La validazione del piano verifica la copertura dei criteri attivi.
- 25 task foglia attivi/storici: 22 completati nei file correnti e 3 pending (15.1, 13.1–13.2). I completamenti non sono riverificati da questa pianificazione. Il gruppo 1 completato riguarda soltanto 1.1/1.2, non Apple o l'integrazione dei tre target.
- Nuovo ID di questa revisione: 15.1, non completato. Ogni blocco di task già completato conserva testo, ID, checkbox e comandi di prova; nessun completamento implicito o reset di 5.2. Le sole foglie esistenti revisionate sono quelle ancora pending: 13.1 e 13.2.
- Sequenza residua: 15.1 → 13.1 → 13.2, dopo preflight sui completamenti preservati. Gruppi contigui e gerarchia di massimo due livelli; nessuna dipendenza browser/Apple aggiunta. Il piano non riutilizza l'approvazione precedente per il nuovo task: questa versione viene sottoposta a review separata.
- Il riferimento storico R8.AC1 resta esclusivamente nella roadmap web e non è un criterio attivo della release Android; ID riservato alla futura riattivazione con specifiche approvate. Tutti i criteri attivi sono coperti dalle prove Android pianificate, anche se il CLI può includere la storia nelle proprie statistiche di copertura. La copertura dichiarata non equivale a prove già eseguite.
- Preservare i file locali non tracciati, incluse le prove web già presenti, senza dedurne una verifica corrente. Nessun comando di build o test applicativo è eseguito per validare questo documento.
- Il verbale TalkBack richiede un operatore; il task 13.2 resta pending finché completo. La presenza di evidenze storiche stale o di modifiche non committate non è sanata dal piano e può impedire la certificazione Walden, che dovrà essere richiesta separatamente senza waiver impliciti.
- Dopo approvazione fermarsi. L'implementazione parte soltanto su richiesta esplicita di un task.
