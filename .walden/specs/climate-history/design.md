---
walden_schema_version: v1alpha1
status: approved
approved_at: 2026-12-23T16:26:45Z
last_modified: 2026-12-23T16:26:45Z
approved_fingerprint: sha256:fd038221b3d7cafc03fc7fc4f563735889404f05186901519236c9b53880f0a3
source_requirements_approved_at: 2026-12-22T11:47:46Z
source_requirements_fingerprint: sha256:b7ccf2ba1980897264b8ba5af630838850f955747707cb4ad0b7f63a4a8d1952
---

# Feature Design

## Overview

ClimateData confronta temperatura e condizioni meteorologiche giornaliere di una località in un intervallo con anno esplicito con gli stessi periodi degli N anni precedenti: N+1 serie, inclusa quella di riferimento. Sorgente: `requirements.md`, revisione Android-first riapprovata il 22 dicembre 2026, con il riferimento storico R8.AC1 conservato nella sola roadmap web, fuori dal catalogo di accettazione attivo.

**Solo Android è nello scope della release corrente.** iOS e web sono congelati per task futuri: non sono dipendenze per sviluppare data, orchestrazione e UI Android né per verificarne il completamento. Questa revisione sostituisce le precedenti sequenze «Apple differito» e «anticipo dominio Android/web»: non è un ulteriore rinvio di gate ancora bloccanti.

Decisioni mantenute:

- Un unico modulo Kotlin Multiplatform `shared` per domain e data, senza presentation.
- Android con Jetpack Compose, MVI manuale e Koin confinato ad `androidApp`.
- Home iniziale dedicata direttamente alla ricerca dei dati climatici: località, range di date, N e invio disponibili senza navigare da una pagina introduttiva; informazioni tecniche in una destinazione secondaria.
- Selezione delle date tramite componenti calendario nativi della piattaforma, con un unico calendario per l'intervallo inizio/fine; Android attivo, iOS/web vincolati alla stessa scelta alla futura riattivazione, previa verifica delle API disponibili.
- Temperature giornaliere minima/media/massima, condizioni testuali, confronto N+1 e calendario invariati. Risultati nella home come lista di anni con una sola tipologia di dato visibile per volta, scelta mediante tab dinamici per **tutte le variabili climatiche giornaliere restituite dall'API**, non limitati alle quattro metriche iniziali; default **Temperatura media**.
- Uso personale/non commerciale delle API gratuite Open-Meteo, senza backend o credenziali.
- Sorgenti e configurazioni iOS/web preservati; nessuna certificazione di compatibilità con gli sviluppi successivi di `shared`.

Non si introducono database, account, sincronizzazione, grafici obbligatori o previsioni. L'approvazione del Design non autorizza implementazione, installazioni o aggiornamenti di toolchain.

<!-- assumed: mantenere la baseline e l'architettura KMP, separando solo scope e gate per piattaforma (source: requirements.md approvato e .walden/constitution.md) -->

## Architecture

### Moduli e dipendenze

```text
androidApp/                         ATTIVO: Gradle Android / Compose / MVI / Koin
shared/                             ATTIVO: unico modulo KMP domain/data
  src/commonMain/kotlin/.../
    domain/model/                   modelli, errori e valori
    domain/repository/              contratti geografici e meteorologici
    domain/usecase/                 ricerca, validazione, piano e confronto
    data/remote/                    Ktor, DTO internal, API Open-Meteo
    data/mapper/                    DTO -> dominio
    data/repository/                implementazioni internal
    bootstrap/                      grafo manuale, API pubbliche
  src/commonTest/                    fixture/test comuni eseguiti su Android-host/JVM
  src/androidMain/                   engine HTTP OkHttp
  src/androidHostTest/               test specifici host Android
  src/iosMain/, src/iosTest/          CONGELATI: engine/bridge e test Native
  src/jsMain/, src/jsTest/            CONGELATI: engine e test JS
webApp/                             CONGELATO: Kotlin/JS browser / DOM
iosApp/                             CONGELATO: progetto Xcode / SwiftUI
```

```text
Compose -> Intent -> ViewModel -> casi d'uso domain -> contratti repository
                      |                                    ^
                      v                                    |
                reducer puro                       implementazioni data -> Open-Meteo
                      |
                      v
               UiState immutabile -> Compose

Koin androidApp -> API bootstrap shared -> costruzione grafo domain/data
```

Domain e data restano package distinti nello stesso modulo. Il domain non importa data, bootstrap, Ktor, serialization, Android, Koin o framework UI; data e DTO sono `internal`. Test architetturali con fixture negative proteggono questi confini. Non si aggiungono moduli domain/data, né una copia JVM della logica comune.

Le build standalone di `shared` e `androidApp` mantengono le coordinate e la sostituzione locale via `includeBuild`; Android non dipende dalla configurazione delle altre UI. Koin è solo nel composition root Android; bootstrap shared manuale, Clock e scheduler iniettabili, ViewModel con constructor injection e senza service locator.

### Stack e compatibilità

Si mantiene la baseline già scelta, senza nuova ricerca di versioni o upgrade impliciti. Le fonti documentali pregresse [S6, S12–S16] sono contesto storico, non nuove prove di build.

| Elemento attivo | Scelta |
| --- | --- |
| Kotlin/KMP, serialization e Compose compiler | 2.4.21 |
| Gradle wrapper | 9.5.1 con checksum ufficiale |
| Android Gradle Plugin | 9.1.0 |
| JDK e target JVM | 17 |
| Android | minSdk 26, compileSdk/targetSdk 36, Build Tools 36.0.0 |
| UI | Compose BOM 2025.10.01, Activity Compose 1.11.0 |
| DI | koin-android 4.1.1, DSL senza KSP/annotazioni |
| Stato e test Android | Lifecycle runtime-compose 2.9.4, coroutines-test 1.10.2, koin-test-junit4 4.1.1 |
| Coroutines | 1.10.2 |
| HTTP | Ktor 3.3.1, engine OkHttp Android |
| JSON | kotlinx-serialization-json 1.9.0 |
| Calendario | kotlinx-datetime 0.7.1, Clock tramite kotlin.time |
| Runner | Python 3.11+, senza pacchetti Python aggiuntivi |

`shared` mantiene `com.android.kotlin.multiplatform.library`, DSL `kotlin { android { ... } }` e test host. `androidApp` mantiene Kotlin integrato di AGP 9, compilerOptions e Compose; nessun fallback ai plugin/DSL legacy. Versioni fissate e lockfile frozen nelle prove; rigenerazioni solo durante implementazione autorizzata.

Baseline **congelata, non certificata per nuove modifiche**: target `iosArm64`/`iosSimulatorArm64`, framework statico `ClimateShared`, Xcode 26.4/iOS 16+; Kotlin/JS IR ES2015, DOM compat 2.4.21, Node 22 LTS, engine Darwin/Js. Le precedenti versioni minime browser (Chrome 131+, Firefox 133+, Safari 18.2+) restano riferimenti storici, non supporto dichiarato dalla release Android. Prima della riattivazione la matrice Apple/browser sarà rivalidata.

### Profilo di verifica Android autonomo

Lo stato attuale del codice ammette `verificationTargets=all|android-web`; anche il profilo parziale configura JS. Non basta quindi riutilizzarlo o rinominare una suite. **Il nuovo profilo `verificationTargets=android` è un deliverable futuro, non è ancora implementato.**

- Configura soltanto il target Android di `shared`, mantenendo `commonMain/commonTest` e i relativi contratti. Configurazioni e dipendenze JS/Native devono essere condizionate alla presenza dei source set; il profilo non deve richiedere Node, browser, Xcode, compilatore Native o download dei relativi runtime.
- Propaga il profilo esplicito attraverso build root, standalone e composite Android. Testare tutte le vie d'ingresso, senza dipendenze implicite da webApp o iosApp.
- Conserva `all` e `android-web` e le suite preesistenti con la loro semantica originaria. Non eliminare target/source set né convertire il vecchio PASS multipiattaforma in un PASS Android.
- Aggiunge suite Android distinte per toolchain, dominio, bootstrap, accettazione e accessibilità. Riutilizza helper, fixture e asserzioni, non crea un secondo framework di verifica. Test sconosciuti, runtime Android assente, zero test o soli skip fanno fallire il gate.
- Mantiene test architetturali sugli import e fixture negative. Se l'attuale discovery aggrega controlli browser/Apple, separare le prove eseguibili per scope senza cancellare i controlli storici o indebolire i confini. Un test strutturale read-only su file congelati è ammesso; la loro esecuzione non è prerequisito Android.
- Prove read-only: output, cache di progetto, report, APK/AAR e bytecode Python in directory esterne nuove; lock/sorgenti invariati, report freschi e test realmente eseguiti. Nessuna installazione automatica dei runtime.

