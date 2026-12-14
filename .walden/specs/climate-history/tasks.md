---
walden_schema_version: v1alpha1
status: approved
approved_at: 2026-12-14T14:30:09Z
last_modified: 2026-12-14T16:11:03Z
approved_fingerprint: sha256:c731128950263f856bf6e217c3c5561a1172ff55445e19a15a40881a731ba692
source_design_approved_at: 2026-12-14T14:27:51Z
source_design_fingerprint: sha256:5b413f1dd7a2b505905748e611e442568d83c9f31f4955464d96e6eba69a0b9f
---

# Implementation Plan

## Execution Contract

Il piano deriva dal Design riapprovato il 14 dicembre 2026: Gradle 9.5.1, Kotlin 2.4.21, AGP 9.1.0, Xcode 26.4, JDK/target JVM 17. La revisione anticipa il dominio Android/web e introduce Koin/MVI nella sola presentation Android tramite il nuovo task 10.1 prima dello smoke 1.2; mantiene obbligatori smoke browser, gate Apple e recupero Native. Shared, iOS e web restano indipendenti da Koin e dallo stato MVI Android. Il task 1.2 rimane pending: lo smoke UI Android su API 26/36 è passato, ma la matrice browser non è completa. Nessuna prova Apple è superata. Preservare i sorgenti e il runner Android locali. L'approvazione del piano non avvia l'implementazione.

Prima di riprendere l'esecuzione dopo la riapprovazione della catena, eseguire `walden verify climate-history`: 0.1, 1.1 e 2.1 già completati devono risultare verificati sul codice corrente. Non reimplementare il dominio 2.1 né resettarne manualmente la checkbox; i completamenti storici e le prove parziali non sostituiscono la riverifica. Il task 1.1 resta nella sezione base KMP per tracciabilità. Dopo la migrazione 10.1 riverificare le prove precedenti prima di proseguire con 1.2.

Ordine di esecuzione: gruppi nell'ordine dichiarato nel documento, non nell'ordine numerico degli ID: 0, 2, 10, 1, 9, 3–8. Sequenza operativa: 0.1, 1.1 e 2.1 riverificati → 2.2 → 2.3 → 10.1 → 1.2 → 1.3 → 9.1 → 3.1 e successivi. Gli ID foglia esistenti non sono rinumerati. Ogni gruppo mantiene i propri sottotask contigui, come richiesto dalla CLI. Il gruppo 2 certifica soltanto il dominio Android/web: il dominio inter-target non è completo senza il nuovo gruppo di recupero 9. Il gruppo 1 resta incompleto finché 1.2 e 1.3 non sono verificati. Ogni prova dipende soltanto dal codice precedente nella sequenza operativa. Nessuna deroga aggiuntiva riguarda data, bridge, presentation, accettazione, accessibilità o release.

<!-- assumed: piccolo runner Python di verifica per normalizzare Gradle, Xcode e test browser senza aggiungere dipendenze Python o un framework di delivery -->

### Contratto delle verifiche

Il task 1.1 crea `tools/verify.py` e i relativi test. Il runner non sostituisce le asserzioni applicative: invoca build/test reali e controlla i report. Ogni suite viene implementata nel task che la usa; una suite sconosciuta, assente, con zero test eseguiti o soli test saltati fallisce. La riga esatta `PASS <suite>` è stampata solo dopo tutte le asserzioni richieste e gli exit code corretti. Un file presente o una compilazione da soli non dimostrano un criterio funzionale.

