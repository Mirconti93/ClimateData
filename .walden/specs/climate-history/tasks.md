---
walden_schema_version: v1alpha1
status: approved
approved_at: 2026-12-10T17:03:58Z
last_modified: 2026-12-10T17:22:22Z
approved_fingerprint: sha256:89a0e66d6a26b50e1ca34d6710157735054188f1534e1a2cc72c7059362ad17c
source_design_approved_at: 2026-12-10T17:00:02Z
source_design_fingerprint: sha256:436b7833872f4dc760b17ae5f24612668574829e24bd8588f42d97f3bc28195b
---

# Implementation Plan

## Execution Contract

Il piano deriva dal Design approvato. Tutti i task sono ancora da eseguire; nessun comando qui elencato è stato eseguito e gli strumenti applicativi citati non esistono ancora. L'approvazione del piano non avvia l'implementazione.

Ordine previsto: task foglia in ordine numerico, completando i figli prima del relativo gruppo. Ogni task introduce codice e test; le verifiche di un task non devono dipendere da codice introdotto solo nei task successivi. La compatibilità eseguibile dei tre target è un gate iniziale, non un controllo rinviato alla fine.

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
- La suite iniziale `integration-smoke` deve compilare e avviare i tre entry point con un caso d'uso fake comune, non soltanto controllare file Gradle o schemi Xcode.
- I test manuali assistivi non sono simulati come automatici: il task 8.2 richiede un operatore e registra esiti riferiti alla versione dei sorgenti verificata.

## Tasks

- [ ] 1. Creare la base KMP e provare subito l'integrazione dei tre target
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
  - [ ] 1.2 Collegare un caso d'uso fake comune ai tre entry point e provarne l'avvio
    - Creare schermata minima Compose, schermata SwiftUI e pagina DOM, tutte capaci di invocare lo stesso caso d'uso fake in shared e renderizzarne un valore sentinella.
    - Collegare framework statico `ClimateShared` a Xcode, variante JS a webApp e libreria Android ad androidApp. La suite `integration-smoke` deve compilare le varianti e verificare il valore sentinella tramite test UI Android, XCUITest e test browser.
    - Confermare compilazione con deployment iOS 16, simulatore iOS 26, Android API 26/36 e i tre engine browser previsti; non sostituire una piattaforma mancante con un successo. Su incompatibilità sostanziale fermarsi al Design prima di costruire i flussi.
    - Requirements: `R2.AC1`, `R2.AC2`, `R2.AC3`, `NFR1`
    - Design: Architecture / Stack e compatibilità; Components And Interfaces / Presentation e composizione; Verification Plan / Prove da implementare nei task
    - Verification:
      - command: ["python3", "-B", "tools/verify.py", "integration-smoke"]
        expect_output: "PASS integration-smoke"
        covers: ["R2.AC1", "R2.AC2", "R2.AC3"]
        timeout: 45m