### Sequenza di consegna e storia delle evidenze

Dopo approvazione del Design si revisiona il piano, poi si attende una richiesta esplicita di esecuzione:

1. Implementare profilo e gate Android autonomi; riallineare runner, CI e documentazione al nuovo scope.
2. Provare baseline/build standalone Android, confini architetturali, fixture comuni di validazione/calendario/WMO, Koin/MVI e avvio sentinella su API 26/36.
3. Implementare geocoding, archivio, policy di recupero e orchestrazione condivisi, provati su Android-host/JVM.
4. Completare bootstrap/engine Android e presentation Compose di ricerca e confronto.
5. Eseguire accettazione Android e accessibilità automatica/manuale TalkBack su API 26/36 secondo la matrice del piano.

I task già completati (0.1, 1.1, 1.2, 2.1–2.3 e 10.1 nel piano corrente) mantengono ID, checkbox e contratto storico. In particolare 1.2 risulta completato nel file corrente: le precedenti descrizioni narrative che lo indicavano pending non prevalgono sullo stato registrato. Questa revisione non esegue né riverifica tali prove, e non le presume fresche dopo il cambio di specifica.

Il piano aggiungerà ID nuovi per lavoro/prove Android-only senza alterare retroattivamente i task completati. La riverifica delle vecchie suite Android/web può richiedere browser: non diventa un prerequisito occulto dei nuovi task Android, ma resta necessaria prima di riutilizzare quelle evidenze come certificazione multipiattaforma. Le nuove prove coprono direttamente gli stessi casi comuni sul runtime attivo.

**Release e backlog:** il riferimento storico R8.AC1 resta esclusivamente nella roadmap web dei requisiti, non nel catalogo AC attivo né nella copertura delle prove Android. Non introdurre test fittizi o assegnazioni di copertura Android per soddisfarlo; il suo ID resta riservato alla futura riattivazione approvata. I task differiti non devono restare foglie pending nel contratto attivo Android se il CLI li considera bloccanti. Nel piano revisionato vanno separati in un backlog roadmap esplicitamente non eseguibile/non promesso per questa release, con riferimenti agli ID originari, descrizioni e prove da recuperare. Non segnare completed un rinvio. La futura riattivazione richiede specifiche e piano approvati; eventuali waiver di release richiedono comunque consenso esplicito e non sono autorizzati da questo Design. Nessuna certificazione di release viene eseguita in questa fase.

### Riattivazione futura di iOS e web

| Lavoro differito | Tracciabilità al piano precedente | Recupero richiesto prima di dichiarare supporto |
| --- | --- | --- |
| Toolchain e avvio Apple | 1.3 | rivalidare matrice, lock Native, framework statico, import Swift e XCUITest sentinella |
| Compatibilità del dominio JS/Native | 9.1 e fixture 2.1–2.3 | rieseguire stesse fixture comuni e nuovi test data/orchestrazione sui runtime riattivati |
| Engine, bootstrap e bridge iOS/web | parte non Android di 4.2 | Darwin/Js, ownership, callback main thread, cancellazione e isolamento |
| Presentation iOS | 6.1–6.2 | SwiftUI, MainActor, flussi completi e VoiceOver |
| Presentation web | 7.1–7.2; riferimento storico R8.AC1 nella roadmap, non AC attivo | DOM semantico, tastiera, focus, screen reader, CORS e tre engine |
| Accettazione e accessibilità inter-target | parte non Android di 8.1–8.2 | equivalenza valori/anni, nuove matrici runtime e verbali assistivi/Safari |

Congelamento significa nessun nuovo sviluppo specifico ora; configurazioni e sorgenti esistenti sono preservati, anche se evoluzioni di API shared renderanno necessarie correzioni future. Non introdurre stub di successo, disattivazioni di assert o duplicazioni di business per tenerli apparentemente aggiornati.

## Options Considered

### A — Android-first mantenendo KMP — scelta

Due unità attive (`shared`, `androidApp`), API dirette e UI Android separata; iOS/web conservati nella roadmap. Soddisfa i requisiti approvati, elimina gate non pertinenti dalla consegna corrente e conserva logica/fixture riutilizzabili. Costo accettato: recupero compatibilità JS/Native e UI in futuro.

### B — Continuare i tre target con soli gate finali rinviati — scartata

Mantiene feedback cross-runtime più frequente, ma richiede ancora sviluppo e tooling iOS/web e ripropone i blocchi della sequenza precedente. Non soddisfa il congelamento richiesto.

### C — Convertire tutto in Android-only eliminando KMP — scartata

Riduce temporaneamente la matrice, ma elimina la struttura condivisa richiesta, riscrive il progetto e aumenta il costo della riattivazione. Un profilo di verifica esplicito basta senza questa migrazione.

### D — Backend/proxy con cache — rinviata

Non necessario per uso personale/non commerciale. Hosting, quote centralizzate e credenziali commerciali richiederebbero una diversa decisione; nessuna chiave nei client.

### Ingresso dell'app: ricerca nella home contro pagina introduttiva

Scelta: la home è direttamente il modulo di ricerca climatica, con risultati nella stessa schermata. Riutilizzare la presentation di ricerca e il relativo ViewModel senza aggiungere una home duplicata o un nuovo layer di navigazione. L'alternativa di aprire prima una pagina informativa con un pulsante verso la ricerca è scartata: impone un passaggio senza utilità per il flusso principale e non soddisfa la richiesta di ricerca direttamente in home. Le informazioni tecniche restano disponibili come destinazione secondaria, non come prerequisito.

### Selezione date: calendario nativo contro campi liberi o calendario custom

Scelta: un unico calendario nativo della piattaforma per selezionare il range, con adapter di presentation locale. Su Android si usa Material 3 `DateRangePicker`, già incluso nello stack Compose. L'alternativa di due campi di testo indipendenti è più semplice ma non soddisfa l'interazione richiesta; un calendario custom o condiviso fra le UI aggiunge manutenzione, gestione del focus e accessibilità senza essere necessario su Android. Non si introduce una libreria cross-platform per uniformare l'aspetto.

Per i target differiti la scelta è un vincolo progettuale, non un'affermazione di disponibilità delle API: in assenza di un controllo nativo che soddisfi il range unico, occorre una decisione esplicita in revisione prima di implementare alternative.

### Storico: lista per anno con tab contro righe con tutte le misure

Scelta: una lista per anno e una sola misura o condizione accanto all'anno, selezionata tramite tab sopra la lista. Riutilizzare gli snapshot già caricati e la posizione giornaliera selezionata: il cambio tab è una proiezione locale, non una nuova interrogazione. L'alternativa di schede con minima, media, massima e meteo contemporaneamente è scartata: aumenta il rumore visivo e non soddisfa la richiesta di mostrare una tipologia alla volta. Una tabella con tutte le metriche in colonne richiederebbe inoltre spazio e scorrimento orizzontale non necessari.

### Righe compatte: data e valore contro etichette ripetute

Scelta: data completa come identificativo visivo della riga, solo valore/unità a fianco e nome della metrica selezionata in un'intestazione sopra la lista. L'alternativa precedente «Storico + anno» e «Meteo: coperto» ripete informazioni già ricavabili dalla data e dai tab; viene sostituita da righe come «01/08/2024 | coperto». La distinzione del riferimento richiesta da `R6.AC2` rimane con un indicatore testuale separato, non con un prefisso alla data. Le etichette complete restano nella semantica accessibile, non ripetute visivamente.

La pagina comprende **20 serie annuali**, inclusa quella di riferimento quando presente: per N=20 le 21 serie sono distribuite in pagine da 20 e 1 riga. La scelta sostituisce la precedente proposta da 10, non ancora approvata. Il controllo compatto è una sola riga con chevron sinistro, testo centrale `Serie 1-20 di 21` e chevron destro; sostituisce i pulsanti testuali «Anni prima»/«Anni dopo». È una scelta di presentation, non un limite al numero di anni richiesti né un cambio delle finestre HTTP.