- Python 3.11+ per il runner, nessun pacchetto Python aggiuntivo; Gradle wrapper e dipendenze fissati come nel Design.
- Build, cache di progetto, report, bytecode Python, bundle JS e DerivedData fuori dal repository, in una directory temporanea per invocazione. Anche `.gradle`, output Kotlin/JS e lockfile non devono essere riscritti dalle prove: lockfile generati durante l'implementazione, verificati in modalità frozen nelle prove.
- Il runner configura directory di output esterne, impedisce scritture di `__pycache__` nel repository e non aggiorna snapshot, fixture o file attesi durante una verifica.
- `verify.py` passa a Gradle directory di cache/output esterne configurate nel task 1.1, a Xcode `-derivedDataPath`/`-resultBundlePath` esterni e ai test web directory esterne. Verifica inoltre che i test siano effettivamente rieseguiti, non un report vecchio.
- Le fixture sono deterministiche: nessuna API live obbligatoria nelle prove Walden. Eventuali smoke live sono separati, esplicitamente opt-in e non sostituiscono le fixture.
- Le suite dei task 2–4 usano test mirati, non l'intera regressione. La regressione inter-target finale è esplicitamente il lavoro del task 8.1.
- Emulatori, simulatori e browser necessari sono prerequisiti dichiarati, non ragioni per uno skip silenzioso. Installazioni, aggiornamenti o cambiamenti al toolchain non sono automatici.
- Le suite iniziali `integration-smoke-android-web` e `integration-smoke-apple` devono complessivamente compilare e avviare i tre entry point con lo stesso caso d'uso fake comune e verificare la sentinella tramite UI; non bastano file Gradle, schemi o compilazioni. Ciascuna prova certifica soltanto le piattaforme del suo nome.
- `verificationTargets=android-web` è ammesso solo nelle prove Android/web; il default `all` mantiene Apple ed è obbligatorio per le prove Apple e inter-target. Un runtime obbligatorio assente fa fallire la relativa suite. Il task Apple pending non è una deroga implicita per release o completamento.
- I test manuali assistivi non sono simulati come automatici: il task 8.2 richiede un operatore e registra esiti riferiti alla versione dei sorgenti verificata.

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

- [ ] 1. Creare la base KMP e provare l'integrazione dei tre target dopo l'anticipo del dominio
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

  - [ ] 1.3 Completare migrazione e integrazione Apple differite
    - Conservare tutti gli obblighi Apple estratti da 0.1 e 1.2. Configurare e verificare Xcode 26.4 e simulatore iOS 26.4, Kotlin/Native 2.4.21, framework statico ClimateShared ARM64 e deployment iOS 16. Installazione e selezione globale del toolchain richiedono autorizzazione distinta; se assente, lasciare il task pending.
    - Riallineare e revisionare i lock Native durante l'implementazione. Preservare e completare entry point SwiftUI, composition root e stato locali già presenti, collegati allo stesso caso d'uso fake di Android/web senza duplicare la sentinella nel codice di produzione Swift.
    - Implementare `toolchain-apple` con profilo `all`: verificare versioni effettive, compilare framework simulatore dalla build shared autonoma e importarlo in una compilazione Swift con deployment iOS 16. Validare artefatti non vuoti con output/cache esterni e lockfile congelati; fallire se il profilo è Android/web o se manca il toolchain.
    - Implementare `integration-smoke-apple`: compilare l'app Xcode e avviarla sul simulatore iOS 26.4, verificando la stessa sentinella tramite XCUITest. Usare DerivedData/result bundle esterni nuovi e validare test realmente eseguiti; file, compilazione sola, zero test o skip non provano l'avvio. Xcode o simulatore assenti fanno fallire la prova, mai passed.
    - Aggiornare README, CI e probe Apple; distinguere runtime iOS 16 non eseguito da deployment minimo compilato. Solo con 1.2 e 1.3 verificati dichiarare completa l'integrazione iniziale dei tre target.
    - Requirements: `R2.AC1`, `R2.AC2`, `R2.AC3`, `R2.AC4`, `NFR1`
    - Design: Architecture / Stack e compatibilità / Esecuzione incrementale con Apple differito; Components And Interfaces / Presentation e composizione; Verification Plan / Prove da implementare nei task
    - Verification:
      - command: ["python3", "-B", "tools/verify.py", "toolchain-apple"]
        expect_output: "PASS toolchain-apple"
        covers: ["R2.AC1", "R2.AC2", "R2.AC3", "R2.AC4"]
        timeout: 45m
      - command: ["python3", "-B", "tools/verify.py", "integration-smoke-apple"]
        expect_output: "PASS integration-smoke-apple"
        covers: ["R2.AC1", "R2.AC2", "R2.AC3"]
        timeout: 45m