- [ ] 2. Implementare dominio, validazione e calendario condivisi
  - [ ] 2.1 Implementare input validati e Clock iniettato
    - Introdurre Location, ComparisonQuery, errori per campo e ValidateComparisonQuery. Gestire selezione assente, date mancanti/inesistenti/invertite, N nullo/frazionario/enorme e anni fuori 1–9999, fuso mancante/non supportato e data futura nella località.
    - Creare `QueryValidationTest` con repository spy per provare zero richieste meteo in ogni caso invalido, validità del singolo giorno e differenza tra data della località e data del dispositivo. Aggiungere suite `domain-validation` con test comuni eseguiti su JVM, JS e Native.
    - Requirements: `R4.AC2`, `R4.AC3`, `R4.AC4`, `R4.AC5`, `R4.AC6`, `R4.AC7`, `R3.AC4`, `NFR2`
    - Design: Components And Interfaces / Validazione e pianificazione; Data Models; Open-Meteo Integration / Geocoding
    - Verification:
      - command: ["python3", "-B", "tools/verify.py", "domain-validation"]
        expect_output: "PASS domain-validation"
        covers: ["R4.AC2", "R4.AC3", "R4.AC4", "R4.AC5", "R4.AC6", "R4.AC7", "R3.AC4"]
        timeout: 20m
  - [ ] 2.2 Implementare pianificazione N+1, bisestili e posizioni di confronto lazy
    - Creare SeriesDescriptor, CalendarPosition e BuildComparisonPlan con estremi nominali, spostamento per anno, date inclusive, unione delle posizioni e paginazione senza matrice eager.
    - `ComparisonPlanTest`: agosto 2025/N=20 dà 21 serie con 30 giorni ciascuna; attraversamento dicembre-gennaio; solo 29 febbraio; bisestile presente solo nello storico; periodi multi-anno senza collisioni; stessi anni di riferimento con Clock diverso; descrittori conservati fuori copertura. Suite `domain-calendar` sui tre runtime.
    - Requirements: `R5.AC1`, `R5.AC2`, `R5.AC3`, `R5.AC4`, `R5.AC5`, `R6.AC1`, `NFR1`, `NFR2`
    - Design: Data Models / Calendario, bisestili e allineamento; Components And Interfaces / Validazione e pianificazione
    - Verification:
      - command: ["python3", "-B", "tools/verify.py", "domain-calendar"]
        expect_output: "PASS domain-calendar"
        covers: ["R5.AC1", "R5.AC2", "R5.AC3", "R5.AC4", "R5.AC5", "R6.AC1"]
        timeout: 20m
  - [ ] 2.3 Implementare modelli meteo, stati del dato e mapping WMO
    - Introdurre DailyWeather, DataProvenance, CellStatus, errori tipizzati e condizioni semantiche; distinguere zero valido, null, giorno non applicabile e codice ignoto. Nessuna stringa UI nel domain.
    - Aggiungere `WeatherSemanticsTest` con mapping dei codici documentati, codice sconosciuto, media indipendente da min/max e provenienza ERA5; suite `domain-weather` sui tre runtime. Le prove del rendering arrivano nei task UI.
    - Requirements: `R3.AC1`, `R3.AC2`, `R3.AC5`, `R3.AC6`, `R6.AC5`, `NFR2`
    - Design: Data Models; Open-Meteo Integration / Archivio storico
    - Verification:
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
    - Collegare Ktor OkHttp/Darwin/Js, grafo manuale e lifecycle. Esporre façade Apple con callback, enum/DTO esportabili, date ISO e handle cancel; nessun Flow pubblico o stato UI nel bridge.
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
    - Creare ClimateViewModel e form completo, errori per campo, selezione esplicita, etichette contestuali, input N anni precedenti e date comprensive di anno. Collegare i casi d'uso comuni senza duplicarne le regole.
    - `AndroidQueryFlowTest` con fake: ricerca, vuoto/rete, omonimi, campi invalidi e zero HTTP; suite `android-query` con test ViewModel e Compose su API 26/36.
    - Requirements: `R1.AC1`, `R1.AC2`, `R1.AC3`, `R1.AC4`, `R1.AC5`, `R1.AC6`, `R4.AC1`, `R4.AC2`, `R4.AC3`, `R4.AC4`, `R4.AC5`, `R4.AC6`, `R4.AC7`, `NFR1`
    - Design: Components And Interfaces / Presentation e composizione; Presentation And Accessibility
    - Verification:
      - command: ["python3", "-B", "tools/verify.py", "android-query"]
        expect_output: "PASS android-query"
        covers: ["R1.AC1", "R1.AC2", "R1.AC3", "R1.AC4", "R1.AC5", "R1.AC6", "R4.AC1", "R4.AC2", "R4.AC3", "R4.AC4", "R4.AC5", "R4.AC6", "R4.AC7"]
        timeout: 30m
  - [ ] 5.2 Implementare confronto Compose, stati degradati e semantica accessibile
    - Renderizzare tutte le date/serie tramite navigazione paginata, unità, condizioni testuali, riferimento e anni, indisponibilità e progressi; aggiungere retry, attribuzioni e informativa sulla trasmissione delle ricerche.
    - `AndroidComparisonFlowTest`: query immutabile, parziale, retry, gare invertite tramite requestId e ViewModel lifecycle; semantica TalkBack, stato annunciabile, testo ingrandito e distinzioni non basate sul solo colore. Suite `android-comparison` su API 26/36.
    - Requirements: `R3.AC1`, `R3.AC2`, `R3.AC3`, `R3.AC5`, `R3.AC6`, `R6.AC1`, `R6.AC2`, `R6.AC3`, `R6.AC4`, `R6.AC5`, `R7.AC1`, `R7.AC2`, `R7.AC3`, `R7.AC4`, `R7.AC5`, `R7.AC6`, `R7.AC7`, `R7.AC8`, `R8.AC2`, `R8.AC3`, `R8.AC4`, `NFR2`, `NFR3`, `NFR4`
    - Design: Presentation And Accessibility; Error Handling; Security And Service Conditions
    - Verification:
      - command: ["python3", "-B", "tools/verify.py", "android-comparison"]
        expect_output: "PASS android-comparison"
        covers: ["R3.AC1", "R3.AC2", "R3.AC3", "R3.AC5", "R3.AC6", "R6.AC1", "R6.AC2", "R6.AC3", "R6.AC4", "R6.AC5", "R7.AC1", "R7.AC2", "R7.AC3", "R7.AC4", "R7.AC5", "R7.AC6", "R7.AC7", "R7.AC8", "R8.AC2", "R8.AC3", "R8.AC4"]
        timeout: 30m

- [ ] 6. Implementare e testare la presentation iOS
  - [ ] 6.1 Implementare modello SwiftUI e modulo di ricerca/query
    - Creare ObservableObject MainActor, controlli SwiftUI, selezione geografica e conversioni verso il bridge; errori dominio resi come messaggi, nessuna duplicazione del calendario in Swift.
    - `IOSQueryFlowTests`: ricerca con omonimi, vuoto/errore, selezione e parametri, form invalido senza chiamate meteo. Suite `ios-query` con XCTest/XCUITest sul simulatore iOS 26 e deployment minimo 16.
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

- 18 task foglia in 8 gruppi. Le suite di verifica e i test descritti sono deliverable futuri, non evidenze già acquisite.
- Sono necessarie disponibilità del toolchain Android/Xcode e dei dispositivi/runtime dichiarati; gli eventuali blocchi si affrontano prima del task interessato, senza ignorare le prove.
- La sola verifica di header CORS già svolta nel Design non equivale a un test browser reale; la suite web controlla anche la gestione dei fallimenti di rete, mentre smoke live restano facoltativi e separati.
- Il task 8.2 richiede partecipazione umana e può restare bloccato finché le prove assistive non sono disponibili. Non sono previste deroghe implicite.
- Dopo l'approvazione di questo documento, fermarsi. Eseguire un task soltanto su richiesta esplicita dell'utente.