### Dataset: ERA5 esplicito contro Best Match

Resta `models=era5`: copertura dal 1940, variabili richieste e coerenza temporale. Best Match può combinare dataset; ERA5-Land ha variabili diverse. Nessun fallback opaco di modello [S1].

## Simplicity And Elegance Review

- La forma minima conserva shared e Android, senza nuova modularizzazione o UI comune.
- Un client HTTP per grafo applicativo, due repository, bootstrap manuale e Koin solo al confine Android.
- MVI con reducer/ViewModel è sufficiente; niente framework Redux/Orbit, classi base generiche o Effect artificiali.
- Verifica critica della prima soluzione: riusare `android-web` sarebbe meno codice ma continuerebbe a richiedere JS/browser. Un solo profilo Android e helper riusabili eliminano quel vincolo senza duplicare la pipeline.
- Selettore del giorno, tab della metrica ed elenco paginato degli anni bastano: una sola lista derivata dallo snapshot, nessuna copia dei dati per tab, griglia enorme o libreria grafica.
- Nessun lavoro preventivo su bridge, export Swift/JS o nuove UI; persistenza rinviata.

## Components And Interfaces

### Ricerca geografica

`SearchLocations` valida testo non vuoto e chiama `LocationRepository.search(name)`. Contratto: `suspend fun search(name: String): LocationSearchResult`, con successo, elenco vuoto o errore tipizzato. Preservare ordine, tutti i risultati ricevuti, coordinate e contesto opzionale. Nessuna geolocalizzazione automatica. `R1`.

### Validazione e pianificazione

`ValidateComparisonQuery` restituisce errori per campo senza HTTP meteo; `BuildComparisonPlan` produce descrittori N+1 e posizioni di calendario. Clock serve solo per vietare date future nel fuso selezionato, non per scegliere l'anno di riferimento.

Calendario gregoriano, anni 1–9999, estremi inclusi, N intero positivo e non superiore a `startYear - 1`. Controllare input enormi prima di conversioni/allocazioni. Copertura provider distinta dal calendario. Piano lazy/paginato, non matrice densa; descrittori fuori copertura conservati senza HTTP. `R4`, `R5`.

### Recupero del confronto

`WeatherRepository.load(location, window)` restituisce dati giornalieri, metadati o errore tipizzato. `GetWeatherComparison` espone `suspend fun execute(query, onUpdate): ComparisonSnapshot`; callback con soli valori domain, snapshot progressivi immutabili e conservazione dei successi parziali. Cancellazione strutturata: `CancellationException` non è errore di rete.

Deduplicare finestre per coordinate, fuso, modello e intervallo; unirle e suddividerle in richieste di massimo 366 date, distribuendo i risultati alle serie. È un limite locale, non una proprietà dichiarata dell'API. Massimo due richieste in volo e almeno un secondo fra avvii, scheduler comune a geocoding/archivio/retry.

Nessun retry automatico illimitato. Su 429 sospendere coda e rispettare `Retry-After` se presente; conservare il parziale. Retry esplicito della query inviata, solo finestre fallite/non caricate. Nessuna garanzia sulle quote condivise per IP/app. `R3`, `R6`, `R7`.

### Presentation e composizione

La destinazione iniziale Android è la home di ricerca climatica, renderizzata da `ClimateScreen` con `ClimateViewModel`; il nome storico `HomeScreen` identifica attualmente la pagina informativa e non ne determina il ruolo nella navigazione. Tale pagina e `HomeViewModel` possono essere mantenuti per le informazioni tecniche come destinazione secondaria, senza duplicare il form o trasferirne lo stato. L'entry point deve mostrare il form direttamente al primo avvio, senza pulsante intermedio per aprirlo; un'eventuale rinomina dei componenti non è necessaria per questa scelta.

Android possiede `DraftQuery`, `submittedQuery`, stato geografico e confronto. Nuovo invio: cancellare job precedente, incrementare `requestId`, accettare aggiornamenti solo con ID corrente. Applicare la stessa protezione alla ricerca geografica. Editare il draft non cambia le etichette dei risultati visibili.

Lo stato di presentation del confronto comprende l'identificativo stabile della metrica selezionata, non un enum chiuso di quattro valori. `ClimateUiState.selectedMetricId` parte dall'ID della temperatura media; un intento proposto `ClimateIntent.SelectMetric(metricId)` produce un aggiornamento puro del reducer per un ID del catalogo corrente. Il catalogo è derivato dalle variabili giornaliere conservate negli snapshot, non da una whitelist UI. I tipi noti mantengono formattatori dedicati (°C e WMO); le altre variabili usano descrittore, valore tipizzato e unità ricevuti. Cambiare tab non cambia i parametri della query e non chiama la rete. Nomi e campi sono un contratto progettuale da implementare, non API già presenti.

La factory bootstrap shared crea repository e casi d'uso con Clock, scheduler ed engine iniettabili; i test usano fake senza esporre data. L'engine attivo è OkHttp in androidMain. Grafo/client application-scoped; chiusura idempotente per grafi posseduti da test/sessioni, non dal singolo ViewModel. Bridge e composition root iOS/web non vengono estesi ora.

### Android — Koin e MVI

**Dependency injection.** Application nel manifest avvia Koin una sola volta con androidContext e moduli androidApp/di. Binding espliciti del bootstrap shared, casi d'uso e ViewModel via DSL 4.1.1 [S16]. Activity risolve ViewModel al confine lifecycle-aware e passa state/onIntent al composable puro; non serve koin-androidx-compose. Né domain né ViewModel implementano KoinComponent o usano get/inject come service locator. Preservare il wiring già implementato, non ripristinare AppContainer/Factory manuali.

**Flusso.** `ClimateIntent/ClimateUiState` per la home iniziale di ricerca, selezione, input, Submit e Retry; `HomeIntent/HomeUiState` restano confinati alla schermata informativa secondaria. MutableStateFlow privato, StateFlow read-only, collectAsStateWithLifecycle. Reducer puro senza HTTP, Clock, coroutine o Koin; side effect in viewModelScope e messaggi interni distinti dagli Intent utente, elaborati in ordine deterministico. Scartare completamenti obsoleti anche dopo cancellazione.

**Stato ed effetti.** Loading, errori, parziale e provenienza sono stato durevole. Effect separati solo se davvero necessari, senza replay dopo consumo e con politica esplicita per subscriber assenti. Rotazione non ricrea grafo applicativo né rilancia automaticamente la query; nessuna nuova persistenza/process-death recovery. ViewModel cancella i propri job senza chiudere risorse usate da altri consumer.

**Test.** KoinApplication isolata con moduli creati per ogni container; risoluzione, binding assente, scope e chiusura. ViewModel testabile via costruttore senza Koin globale. Reducer, Intent/stato, cancellazione, query inviata, retry, race e rotazione con dispatcher/Clock controllati; cleanup dei dispatcher. Manifest/Application/Compose provati realmente su API 26/36, non solo risoluzione del grafo.

## Data Models

| Modello | Contenuto |
| --- | --- |
| `Location` | id provider, nome, contesto amministrativo opzionale, paese, coordinate, fuso IANA |
| `ComparisonQuery` | località selezionata, startDate, endDate, precedingYears |
| `SeriesDescriptor` | offset 0..N, estremi nominali, etichetta anni, riferimento/storico |
| `CalendarPosition` | offset dell'anno rispetto all'inizio, mese, giorno |
| `DailyWeather` | data locale, min/mean/max °C opzionali, codice WMO opzionale, condizione semantica e valori giornalieri aggiuntivi per ID metrica |
| `DailyMetricDescriptor` — proposto | ID stabile, identificativo sorgente, unità e tipo/semantica del valore; niente risorse UI o DTO JSON |
| `DailyMetricValue` — proposto | valore numerico, testuale, codice o dato temporale secondo il contratto della variabile, oppure stato esplicito di dato mancante/non interpretabile |
| `DataProvenance` | Open-Meteo, ERA5, rianalisi, coordinate richieste/griglia restituita, fuso, istante recupero |
| `CellStatus` | available, missing, notApplicable, outOfCoverage, pendingPublication, failed |
| `RetrievalError` | network, timeout, rateLimited, service, malformedResponse, invalidProviderRequest |
| `ComparisonSnapshot` | query inviata, descrittori N+1, dati parziali, errori per finestra, avanzamento |