- [ ] 9. Recuperare il dominio inter-target dopo il gate Apple
  - [ ] 9.1 Completare runner e prove del dominio sui tre runtime, incluso Native
  - Dopo 1.2 e 1.3 verificati, completare configurazione e test Native per le fixture di QueryValidationTest, ComparisonPlanTest e WeatherSemanticsTest. Correggere incompatibilità reali senza duplicare la semantica, indebolire asserzioni o cambiare il contratto approvato. Riallineare eventuali lock Native durante l'implementazione, poi provarli congelati.
  - Implementare `domain-validation`, `domain-calendar` e `domain-weather` come suite complete con profilo `all`: test mirati JVM/Android-host, JS browser e Native sul simulatore Apple della baseline. Verificare per ogni suite e runtime test realmente eseguiti, output nuovi esterni e fixture identiche. Il profilo Android/web, Native assente, zero test, skip o report vecchi fanno fallire la prova; le suite parziali non sono alias delle complete.
  - Aggiungere test del runner che rifiutino runtime mancanti, profilo parziale e report vuoti. Aggiornare README/CI/probe per distinguere anticipo Android/web e recupero completo; dichiarare completo il gruppo dominio soltanto dopo questo task. Non avviare data o task successivi prima di tutti i gate differiti.
    - Requirements: `R4.AC2`, `R4.AC3`, `R4.AC4`, `R4.AC5`, `R4.AC6`, `R4.AC7`, `R3.AC1`, `R3.AC2`, `R3.AC4`, `R3.AC5`, `R3.AC6`, `R5.AC1`, `R5.AC2`, `R5.AC3`, `R5.AC4`, `R5.AC5`, `R6.AC1`, `R6.AC5`, `NFR1`, `NFR2`
    - Design: Architecture / Stack e compatibilità / Anticipo del dominio Android/web con gate differiti; Testing Strategy; Verification Plan / Prove da implementare nei task
    - Verification:
      - command: ["python3", "-B", "tools/verify.py", "domain-validation"]
        expect_output: "PASS domain-validation"
        covers: ["R4.AC2", "R4.AC3", "R4.AC4", "R4.AC5", "R4.AC6", "R4.AC7", "R3.AC4"]
        timeout: 20m
      - command: ["python3", "-B", "tools/verify.py", "domain-calendar"]
        expect_output: "PASS domain-calendar"
        covers: ["R5.AC1", "R5.AC2", "R5.AC3", "R5.AC4", "R5.AC5", "R6.AC1"]
        timeout: 20m
      - command: ["python3", "-B", "tools/verify.py", "domain-weather"]
        expect_output: "PASS domain-weather"
        covers: ["R3.AC1", "R3.AC2", "R3.AC5", "R3.AC6", "R6.AC5"]
        timeout: 20m