Le variabili giornaliere e i relativi descrittori sono preservati dal layer Data fino agli snapshot domain, senza fermarsi al sottoinsieme originario di `DailyWeather`. Le proprietà esistenti delle quattro metriche possono restare come accessori compatibili, ma non devono creare tab duplicati o valori divergenti: per ogni variabile esiste un solo ID canonico e un'unica origine del valore. Nessun JSON grezzo o framework UI viene esposto dal domain.

Le etichette localizzate appartengono ad Android; mapping WMO -> condizione semantica nel domain. Codice ignoto distinto da campo mancante; zero valido distinto da null. La media è quella del provider, non `(min+max)/2`.

### Calendario, bisestili e allineamento

1. Offset 0 = riferimento; offset k = entrambe le date spostate di k anni mantenendo mese/giorno nominali.
2. Enumerare date esistenti entro i limiti inclusivi; 29 febbraio non diventa 28 febbraio o 1 marzo.
3. Se un estremo non esiste, interrogare solo giorni esistenti interni ai limiti nominali. Solo 29 febbraio in anno non bisestile non produce HTTP.
4. Unione ordinata delle posizioni di tutte le serie, incluse date bisestili presenti solo nello storico; chiave `(yearOffset, month, day)`, non indice o durata fissa di 365 giorni.
5. Data inesistente = notApplicable; data esistente senza misura = missing. yearOffset evita collisioni negli intervalli multi-anno.
6. Conservare descrittori, estremi e anni anche se totalmente indisponibili.

Prove: agosto 2025/N=20 -> 21 serie 2005–2025; 20/12/2025–10/01/2026 -> storico immediato 20/12/2024–10/01/2025; riferimento 28/02/2025–01/03/2025 -> 29 febbraio 2024 non applicabile al riferimento; solo 29/02/2024 -> nessun sostituto nel 2023.

## Open-Meteo Integration

### Geocoding

GET `https://geocoding-api.open-meteo.com/v1/search` con name, count=10, language=it, format=json, parametri codificati. Tutti i risultati ricevuti sono selezionabili; assenza di results in risposta valida = nessun risultato [S2]. Fuso IANA del risultato: se assente/non supportato, errore esplicito e nessuna query meteo; non sostituire col fuso del dispositivo né introdurre un servizio esterno.

### Archivio storico

GET `https://archive-api.open-meteo.com/v1/archive`:

```text
latitude=<latitudine selezionata>
longitude=<longitudine selezionata>
start_date=YYYY-MM-DD
end_date=YYYY-MM-DD
daily=temperature_2m_min,temperature_2m_mean,temperature_2m_max,weather_code
timezone=<fuso IANA della località>
temperature_unit=celsius
models=era5
```

Interpretare daily.time come date ISO locali, non istanti UTC. Verificare fuso restituito, non solo offset numerico. Codice giornaliero = condizione **più severa del giorno**, non prevalente in tutte le ore [S1].

Validare array coerenti, date uniche nella finestra, unità e tipi. Array opzionale assente/null = misure mancanti; lunghezze incoerenti, duplicati o numeri non finiti = malformedResponse della finestra. Non inventare valori per campi obbligatori.

**Catalogo aperto delle variabili giornaliere.** Acquisire tutte le serie climatiche di `daily` e le relative unità in `daily_units`, non solo i quattro campi originari. `daily.time` è l'asse delle date, non una metrica; coordinate, fuso, quota, tempi di elaborazione e altri metadati non generano tab climatici. Il parser Data deve distinguere estensioni giornaliere valide da campi tecnici e preservare le prime attraverso mapping, repository, snapshot e proiezione del giorno. Un eventuale `ignoreUnknownKeys` sui DTO non deve scartare silenziosamente le variabili che la UI deve mostrare.

Per le variabili aggiuntive validare corrispondenza con l'asse delle date, valori e unità senza applicare conversioni o interpretazioni inventate. I descrittori dello stesso ID devono essere coerenti fra finestre; non combinare unità o tipi incompatibili sotto una sola etichetta. Variabili non interpretabili conservano il tab con stato esplicito, non un valore fabbricato; gli errori strutturali seguono il contratto malformedResponse. Le metriche note mantengono i controlli stretti già previsti.

Il set richiesto nell'URL resta per ora quello riportato sopra: questa revisione **non richiede automaticamente tutte le variabili supportate da Open-Meteo**. Impone che tutte quelle climatiche giornaliere effettivamente restituite siano consultabili. Un ampliamento delle variabili richieste necessita di specificare identificativi, disponibilità ERA5, unità e semantica prima dell'implementazione; nessuna nuova capacità del provider è assunta verificata.

### Copertura, pubblicazione e risorse

- ERA5 dal 1 gennaio 1940, ritardo indicativo circa cinque giorni nella ricerca originaria [S1]; date precedenti fuori copertura senza HTTP.
- Nessun fallback forecast/Best Match. Null recenti esplicitamente non disponibili con possibile ritardo, senza promessa di pubblicazione a data fissa.
- Se il provider rifiuta l'estremo recente con intervallo ammissibile interpretabile, recuperare il sottointervallo ammesso e marcare la coda non pubblicata. Un 400 non interpretabile resta errore, senza tagliare anni arbitrariamente.
- Descrittori lazy, date/anni paginati, finestre deduplicate; nessun prodotto cartesiano eager o tetto silenzioso di 20 anni.
- Timeout per richiesta 30 secondi, retry esplicito e nessuna promessa di latenza del provider.

## Presentation And Accessibility

La **home page è la schermata iniziale di ricerca dei dati climatici**, non una pagina introduttiva. Su Android è una schermata Compose con ricerca e selezione località, selezione del range di date tramite calendario nativo, N e invio; la stessa home ospita la sezione risultati con intestazione immutabile della query inviata, avanzamento e completezza.

### Home e navigazione del flusso principale

Scelta di presentation a copertura di `R1`, `R4`, `R6` e `R8.AC2`–`R8.AC4`:

1. All'apertura iniziale dell'app l'utente accede direttamente al modulo di ricerca: nessuna pagina informativa, onboarding o azione «Apri ricerca» obbligatoria. Il form è disponibile anche senza rete; l'apertura della home non avvia da sola richieste geografiche o meteo.
2. Nella home si cerca e seleziona la località, si sceglie l'intervallo nel calendario nativo, si imposta N e si preme **Confronta**. Ricerca geografica, validazione, caricamento, errori e retry restano visibili nel contesto della stessa pagina; non è necessaria una destinazione di ricerca separata.
3. I risultati sono consultabili nella home, mantenendo distinti il draft e la query inviata. Modificare i parametri non rietichetta i risultati precedenti né invia richieste meteo prima di **Confronta**.
4. **Informazioni tecniche** è un'azione secondaria facoltativa. Il ritorno alla home conserva draft, query inviata e risultati della sessione senza rilanciare la ricerca; Back dalla home non porta alla vecchia pagina introduttiva. La rotazione conserva lo stato secondo il lifecycle già previsto, senza introdurre persistenza tra processi o avvii.
5. Campi e azione primaria sono raggiungibili con scroll, focus logico e TalkBack; testo ingrandito e insets non devono occultare controlli essenziali. Il focus iniziale non è catturato da contenuti tecnici secondari.

La regola di ingresso direttamente nella ricerca si applicherà anche alle home iOS/web alla futura riattivazione; non modifica il congelamento dei target né introduce gate non Android nella release corrente.

### Calendario nativo per la selezione dell'intervallo

Scelta progettuale a copertura di `R4.AC1`–`R4.AC7` e `R8.AC2`: ogni presentation deve utilizzare un componente calendario nativo della propria piattaforma per scegliere **inizio e fine in un unico calendario di intervallo**, non due calendari indipendenti né due campi di testo liberi come modalità primaria. Per nativo si intende un controllo del sistema o del toolkit ufficiale della piattaforma; aspetto, navigazione e accessibilità seguono le convenzioni locali, senza replicare graficamente il calendario nelle UI.