- [ ] 3. Implementare il layer data Open-Meteo con test contrattuali
  - [ ] 3.1 Implementare geocoding e caso d'uso di ricerca
    - Creare LocationRepository, DTO internal, mapping, SearchLocations e client HTTPS con parametri codificati. Conservare tutti i risultati ricevuti, coordinate e contesto opzionale; evitare ricerche vuote.
    - `GeocodingContractTest` con Ktor MockEngine: omonimi, coordinate selezionate, nomi con caratteri speciali, risultati assenti/vuoti, errore rete, campi opzionali e fuso non utilizzabile. Suite `data-geocoding`; i messaggi visibili sono verificati nei task UI.
    - Requirements: `R1.AC1`, `R1.AC2`, `R1.AC3`, `R1.AC4`, `R1.AC5`, `R1.AC6`, `NFR2`, `NFR3`
    - Design: Components And Interfaces / Ricerca geografica; Open-Meteo Integration / Geocoding; Error Handling
    - Verification:
      - command: ["python3", "-B", "tools/verify.py", "data-geocoding"]
        expect_output: "PASS data-geocoding"
        covers: ["R1.AC1", "R1.AC2", "R1.AC3", "R1.AC4", "R1.AC5", "R1.AC6"]
        timeout: 15m
  - [ ] 3.2 Implementare archivio ERA5, parsing rigoroso e provenienza
    - Creare WeatherRepository e implementazione HTTPS con le quattro variabili giornaliere, Celsius e fuso selezionato. Validare date, unità, array e numeri; preservare coordinate della griglia e natura del dataset.
    - `ArchiveContractTest`: richiesta esatta, zero/null/array opzionale assente, codice ignoto, campi aggiuntivi, array incoerenti, date duplicate/fuori finestra, fuso errato, cambio del fuso dispositivo e valori non finiti. Suite `data-archive` con fixture condivise, senza rete reale.
    - Requirements: `R3.AC1`, `R3.AC2`, `R3.AC3`, `R3.AC4`, `R3.AC5`, `R3.AC6`, `R6.AC5`, `NFR2`
    - Design: Open-Meteo Integration / Archivio storico; Data Models; Security And Service Conditions
    - Verification:
      - command: ["python3", "-B", "tools/verify.py", "data-archive"]
        expect_output: "PASS data-archive"
        covers: ["R3.AC1", "R3.AC2", "R3.AC3", "R3.AC4", "R3.AC5", "R3.AC6", "R6.AC5"]
        timeout: 15m
  - [ ] 3.3 Implementare copertura, finestre, scheduler ed errori HTTP
    - Aggiungere unione/deduplicazione delle finestre, chunk di massimo 366 date, massimo due richieste in volo e almeno un secondo fra avvii. Stesso scheduler per geocoding e archivio; Clock e attese finti nei test.
    - Gestire timeout 30 secondi, 429/Retry-After, stop della coda, offline/5xx, copertura pre-1940 e coda recente non pubblicata. Un 400 non interpretabile resta errore, senza tagliare dati silenziosamente.
    - `RetrievalPolicyTest` prova limiti con contatori, nessun HTTP fuori copertura, mantenimento dei descrittori e nessun fallback forecast. Suite `data-policy`.
    - Requirements: `R7.AC2`, `R7.AC3`, `R7.AC4`, `R7.AC7`, `NFR2`, `NFR3`
    - Design: Components And Interfaces / Recupero del confronto; Open-Meteo Integration / Copertura, pubblicazione e risorse; Error Handling
    - Verification:
      - command: ["python3", "-B", "tools/verify.py", "data-policy"]
        expect_output: "PASS data-policy"
        covers: ["R7.AC2", "R7.AC3", "R7.AC4", "R7.AC7"]
        timeout: 15m

- [ ] 4. Comporre i casi d'uso e adattare l'interoperabilità
  - [ ] 4.1 Implementare snapshot progressivi e recupero parziale della query
    - Implementare GetWeatherComparison con query inviata immutabile, risultati indipendenti per finestra, aggiornamenti incrementali, retry esplicito solo delle finestre fallite/non caricate e cancellazione strutturata.
    - `ComparisonExecutionTest`: N+1 descrittori anche con errori, parziale leggibile, input modificato ma non inviato, retry della query originale, timeout e cancellazione non convertita in errore. Suite `comparison-execution` con fake repository e scheduler.
    - Requirements: `R5.AC1`, `R6.AC3`, `R7.AC1`, `R7.AC2`, `R7.AC3`, `R7.AC4`, `R7.AC5`, `R7.AC6`, `NFR3`
    - Design: Components And Interfaces / Recupero del confronto; Components And Interfaces / Presentation e composizione; Error Handling
    - Verification:
      - command: ["python3", "-B", "tools/verify.py", "comparison-execution"]
        expect_output: "PASS comparison-execution"
        covers: ["R5.AC1", "R6.AC3", "R7.AC1", "R7.AC2", "R7.AC3", "R7.AC4", "R7.AC5", "R7.AC6"]
        timeout: 15m
  - [ ] 4.2 Implementare bootstrap, engine specifici e bridge cancellabile iOS
    - Collegare Ktor OkHttp/Darwin/Js, bootstrap shared manuale e lifecycle. Esporre il bootstrap all'app Android tramite i moduli Koin di 10.1, senza introdurre Koin in shared o negli altri target; preservare ownership e risorse application-scoped. Esporre façade Apple con callback, enum/DTO esportabili, date ISO e handle cancel; nessun Flow pubblico o stato UI nel bridge.
    - `BootstrapTest` e XCTest `SharedBridgeTests`: callback sul main thread, errore come valore, cancel doppio, rilascio risorse e annullamento di una chiamata mentre un'altra applicazione/sessione resta indipendente. Suite `platform-bridges` su tutti i target.
    - Requirements: `R2.AC1`, `R2.AC2`, `R2.AC3`, `R2.AC4`, `R7.AC8`, `NFR1`, `NFR3`
    - Design: Architecture; Components And Interfaces / Presentation e composizione; Failure Modes And Tradeoffs
    - Verification:
      - command: ["python3", "-B", "tools/verify.py", "platform-bridges"]
        expect_output: "PASS platform-bridges"
        covers: ["R2.AC1", "R2.AC2", "R2.AC3", "R2.AC4", "R7.AC8"]
        timeout: 30m

- [ ] 5. Implementare e testare la presentation Android
  - [ ] 5.1 Implementare ricerca, selezione località e modulo query Compose
    - Creare ClimateViewModel MVI, ClimateIntent/ClimateUiState e reducer puro con constructor injection dei casi d'uso risolti dai moduli Koin Android. Implementare form completo, errori per campo, selezione esplicita, etichette contestuali, N e date comprensive di anno. La UI emette Intent e legge StateFlow con collectAsStateWithLifecycle; nessun accesso a repository/DI nella logica di presentation. Collegare il dominio senza duplicarne le regole.
    - `AndroidQueryFlowTest` con fake: Intent di ricerca/selezione/modifica/Submit, stato vuoto/rete/omonimi, input invalido e zero HTTP. Test del reducer, grafo Koin isolato e ViewModel istanziabile direttamente; suite `android-query` con prove Compose su API 26/36. Side effect in viewModelScope, messaggi interni ordinati e risposte geografiche obsolete scartate.
    - Requirements: `R1.AC1`, `R1.AC2`, `R1.AC3`, `R1.AC4`, `R1.AC5`, `R1.AC6`, `R4.AC1`, `R4.AC2`, `R4.AC3`, `R4.AC4`, `R4.AC5`, `R4.AC6`, `R4.AC7`, `NFR1`
    - Design: Components And Interfaces / Android — Koin e MVI; Components And Interfaces / Presentation e composizione; Presentation And Accessibility
    - Verification:
      - command: ["python3", "-B", "tools/verify.py", "android-query"]
        expect_output: "PASS android-query"
        covers: ["R1.AC1", "R1.AC2", "R1.AC3", "R1.AC4", "R1.AC5", "R1.AC6", "R4.AC1", "R4.AC2", "R4.AC3", "R4.AC4", "R4.AC5", "R4.AC6", "R4.AC7"]
        timeout: 30m
  - [ ] 5.2 Implementare confronto Compose, stati degradati e semantica accessibile
    - Estendere ClimateIntent/ClimateUiState e reducer MVI per Submit/Retry, risultati e navigazione paginata. Renderizzare tutte le date/serie, unità, condizioni testuali, riferimento/anni, indisponibilità/progressi, attribuzioni e informativa. Caricamento, errori e parziale sono stato durevole; mantenere query inviata distinta dal draft. Effect monouso solo se necessari, senza replay di quelli consumati e con politica esplicita per subscriber assenti.
    - `AndroidComparisonFlowTest`: reducer e Intent/transizioni con query immutabile, parziale, retry, completamenti invertiti tramite requestId e cancellazione strutturata in viewModelScope; rotazione senza riavvio richieste o chiusura delle risorse Koin condivise. Test con fake/grafo isolato, semantica TalkBack, stato annunciabile, testo ingrandito e distinzioni non basate sul solo colore. Suite `android-comparison` su API 26/36.
    - Requirements: `R3.AC1`, `R3.AC2`, `R3.AC3`, `R3.AC5`, `R3.AC6`, `R6.AC1`, `R6.AC2`, `R6.AC3`, `R6.AC4`, `R6.AC5`, `R7.AC1`, `R7.AC2`, `R7.AC3`, `R7.AC4`, `R7.AC5`, `R7.AC6`, `R7.AC7`, `R7.AC8`, `R8.AC2`, `R8.AC3`, `R8.AC4`, `NFR2`, `NFR3`, `NFR4`
    - Design: Components And Interfaces / Android — Koin e MVI; Presentation And Accessibility; Error Handling; Security And Service Conditions
    - Verification:
      - command: ["python3", "-B", "tools/verify.py", "android-comparison"]
        expect_output: "PASS android-comparison"
        covers: ["R3.AC1", "R3.AC2", "R3.AC3", "R3.AC5", "R3.AC6", "R6.AC1", "R6.AC2", "R6.AC3", "R6.AC4", "R6.AC5", "R7.AC1", "R7.AC2", "R7.AC3", "R7.AC4", "R7.AC5", "R7.AC6", "R7.AC7", "R7.AC8", "R8.AC2", "R8.AC3", "R8.AC4"]
        timeout: 30m