| Piattaforma | Scelta e perimetro |
| --- | --- |
| Android — attivo | Material 3 Compose `DateRangePicker`, aperto a schermo intero, con azioni **Conferma** e **Annulla**. Un solo controllo seleziona entrambi gli estremi; non si usano due `DatePickerDialog`. |
| iOS — differito | Usare i controlli calendario di sistema attraverso SwiftUI/UIKit nella sola `iosApp`. Alla riattivazione verificare sulle versioni supportate la disponibilità di una vera selezione di intervallo; non assumere che un selettore di singola data o di giorni multipli arbitrari equivalga a un range contiguo. Nessuna API concreta o compatibilità viene certificata ora. |
| Web — differito | Preferire i controlli nativi del browser, senza calendario custom implicito. HTML non offre un controllo standard nativo unico per un range: due `input type="date"` non soddisfano da soli questa interazione. La riattivazione richiede la verifica delle capacità browser e, se il vincolo resta non realizzabile nativamente, una revisione esplicita della scelta prima dello sviluppo, non un fallback silenzioso. |

**Comportamento comune:**

- L'apertura riprende l'intervallo presente nel draft, se valido. La selezione provvisoria resta locale al componente; la conferma è disponibile solo con entrambi gli estremi e ordine valido. Estremi uguali rappresentano un singolo giorno.
- Confermare aggiorna inizio e fine atomicamente; su Android la UI emette `ClimateIntent.SelectDateRange(start, end)`, il ViewModel lo traduce in messaggio interno e il reducer aggiorna le due date nello stesso stato, rimuovendo i soli errori associati alle date.
- Annullamento, chiusura o Back non modificano il draft. La selezione del calendario non invia richieste meteo e non modifica la query già inviata o i risultati visibili; resta necessario premere **Confronta**.
- Il riepilogo mostra date complete di anno nel formato locale. L'adapter di presentation converte il valore del controllo in date civili ISO `AAAA-MM-GG` per i casi d'uso, senza dipendenze UI in `shared`. Per Material, i millisecondi del picker rappresentano giorni a mezzanotte UTC: convertirli in UTC, non nel fuso del dispositivo, evitando spostamenti di giorno.
- `ValidateComparisonQuery` rimane l'autorità per validità, calendario supportato, N e divieto di date future nel fuso della località. I vincoli del picker non sostituiscono la validazione condivisa né cambiano la copertura del provider. Gli eventuali limiti di anni selezionabili del controllo devono essere espliciti e verificati, senza restringere silenziosamente il contratto di dominio.
- Etichette accessibili per apertura, estremi, anno, selezione, conferma e annullamento; focus coerente al ritorno al form e supporto al testo ingrandito. I test verificano il comportamento del controllo effettivamente usato, non solo il reducer.

La regola vale per tutte le piattaforme, ma non riattiva sviluppo o gate iOS/web e non ne dichiara completata l'implementazione. Per Android il codice corrente usa già il picker Material; la nuova interazione UI resta da provare sui runtime richiesti.

### Storico per anno e tab della tipologia di dato

Il confronto resta nella home. Sopra la lista degli anni è presente una barra di tab **generata dinamicamente da tutte le variabili climatiche giornaliere restituite dall'API**. I quattro tab seguenti sono quelli della richiesta iniziale, non un catalogo chiuso:

| Tab noto | Contenuto della riga, accanto all'anno |
| --- | --- |
| **Temperatura media** — predefinito | Temperatura media giornaliera restituita dal provider, in °C |
| **Temperatura massima** | Temperatura massima giornaliera, in °C |
| **Temperatura minima** | Temperatura minima giornaliera, in °C |
| **Meteo** | Condizione meteorologica giornaliera in testo; eventuale icona solo aggiuntiva |
| **Ogni altra variabile climatica giornaliera restituita** | Valore del giorno/anno selezionato con unità e formato pertinenti, oppure stato esplicito di indisponibilità |

Il catalogo è l'unione degli ID ricevuti nelle finestre/serie della query, non soltanto quelli del primo anno, del giorno corrente o della pagina visibile. Mostrare anche variabili ricevute con soli valori null, per renderne esplicita l'indisponibilità. Conservare i tab delle metriche richieste ma assenti per rappresentare gli errori previsti, inclusa la temperatura media predefinita.

Ordinare le metriche iniziali come in tabella, poi le aggiuntive per ID stabile; inserire nuovi ID man mano che arrivano gli snapshot senza duplicati, senza rimuovere i tab già scoperti nella query e senza cambiare selezione o focus. Etichette localizzate quando note; altrimenti usare l'identificativo della variabile restituito dal provider, leggibile e non vuoto, con unità verificata. Se l'unità manca, segnalarlo senza inventarla. Le etichette sono testo, mai markup eseguibile.

<!-- assumed: mantenere la posizione giornaliera selezionata come unità del confronto, senza aggregazioni sul periodo (source: requirements.md R3/R5/R6 e design approvato con selettore del giorno) -->

**Struttura della lista:**

- Ogni riga rappresenta una serie annuale, identificata visivamente dalla **data completa effettiva del dato selezionato**, comprensiva di anno e nel formato locale: non usare «Storico 2024» o «Riferimento 2025» come intestazione principale né ripetere anno e data in due righe. Esempio: `01/08/2024` a sinistra.
- A fianco della data mostrare **solo il valore** della tipologia selezionata con la relativa unità, senza nome del dato e senza prefissi come «dato:», «Meteo:» o «Temperatura media:». Esempi: `coperto`, `2,5 °C` secondo il formato locale. Restano espliciti i motivi di indisponibilità; non mostrare contemporaneamente più metriche nella stessa riga.
- Sopra la lista, dopo i tab, mostrare un'intestazione visibile con **il nome della metrica selezionata** (`Temperatura media`, `Meteo` o nome della variabile aggiuntiva). Aggiornarla insieme alle righe a ogni cambio tab, senza nuove richieste. L'intestazione non sostituisce i tab dinamici né cambia il default media.
- Conservare N+1 righe logiche: riferimento per primo, poi anni precedenti in ordine decrescente. Per la sola serie di riferimento mantenere un piccolo indicatore testuale separato «Riferimento», senza prefisso alla data e senza distinguere i dati con il solo colore. Paginare **20 serie/anni per pagina**, riferimento incluso: nessun taglio del totale o delle serie indisponibili, nessun ordinamento per valore.
- Il selettore del giorno rimane disponibile sopra i tab con una data/posizione chiaramente etichettata. Tutte le righe mostrano il dato del medesimo giorno nominale nel rispettivo anno, secondo l'allineamento già definito. Per esempio, selezionando il 1 agosto, la riga 2025 mostra il dato del 1 agosto 2025, la riga 2024 quello del 1 agosto 2024.
- Per intervalli cross-year/multi-anno la data della riga è quella effettiva della posizione selezionata in quella serie, non soltanto l'anno iniziale. Il contesto degli estremi e di entrambi gli anni rimane disponibile nell'intestazione della query e nelle descrizioni accessibili. Se il giorno non esiste in una serie (es. 29 febbraio), indicare chiaramente la posizione nominale come non applicabile, senza presentarla come data reale. Sono consultabili tutte le posizioni giornaliere e tutte le serie richieste.
- **Temperatura media** indica la media giornaliera del provider, non la media dell'intero intervallo, non una media tra anni e non `(min+max)/2`. Minima e massima sono anch'esse giornaliere; non si introduce una condizione meteo aggregata del periodo. Le ulteriori tipologie restituite generano tab senza richiedere modifiche a un elenco fisso nella UI; il renderer usa tipo e unità del descrittore senza inferire aggregazioni, equivalenze o valori non presenti.

**Interazioni e aggiornamenti:**