- [ ] 6. Implementare e testare la presentation iOS
  - [ ] 6.1 Implementare modello SwiftUI e modulo di ricerca/query
    - Creare ObservableObject MainActor, controlli SwiftUI, selezione geografica e conversioni verso il bridge; errori dominio resi come messaggi, nessuna duplicazione del calendario in Swift.
    - `IOSQueryFlowTests`: ricerca con omonimi, vuoto/errore, selezione e parametri, form invalido senza chiamate meteo. Suite `ios-query` con XCTest/XCUITest sul simulatore iOS 26.4 con Xcode 26.4 e deployment minimo 16.
    - Requirements: `R1.AC1`, `R1.AC2`, `R1.AC3`, `R1.AC4`, `R1.AC5`, `R1.AC6`, `R4.AC1`, `R4.AC2`, `R4.AC3`, `R4.AC4`, `R4.AC5`, `R4.AC6`, `R4.AC7`, `NFR1`
    - Design: Components And Interfaces / Presentation e composizione; Presentation And Accessibility
    - Verification:
      - command: ["python3", "-B", "tools/verify.py", "ios-query"]
        expect_output: "PASS ios-query"
        covers: ["R1.AC1", "R1.AC2", "R1.AC3", "R1.AC4", "R1.AC5", "R1.AC6", "R4.AC1", "R4.AC2", "R4.AC3", "R4.AC4", "R4.AC5", "R4.AC6", "R4.AC7"]
        timeout: 30m
  - [ ] 6.2 Implementare confronto SwiftUI e comportamento accessibile/degradato
    - Creare navigazione giornaliera e serie paginate, label anni/unità, condizioni, fonte e attribuzioni, stati di errore/parziale e retry; esporre label/value/hint accessibili e Dynamic Type.
    - `IOSComparisonFlowTests`: snapshot inviata, race invertita e cancel, eventi sul main thread, lettura valori e motivi di indisponibilità, semantica VoiceOver e annunci. Suite `ios-comparison`; verifica reale VoiceOver nel task 8.2.
    - Requirements: `R3.AC1`, `R3.AC2`, `R3.AC3`, `R3.AC5`, `R3.AC6`, `R6.AC1`, `R6.AC2`, `R6.AC3`, `R6.AC4`, `R6.AC5`, `R7.AC1`, `R7.AC2`, `R7.AC3`, `R7.AC4`, `R7.AC5`, `R7.AC6`, `R7.AC7`, `R7.AC8`, `R8.AC2`, `R8.AC3`, `R8.AC4`, `NFR2`, `NFR3`, `NFR4`
    - Design: Presentation And Accessibility; Error Handling; Security And Service Conditions; Failure Modes And Tradeoffs
    - Verification:
      - command: ["python3", "-B", "tools/verify.py", "ios-comparison"]
        expect_output: "PASS ios-comparison"
        covers: ["R3.AC1", "R3.AC2", "R3.AC3", "R3.AC5", "R3.AC6", "R6.AC1", "R6.AC2", "R6.AC3", "R6.AC4", "R6.AC5", "R7.AC1", "R7.AC2", "R7.AC3", "R7.AC4", "R7.AC5", "R7.AC6", "R7.AC7", "R7.AC8", "R8.AC2", "R8.AC3", "R8.AC4"]
        timeout: 30m

- [ ] 7. Implementare e testare la presentation web DOM
  - [ ] 7.1 Implementare form Kotlin/JS e controller con scope cancellabile
    - Creare form HTML semantico, label associate, risultati geocoding selezionabili, date/N e messaggi per campo; solo textContent per dati del provider. Collegare shared via Gradle senza export TypeScript.
    - `WebQueryFlowTest` con browser e fixture: risultati/omonimi, vuoto/offline, selezione, input invalido con zero HTTP, focus e invio senza mouse. Aggiungere configurazione E2E e dipendenze di test fissate; suite `web-query` su Chromium/Firefox/WebKit.
    - Requirements: `R1.AC1`, `R1.AC2`, `R1.AC3`, `R1.AC4`, `R1.AC5`, `R1.AC6`, `R4.AC1`, `R4.AC2`, `R4.AC3`, `R4.AC4`, `R4.AC5`, `R4.AC6`, `R4.AC7`, `R8.AC1`, `NFR1`, `NFR4`
    - Design: Architecture / Stack e compatibilità; Components And Interfaces / Presentation e composizione; Presentation And Accessibility
    - Verification:
      - command: ["python3", "-B", "tools/verify.py", "web-query"]
        expect_output: "PASS web-query"
        covers: ["R1.AC1", "R1.AC2", "R1.AC3", "R1.AC4", "R1.AC5", "R1.AC6", "R4.AC1", "R4.AC2", "R4.AC3", "R4.AC4", "R4.AC5", "R4.AC6", "R4.AC7", "R8.AC1"]
        timeout: 25m
  - [ ] 7.2 Implementare confronto DOM accessibile e test degli stati concorrenti
    - Costruire tabella con intestazioni associate, selettore giorno/anno paginato, unità e condizioni testuali, fonte/attribuzioni/informativa, aria-live e messaggi distinti. Gestire requestId, cancel e cleanup del controller.
    - `WebComparisonFlowTest`: tutte le date/serie, query inviata stabile, retry, null/ignoto, rate limit/parziale, vecchia risposta tardiva, navigazione interamente da tastiera e albero accessibile. Suite `web-comparison` sui tre engine, nessun proxy introdotto.
    - Requirements: `R3.AC1`, `R3.AC2`, `R3.AC3`, `R3.AC5`, `R3.AC6`, `R6.AC1`, `R6.AC2`, `R6.AC3`, `R6.AC4`, `R6.AC5`, `R7.AC1`, `R7.AC2`, `R7.AC3`, `R7.AC4`, `R7.AC5`, `R7.AC6`, `R7.AC7`, `R7.AC8`, `R8.AC1`, `R8.AC2`, `R8.AC3`, `R8.AC4`, `NFR2`, `NFR3`, `NFR4`
    - Design: Presentation And Accessibility; Error Handling; Security And Service Conditions
    - Verification:
      - command: ["python3", "-B", "tools/verify.py", "web-comparison"]
        expect_output: "PASS web-comparison"
        covers: ["R3.AC1", "R3.AC2", "R3.AC3", "R3.AC5", "R3.AC6", "R6.AC1", "R6.AC2", "R6.AC3", "R6.AC4", "R6.AC5", "R7.AC1", "R7.AC2", "R7.AC3", "R7.AC4", "R7.AC5", "R7.AC6", "R7.AC7", "R7.AC8", "R8.AC1", "R8.AC2", "R8.AC3", "R8.AC4"]
        timeout: 25m