- All'ingresso iniziale e all'accettazione di una nuova query valida selezionare **Temperatura media**. Un invio invalido non modifica la metrica o i risultati precedenti.
- Toccare un tab aggiorna tutte le righe visibili utilizzando lo snapshot corrente, senza richieste HTTP, ricostruzione del piano o perdita dei dati già caricati. Il tab attivo è unico e riconoscibile anche senza colore.
- La dimensione di pagina Android è `SERIES_PAGE_SIZE = 20`; avanzare/retrocedere cambia l'offset di 20, con ultima pagina eventualmente ridotta. Per N=20 mostrare `Serie 1-20 di 21` e `Serie 21-21 di 21`. Il totale è sempre il numero effettivo di serie N+1, non il numero di pagine o delle sole serie disponibili. Il cambio pagina non avvia HTTP né modifica giorno o metrica.
- Sostituire i pulsanti testuali «Anni prima» e «Anni dopo» con due **IconButton a chevron** nella stessa riga del riepilogo: sinistro sul lato sinistro, testo `Serie a-b di n` centrato nello spazio tra i controlli, destro sul lato destro. Il sinistro apre la pagina precedente (offset minore), il destro quella successiva (offset maggiore); non cambiano la posizione giornaliera. Disabilitare il sinistro sulla prima pagina e il destro sull'ultima, mantenendoli visibili e senza comportamento circolare. Con una sola pagina entrambi sono disabilitati. In assenza di serie, mostrare lo stato vuoto senza intervalli invalidi come `1-0`.
- I chevron non hanno testo visibile accanto all'icona, ma devono esporre nomi accessibili **«Pagina precedente»** e **«Pagina successiva»**, stato abilitato/disabilitato e area interattiva minima 48 dp su Android. Il riepilogo è leggibile da TalkBack e rimane comprensibile con testo ingrandito; nessuna sovrapposizione con le icone o dipendenza dal solo colore. Conservare identificatori UI stabili per riepilogo e azioni.
- Cambiare tab mantiene query inviata, posizione giornaliera, ordine degli anni e pagina di serie corrente. Cambiare giorno o pagina mantiene il tab scelto. Gli aggiornamenti progressivi, il retry, la rotazione e il ritorno dalle informazioni tecniche conservano la selezione della sessione.
- Una variabile presente solo per alcuni anni mantiene comunque il proprio tab: le righe degli altri anni mostrano lo stato di indisponibilità pertinente. L'assenza del valore nel giorno scelto non elimina il tab. La mancanza di una misura riguarda il tab corrispondente: media assente non rende indisponibile una massima presente. Un codice WMO ignoto è **Condizione sconosciuta**, non una temperatura mancante.
- Ogni riga conserva il motivo pertinente: caricamento, misura mancante, giorno non applicabile, fuori copertura, pubblicazione pendente o errore. Nessuna sostituzione con zero né rimozione dell'anno; un solo trattino non basta. Gli errori e i progressi generali restano visibili indipendentemente dal tab.

**Accessibilità e layout:** su Android usare i tab Material del toolkit Compose, scorrevoli orizzontalmente se le etichette complete non entrano, senza imporre uno scroll orizzontale alla lista dei valori. TalkBack deve identificare nome e stato selezionato del tab e l'intestazione della metrica corrente; per ogni riga deve poter leggere riferimento quando pertinente, data completa, metrica, valore/unità o motivo di indisponibilità. La rimozione dei prefissi visibili non elimina questi nomi dalle semantics; etichettare l'intestazione come heading. Il cambio tab non sposta il focus altrove; supportare testo ingrandito ed etichette non basate sul solo colore.

Questa organizzazione soddisfa la consultazione di tutte le variabili climatiche giornaliere ricevute, incluse le tre temperature e il meteo, tramite tab distinti, senza richiederne la visualizzazione simultanea (`R3.AC1`–`R3.AC6`, `R6.AC1`–`R6.AC3`, `R7.AC4`–`R7.AC5`, `R8.AC2`–`R8.AC4`). iOS/web seguiranno la stessa organizzazione funzionale con i toolkit locali alla futura riattivazione; nessun nuovo sviluppo o gate su tali target è richiesto ora.

Semantica Compose, nomi/valori TalkBack per campi e risultati, messaggi associati ai campi e annunci di loading/errori. Supportare testo ingrandito senza tagliare controlli o dati essenziali, focus prevedibile e distinzioni testuali non basate sul solo colore. Prove automatiche delle semantics e verbale umano TalkBack; nessuna attestazione assistiva generata automaticamente.

DOM/tastiera web (riferimento storico R8.AC1, fuori dal catalogo AC attivo), screen reader web, SwiftUI/VoiceOver/Dynamic Type e Safari reale sono nella roadmap, non criteri della release Android. `R1`, `R3`, `R4`, `R6`, `R7`, `R8.AC2`–`R8.AC4`.

## Error Handling

| Evento | Comportamento |
| --- | --- |
| Campi invalidi | errore locale per campo, nessun HTTP meteo |
| Geocoding vuoto / errore | stati distinti, selezione correggibile |
| Offline / timeout / 5xx | errore esplicito, parziale conservato, retry query inviata |
| 429 | pausa coda, messaggio limite, Retry-After |
| Una finestra fallisce | errori sulle relative date, altri dati leggibili |
| Null / codice ignoto | mancante / condizione sconosciuta, senza valori inventati |
| Fuori copertura | descrittore conservato, nessun HTTP |
| Risposta superata | scarto tramite requestId anche dopo cancellazione |
| Fine lifecycle del proprietario | cancellazione job e rilascio sole risorse possedute |

Diagnostiche con tipo errore, stato HTTP e ID locale; niente log persistenti con query/località complete per default.

## Security And Service Conditions

Uso personale/non commerciale, HTTPS verso due host fissi, nessun backend, chiave o segreto nel client. Coordinate e ricerca inviate a Open-Meteo, da dichiarare nell'informativa Android.

La ricerca originaria riporta meno di 10.000 chiamate/giorno, 5.000/ora, 600/minuto e 300.000/mese nella pagina prezzi [S3, S4]. Sono condizioni esterne variabili, non quote garantite; scheduler locale non certifica limiti condivisi per IP/app o peso delle richieste. Rivalidare le condizioni applicabili prima della distribuzione, senza dedurre attualità dalle fonti storiche.

Attribuzioni visibili con link a Open-Meteo, ERA5/Copernicus, CC BY 4.0 e GeoNames secondo condizioni applicabili [S1, S2, S5]. Dichiarare rianalisi su griglia e confronto/presentazione senza alterare misure. Monetizzazione o servizio a pagamento riaprono la decisione; nessuna chiave distribuita nei client.

## Failure Modes And Tradeoffs

- Unico shared: visibilità e test import proteggono i confini, non due compilazioni separate.
- Evoluzioni shared possono rompere i target congelati senza feedback runtime immediato. Mitigazione: mantenere Kotlin comune e fixture, nessuna dipendenza Android nel domain, recupero esplicito alla riattivazione. Non promettere parità iOS/web.
- Profilo incompleto può richiedere JS/Apple in una composite build. Mitigazione: prove reali standalone Android e test negativi del runner; fallire se compare un runtime escluso.
- Runner legacy e vecchie evidenze potrebbero reintrodurre blocchi browser. Separare suite e nuovi task senza cancellare la storia o certificare le vecchie prove come attuali.
- ERA5 non è stazione locale e ha ritardo: esporre dataset, griglia e indisponibilità, senza cambio modello nascosto.
- API dirette: errori e quote del provider restano possibili; nessun proxy implicito o retry illimitato.
- N/intervalli grandi: lazy, paginazione e limiti di concorrenza evitano allocazioni dense, non garantiscono risposta immediata.
- Il tab «Temperatura media» può essere confuso con un aggregato del periodo: mostrare la posizione giornaliera e denominare chiaramente il dato, senza calcoli aggregati impliciti. Uno stato mancante va calcolato per la metrica selezionata, non copiato da un'altra misura.
- Un cambio tab durante il caricamento può azzerare impropriamente pagina o selezione: mantenere metrica e posizione nello stato di presentation, aggiornando i soli dati dello snapshot all'arrivo dei risultati.
- I toolkit nativi non offrono necessariamente lo stesso selettore di range, soprattutto sul web. Verificarne disponibilità, intervalli di anni, singolo giorno e accessibilità; se non soddisfano il contratto, riaprire la scelta prima della riattivazione del target. Nessun calendario custom o doppio selettore introdotto come equivalente senza approvazione.

## Testing Strategy