- [ ] 8. Consolidare le prove inter-target e assistive
  - [ ] 8.1 Aggiungere scenari di accettazione comuni e regressione mirata inter-target
    - Creare fixture condivise e adattatori di test per query Legnano agosto 2025/N=20, cross-year, bisestile storico, fuso dispositivo diverso, dati mancanti/fuori copertura e completamento invertito delle richieste. Ogni UI deve rendere gli stessi valori/anni, non soltanto invocare il medesimo caso d'uso.
    - Implementare suite `acceptance-matrix` che esegue questi scenari su Android/iOS/web, verifica tutte le 21 serie e le 30 date nell'esempio, controlla runtime/build approvati e fallisce se manca un target. Aggiungere test di piano lazy/deduplicazione sotto richieste grandi senza introdurre un tetto arbitrario di 20 anni.
    - Requirements: `R2.AC1`, `R3.AC4`, `R5.AC1`, `R5.AC2`, `R5.AC3`, `R5.AC4`, `R5.AC5`, `R6.AC1`, `R6.AC2`, `R7.AC4`, `R7.AC5`, `R7.AC7`, `R7.AC8`, `NFR1`, `NFR2`, `NFR3`
    - Design: Testing Strategy; Verification Plan / Prove da implementare nei task; Failure Modes And Tradeoffs
    - Verification:
      - command: ["python3", "-B", "tools/verify.py", "acceptance-matrix"]
        expect_output: "PASS acceptance-matrix"
        covers: ["R2.AC1", "R3.AC4", "R5.AC1", "R5.AC2", "R5.AC3", "R5.AC4", "R5.AC5", "R6.AC1", "R6.AC2", "R7.AC4", "R7.AC5", "R7.AC7", "R7.AC8"]
        timeout: 60m
  - [ ] 8.2 Completare test assistivi, correggere le UI e registrare la matrice manuale
    - Estendere i test automatici per focus, nomi/valori, annunci e testo non basato solo sul colore; correggere eventuali difetti di UI senza modificare il contratto approvato.
    - Con un operatore umano eseguire il flusso con TalkBack Android, VoiceOver iOS, screen reader web e Safari reale; registrare casi, dispositivo/OS/browser/tecnologia assistiva, esito e data in `tests/manual/accessibility.json`. La copertura iOS 16 non eseguibile va dichiarata non verificata, non riportata come superata.
    - Implementare suite `accessibility-matrix`: riesegue i test automatici pertinenti e valida la completezza del verbale umano, associato a un hash dei sorgenti UI/bridge/domain/data/build/fixture verificati, escluso il verbale stesso. Verbale assente, non aggiornato, casi non eseguiti o difetti aperti fanno fallire la prova. Il comando non genera né approva attestazioni umane e non pretende di rieseguire uno screen reader.
    - Requirements: `R8.AC1`, `R8.AC2`, `R8.AC3`, `R8.AC4`, `R2.AC1`, `NFR1`, `NFR4`
    - Design: Presentation And Accessibility; Architecture / Stack e compatibilità; Testing Strategy; Verification Plan
    - Verification:
      - command: ["python3", "-B", "tools/verify.py", "accessibility-matrix"]
        expect_output: "PASS accessibility-matrix"
        covers: ["R8.AC1", "R8.AC2", "R8.AC3", "R8.AC4", "R2.AC1"]
        timeout: 45m

## Review Notes

- 22 task foglia in 11 gruppi, inclusi recupero Native 9.1 e migrazione Android Koin/MVI 10.1. Il gruppo 2 certifica soltanto Android/web, il gruppo 9 recupera il dominio inter-target, il gruppo 10 non certifica browser/Apple. Gli ID esistenti e le checkbox storiche sono preservati. Prima di riprendere, riverificare 0.1, 1.1 e 2.1 sulla catena corrente; suite/test da implementare sono deliverable, non evidenze già acquisite.
- Sono necessarie disponibilità del toolchain Android/Xcode e dei dispositivi/runtime dichiarati; gli eventuali blocchi si affrontano prima del task interessato, senza ignorare le prove.
- La sola verifica di header CORS già svolta nel Design non equivale a un test browser reale; la suite web controlla anche la gestione dei fallimenti di rete, mentre smoke live restano facoltativi e separati.
- Il task 8.2 richiede partecipazione umana e può restare bloccato finché le prove assistive non sono disponibili. Non sono previste deroghe implicite.
- Dopo l'approvazione di questo documento, fermarsi. Eseguire un task soltanto su richiesta esplicita dell'utente.