- Fixture di commonTest eseguite su Android-host/JVM: QueryValidationTest, ComparisonPlanTest e WeatherSemanticsTest; mantenere i casi già implementati, senza duplicazione per runtime.
- Ktor MockEngine: geocoding, URL/parametri, archivio, unità/date/fuso, null, array errati, errori, timeout, 429/Retry-After, date recenti e provenienza.
- Orchestratore con clock/scheduler fake: massimo due richieste, spaziatura, deduplicazione, retry, cancellazione e parziale.
- Confini architetturali e fixture negative: domain puro, data internal, niente UI/Koin in shared.
- Koin isolato, reducer puro, Intent → UiState, job e race; UI e avvio Application/Activity su API 26 e 36 con fixture deterministiche.
- Home Android: avviare realmente `MainActivity` su API 26/36 e verificare che mostri subito il modulo di ricerca, senza tap per aprirlo. Eseguire località → calendario → N → Confronta → risultati nella home; provare errori/retry, rotazione e andata/ritorno dalle informazioni tecniche con stato invariato e senza nuove richieste automatiche. Verificare Back dalla home e ordine di focus/TalkBack. Montare soltanto `ClimateScreen` in un test non dimostra la destinazione iniziale dell'app.
- Calendario Android: selezione reale di entrambi gli estremi nello stesso `DateRangePicker`, conferma atomica, annullamento/Back senza modifiche, riapertura con range corrente, conferma disabilitata su selezione incompleta, singolo giorno, cambio mese/anno e bisestile. Test host per conversioni UTC indipendenti dal fuso dispositivo (inclusi cambi d'ora) e reducer; test UI su API 26/36 per interazione, rotazione, focus, TalkBack e testo ingrandito. Fixture via intent ammesse nei test di validazione/confronto, ma non sostitutive della prova del calendario. Equivalenti iOS/web solo alla riattivazione approvata.
- Tab e lista storico: test reducer/Intent per default media, selezione esclusiva, nuova query valida, invio invalido e conservazione della scelta su giorno/pagina, snapshot progressivi e retry. Verificare che il cambio tab non chiami repository o HTTP e non modifichi i parametri della query. Fixture con min/media/max diversi, zero, media nulla ma massima presente, meteo noto/ignoto e serie indisponibili; controllare il solo valore atteso per riga e assenza delle altre metriche, senza media derivata. Fixture di risposta con una variabile giornaliera aggiuntiva non nota alla UI: provarne conservazione Data → Domain → snapshot → tab/valore, unità, etichetta di fallback, null, assenza per alcuni anni, comparsa tardiva e assenza nel giorno corrente. Verificare che date e metadati non generino tab, che le variabili note non siano duplicate e che l'ordine sia deterministico. Test UI API 26/36 su tutti i tab generati, inclusi quelli aggiuntivi, anno/riferimento/data, paginazione, rotazione, focus, TalkBack e testo ingrandito.
- Righe compatte e pagine da 20 con chevron: test host e UI API 26/36 per data completa senza «Storico + anno», valore senza prefisso, indicatore separato del riferimento e heading del dato selezionato aggiornato per tutti i tab, inclusi quelli aggiuntivi. Verificare che TalkBack conservi metrica/data/unità nelle semantics anche senza prefissi visibili. Provare 0/1/19/20/21/39/40/41 serie nei limiti ammessi dal dominio, ultime pagine ridotte e navigazione avanti/indietro senza duplicati, salti o HTTP. Verificare che i due chevron siano ai lati del testo centrale `Serie a-b di n`, sostituiscano i vecchi pulsanti testuali, aggiornino riepilogo/righe e siano disabilitati ai limiti; controllare nomi e stati accessibili, target interattivi e leggibilità con testo ingrandito. Per 0/1 serie usare test di presentazione/limiti ove non rappresentabili da una query valida con N positivo, senza indebolire la validazione condivisa. Mantenere selezione, posizione, query e pagina su retry/rotazione/ritorno dalle informazioni; coprire cross-year e giorno non applicabile.
- Accettazione finale **Android**: stesso dataset atteso fino al rendering, non solo chiamata a caso d'uso. Controllare tutte le 21 serie e le 30 date dell'esempio attraverso tutti i tab generati dalla risposta, con valori coerenti per giorno/anno e stati indipendenti per metrica; una fixture estesa deve produrre più dei quattro tab iniziali.
- Accessibilità Android: test semantics, annunci e testo ingrandito più prove umane TalkBack. Verbale legato all'identità dei sorgenti/build/fixture verificati, con dispositivi, OS, casi, esiti e data; verbale assente/stale o difetti aperti bloccano il gate.
- JS/Native, bridge Apple e UI iOS/web non eseguiti come gate correnti. Le suite storiche conservano il proprio scope; nessuno skip equivale a successo.
- Smoke live opt-in su pochi giorni/geocoding, separato dalle prove deterministiche e non sostitutivo.

## Verification Plan

### Evidenza disponibile in questa fase

**Revisione righe compatte e paginazione del 23 dicembre 2026:** il task 5.2 risulta completato nel piano prima di questa revisione. Il codice ispezionato mostra ancora etichette «Storico/Riferimento + anno», prefissi dei valori e `SERIES_PAGE_SIZE = 5`. Data primaria, valori senza prefissi, heading della metrica e pagine da 20 con chevron ai lati del riepilogo sono pertanto modifiche progettate, non ancora implementate o provate. La proposta intermedia da 10 è stata sostituita su richiesta dell'utente prima dell'approvazione. Questa revisione modifica soltanto il design e riconcilia la review del piano; preserva checkbox e prove dei task completati, senza certificarli automaticamente contro il contratto aggiornato. Dopo approvazione servirà un task incrementale dedicato prima dell'accettazione 13.1. Le note seguenti sono evidenza storica delle revisioni precedenti, non descrizioni aggiornate del codice.

**Aggiornamento lista storico e tab del 23 dicembre 2026, corretto dopo review:** definiti lista per anno, catalogo aperto di tab per tutte le variabili climatiche giornaliere restituite e default temperatura media giornaliera. La precedente enumerazione di quattro metriche non era esaustiva e non vincola il catalogo. Il modello/parser corrente limitato alle metriche iniziali dovrà essere esteso prima di dichiarare soddisfatta questa scelta. La revisione riguarda solo il design: non introduce nuovi modelli/intent nel codice, non modifica renderer o test applicativi e non attesta l'esecuzione delle nuove prove. La consultazione resta giornaliera come nei requisiti approvati; nessuna aggregazione del periodo viene aggiunta.

**Aggiornamento home del 23 dicembre 2026:** ispezionato `MainActivity`: il codice corrente inizializza `queryVisible` a `false` e mostra prima la pagina informativa `HomeScreen`. La ricerca diretta nella home è quindi una modifica progettata, non ancora implementata né provata. In questa revisione cambiano solo la specifica e gli stati di review dipendenti; nessuna build o prova UI viene eseguita.

**Aggiornamento calendario del 23 dicembre 2026:** ispezionata l'implementazione Android `QueryDateRangePicker` con intent/messaggio di selezione atomica e adapter UTC. Nella verifica precedente della modifica sono passati `assembleDebug`, `assembleDebugAndroidTest` e 31 test host, inclusi due test del calendario; non sono stati eseguiti i nuovi flussi UI perché non vi erano dispositivi collegati. Questa revisione aggiorna solo il design e non ripete build/test, non certifica le prove UI né modifica le evidenze Walden. Le note seguenti conservano il contesto storico della revisione Android-first.

Il repository contiene già codice, wrapper, moduli e runner. In questa revisione sono stati ispezionati requisiti approvati, shared/build.gradle.kts e tools/verify.py: profilo Android-only e nuove suite non sono ancora presenti. Nessuna build o test applicativo è stato eseguito ora. I completamenti nel piano sono storia registrata, non riverifica corrente.

Ricerca originaria del 10 dicembre 2026: pagine Open-Meteo HTTP 403, documentazione ricavata dai sorgenti ufficiali senza equiparare il blocco all'indisponibilità API. Prove allora registrate: geocoding Legnano HTTP 200, id 3174921, coordinate 45.59788/8.91506, Europe/Rome; archivio 1–2 agosto 2024 HTTP 200 con ERA5 e quattro variabili. Header CORS permissivi allora osservati non certificano browser né condizioni future. Fonti/toolchain ricercate il 10–14 dicembre [S1–S16], non ricontrollate esternamente in questa revisione di scope.

### Prove da implementare nei task

I nomi seguenti sono contratti proposti per i nuovi gate, **non comandi già disponibili**. Il piano approvato fisserà comandi, test attesi e dipendenze; le suite esistenti non vengono rinominate retroattivamente.

| Gate proposto | Risultato osservabile |
| --- | --- |
| architecture-android | confini e fixture negative; nessuna esecuzione runtime browser/Apple |
| toolchain-android | versioni risolte corrette, build autonome shared/Android, test host/unitari, AAR e APK non vuoti, profilo android senza tooling JS/Native |
| domain-validation-android | input, fuso/Clock, zero HTTP se invalido, tutte le fixture comuni eseguite su host Android/JVM |
| domain-calendar-android | N+1, bisestili, cross-year, riferimento stabile e piano lazy |
| domain-weather-android | WMO, zero/null/ignoto, media e provenienza senza semplificare fixture |
| android-koin-mvi / smoke Android autonomo | grafo/reducer, manifest/Application/Activity e sentinella su API 26/36; mantenere suite esistente solo se realmente priva di dipendenze escluse |
| data-*-android / comparison-execution-android | contratti HTTP, policy e orchestrazione con fake, nessun runtime differito |
| bootstrap-android | engine e grafo reali, ownership, cancel e sessioni isolate senza bridge Apple/JS |
| android-query / android-comparison | avvio reale in home con form diretto, ricerca e risultati nella stessa pagina, ritorno dalle informazioni senza perdita di stato; zero HTTP su errori, query stabile, retry, race, semantica e rotazione su API 26/36 |
| acceptance-android | Legnano agosto 2025/N=20: 21 serie × 30 date navigabili; default media e cambio fra tutti i tab derivati dalle variabili giornaliere ricevute, inclusa una variabile aggiuntiva di fixture, data completa e solo valore per riga, heading della metrica, pagine 20/1 con riepilogo centrale e chevron disabilitati ai limiti, valori/stati attesi senza nuove richieste al cambio tab o pagina; cross-year, bisestili, fuso diverso, incompleto e risposte invertite |
| accessibility-android | nomi/valori/stati, non solo colore, testo ingrandito e verbale umano TalkBack aggiornato |

Prerequisiti Android assenti, test non eseguiti, report vecchi, lock modificati o output nel repository fanno fallire la prova interessata. Prove mirate durante implementazione; regressione Android finale nel task di accettazione. Nessuna installazione automatica. README e CI devono distinguere piattaforme attive, storicamente provate e differite.

Una consegna Android non equivale a consegna multipiattaforma. La certificazione Walden, quando richiesta, dovrà valutare il contratto Android approvato e le relative evidenze: non usare waiver impliciti o chiamare PASS una matrice inter-target incompleta.

## Requirement Coverage

| Requirement | Covered By |
| --- | --- |
| `R1` | Ricerca geografica; Geocoding; fixture e ricerca/selezione direttamente nella home Compose all'avvio |
| `R2` | Moduli; KMP; profilo Android; bootstrap; Koin/MVI confinati; build e avvio Android API 26/36 |
| `R3` | DailyWeather; archivio; WMO/null; lista per anno con catalogo aperto di tab per tutte le variabili giornaliere ricevute, incluse media/max/min/meteo, default media; date giornaliere, °C e testo senza aggregazioni implicite |
| `R4` | Parametri e invio direttamente in home; ValidateComparisonQuery; Clock; calendario di dominio 1–9999; selettore nativo unico del range e adapter ISO/UTC in presentation; conferma/annullamento; zero HTTP se invalido |
| `R5` | BuildComparisonPlan; N+1, cross-year/bisestili; commonTest su Android-host/JVM e accettazione Android |
| `R6` | Risultati nella home; lista N+1 con data effettiva e solo valore, heading della metrica, indicatore separato del riferimento e pagine da 20 con chevron ai lati del riepilogo; selettore del giorno e tab senza ricaricamento; snapshot/provenienza; query inviata distinta dal draft, attribuzioni e informazioni tecniche secondarie Android |
| `R7` | Orchestratore; scheduler; errori, parziale, retry, requestId; prove degradate e race |
| `R8` | Compose/TalkBack e verbale per i soli criteri attivi `R8.AC2`–`R8.AC4`; riferimento storico R8.AC1 conservato nella roadmap, senza copertura Android sostitutiva |
| `NFR1` | Domain comune senza dipendenze Android/UI/data; controlli import e prova runtime Android; nessuna parità JS/Native promessa |
| `NFR2` | Calendario, ISO locali, unità, dati assenti e provenienza; fixture e rendering Android |
| `NFR3` | Timeout/coda, snapshot, retry, cancellazione e prove errori parziali |
| `NFR4` | Semantica Compose, TalkBack, testo ingrandito e distinzioni non basate sul colore |
| `C1` | Unico shared domain/data e presentation Android separata; target futuri preservati |
| `C2` | Open-Meteo Integration; condizioni/attribuzioni e fonti storiche, rivalidazione prima della distribuzione |
| `C3` | Baseline invariata; gate Android autonomi, riattivazione futura con nuova matrice |
| `C4` | Rete necessaria; offline esplicito, nessuna garanzia di persistenza |
| `C5` | Limiti dell'evidenza dichiarati; incompatibilità sostanziali richiedono riesame, non sostituzioni silenziose |

## Sources

Fonti ereditate, non riconsultate in questa revisione: ricerca API del 10 dicembre 2026, toolchain dell'11 dicembre e Koin del 14 dicembre. Nessuna nuova versione viene scelta da questa revisione.

- [S1] API storica, variabili, dataset e attribuzioni: https://github.com/open-meteo/open-meteo-website/blob/main/src/routes/en/docs/historical-weather-api/+page.svelte e schema https://github.com/open-meteo/open-meteo-website/blob/main/static/docs/openapi/historical-weather.yml
- [S2] Geocoding/GeoNames: https://github.com/open-meteo/open-meteo-website/blob/main/src/routes/en/docs/geocoding-api/+page.svelte
- [S3] Termini: https://github.com/open-meteo/open-meteo-website/blob/main/src/routes/en/terms/+page.svelte e https://open-meteo.com/en/terms
- [S4] Prezzi/quote: https://github.com/open-meteo/open-meteo-website/blob/main/src/routes/en/pricing/+page.svelte
- [S5] Licenze: https://github.com/open-meteo/open-meteo-website/blob/main/src/routes/en/licence/+page.svelte
- [S6] Matrice KMP: https://kotlinlang.org/docs/multiplatform/multiplatform-compatibility-guide.html
- [S7] Interoperabilità Swift, riferimento futuro: https://kotlinlang.org/docs/native-objc-interop.html
- [S8] DOM Kotlin/JS, riferimento futuro: https://kotlinlang.org/docs/browser-api-dom.html
- [S9] Engine Ktor: https://ktor.io/docs/client-engines.html
- [S10] AGP 8.11, baseline precedente non normativa: https://developer.android.com/build/releases/past-releases/agp-8-11-0-release-notes
- [S11] Metadati librerie: https://repo.maven.apache.org/maven2/io/ktor/ktor-client-core/3.3.1/ktor-client-core-3.3.1.pom e https://repo.maven.apache.org/maven2/org/jetbrains/kotlinx/kotlinx-datetime/0.7.1/kotlinx-datetime-0.7.1.pom
- [S12] Gradle 9.5.1: https://docs.gradle.org/9.5.1/userguide/compatibility.html
- [S13] AGP 9.1.0: https://developer.android.com/build/releases/agp-9-1-0-release-notes
- [S14] Plugin Android KMP: https://developer.android.com/kotlin/multiplatform/plugin
- [S15] Kotlin integrato AGP: https://developer.android.com/build/migrate-to-built-in-kotlin
- [S16] Koin 4.1.1: https://repo.maven.apache.org/maven2/io/insert-koin/koin-android/4.1.1/koin-android-4.1.1.pom e https://repo.maven.apache.org/maven2/io/insert-koin/koin-core-jvm/4.1.1/koin-core-jvm-4.1.1.pom ; avvio https://github.com/InsertKoinIO/koin/blob/4.1.1/projects/android/koin-android/src/main/java/org/koin/android/ext/koin/KoinExt.kt ; DSL ViewModel https://github.com/InsertKoinIO/koin/blob/4.1.1/projects/android/koin-android/src/main/java/org/koin/androidx/viewmodel/dsl/ModuleExt.kt
