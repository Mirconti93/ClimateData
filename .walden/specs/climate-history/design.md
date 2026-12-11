---
walden_schema_version: v1alpha1
status: approved
approved_at: 2026-12-11T12:11:36Z
last_modified: 2026-12-11T12:11:36Z
approved_fingerprint: sha256:a290eb10f6c401e4bfbbca8c359a0a6f7cba81aa519e235326821e356abc7386
source_requirements_approved_at: 2026-12-10T16:48:09Z
source_requirements_fingerprint: sha256:00d1ee2978fea940f8c2d73a60432b44ea583e95370794e6a75185de2c10473b
---

# Feature Design

## Overview

ClimateData confronta temperatura e condizioni meteorologiche giornaliere di una località in un intervallo con anno esplicito con gli stessi periodi degli N anni precedenti: N+1 serie, inclusa quella di riferimento. Requisiti sorgente: `requirements.md`, approvati il 10 dicembre 2026.

Decisioni esplicite dell'utente:

- Un modulo Kotlin Multiplatform comune per domain e data, con presentation separate.
- Android con Jetpack Compose, iOS con SwiftUI, web con Kotlin/JS e DOM.
- Temperature giornaliere minima, media e massima; condizione meteorologica giornaliera.
- Prima versione personale/non commerciale, accesso diretto alle API gratuite Open-Meteo, senza backend applicativo né credenziali.

Non si introducono database, account, sincronizzazione, grafici obbligatori o previsioni. Il Design definisce la soluzione e le prove future: non costituisce evidenza di build già eseguite.

## Architecture

### Moduli e dipendenze

```text
androidApp/                         modulo Gradle Android / Jetpack Compose
webApp/                             modulo Gradle Kotlin/JS browser / DOM
iosApp/                             progetto Xcode / SwiftUI
shared/                             unico modulo Gradle KMP comune
  src/commonMain/kotlin/.../
    domain/model/                   entità, valori, errori tipizzati
    domain/repository/              contratti geografici e meteorologici
    domain/usecase/                 ricerca, validazione, piano e confronto
    data/remote/                    client Ktor e DTO Open-Meteo
    data/mapper/                    traduzione DTO -> dominio
    data/repository/                implementazioni dei contratti
    bootstrap/                      creazione del grafo di dipendenze
  src/androidMain/                  factory engine HTTP Android
  src/iosMain/                      engine Darwin e bridge di interoperabilità
  src/jsMain/                       engine JS
  src/commonTest/                    dominio e contratti HTTP con fixture
  src/androidHostTest/              controlli JVM/Android (nuovo plugin Android-KMP)
  src/iosTest/                      comportamento Native/bridge
  src/jsTest/                       comportamento JS
```

```text
presentation specifica -> casi d'uso e modelli domain
                                   ^
                                   |
                           implementazioni data -> Open-Meteo
bootstrap -> costruzione di repository e casi d'uso
```

`shared` contiene target Android, `iosArm64`, `iosSimulatorArm64` e `js(IR) { browser() }`. L'output Apple è un framework statico `ClimateShared`. `iosApp` è un modulo applicativo Xcode, non un fittizio modulo Kotlin con UI Swift.

Domain e data sono package distinti nello stesso modulo, come richiesto. `data` e DTO sono `internal`; il domain non importa `data`, bootstrap, Ktor, serialization, Android, UIKit, SwiftUI o DOM. La separazione interna non è imposta da due moduli Gradle: un test architetturale verifica gli import. Le presentation accedono a una factory pubblica di bootstrap ma non alle implementazioni data.

<!-- assumed: dependency injection manuale, senza framework DI, per il grafo ridotto della prima versione -->

### Stack e compatibilità

Revisione dell'11 dicembre 2026: l'utente richiede Gradle **9.5.1** e autorizza la migrazione coordinata di Kotlin, AGP e Xcode. Si adotta la seguente baseline documentariamente compatibile; build e avvii restano da provare dopo la riapprovazione di Design e Tasks.

<!-- assumed: Kotlin 2.4.21 e AGP 9.1.0 stabili, senza anteprime né aggiornamenti non necessari delle librerie applicative (source: autorizzazione utente; matrici ufficiali S6, S12, S13) -->

| Elemento | Scelta |
| --- | --- |
| Kotlin e plugin serialization/Compose compiler | 2.4.21 |
| Gradle wrapper | 9.5.1 |
| Android Gradle Plugin | 9.1.0 |
| JDK per Gradle e target JVM | 17 |
| Android | minSdk 26, compileSdk/targetSdk 36; SDK Build Tools 36.0.0 |
| UI Android | Jetpack Compose BOM 2025.10.01, Activity Compose 1.11.0 |
| Apple | Xcode 26.4, Swift del toolchain, deployment iOS 16.0+ |
| Web | Kotlin/JS IR, ES2015, DOM tramite kotlin-dom-api-compat 2.4.21 |
| Coroutines | kotlinx-coroutines 1.10.2 |
| HTTP | Ktor 3.3.1: OkHttp Android, Darwin iOS, Js browser |
| JSON | kotlinx-serialization-json 1.9.0 |
| Calendario | kotlinx-datetime 0.7.1, Clock iniettato tramite kotlin.time |
| Node per build/test web | 22 LTS, gestito dal tooling Gradle |

La matrice KMP indica per Kotlin 2.4.20–2.4.21 Gradle 7.6.3–9.7.0, AGP 8.5.2–9.3.1 e Xcode 26.4 [S6]. Gradle 9.5.1 dichiara test con AGP 9.0–9.2.0-alpha05 [S12]; AGP 9.1.0 richiede almeno Gradle 9.3.1 e JDK 17, con Build Tools 36.0.0 [S13]. La combinazione scelta rientra in queste intersezioni. Il Kotlin embedded di Gradle non è la versione del plugin KMP. I metadati Ktor/datetime della ricerca iniziale [S11] non provano la compilazione con il nuovo toolchain: tali librerie restano fissate e soggette alle prove reali.

Le versioni saranno fissate in `gradle/libs.versions.toml`, wrapper con checksum ufficiale e lockfile delle dipendenze JS; niente versioni dinamiche. Il plugin Compose è applicato solo a `androidApp` e allineato a Kotlin 2.4.21.

#### Migrazione coordinata e gate di recupero

- `shared`: sostituire `com.android.library` e il target Android legacy con `com.android.kotlin.multiplatform.library` 9.1.0 e `kotlin { android { ... } }`. Namespace, minSdk 26, compileSdk 36 e target JVM 17 restano espliciti. Abilitare i test host tramite la nuova DSL; migrare `androidUnitTest` a `androidHostTest` e aggiornare i comandi/report del runner. Nessuna UI o risorsa Android viene introdotta in shared [S14].
- `androidApp`: mantenere `com.android.application`, usare Kotlin integrato di AGP 9 e rimuovere `org.jetbrains.kotlin.android`. Allineare il KGP risolto a 2.4.21 con i plugin Kotlin condivisi e verificarne la versione; usare `kotlin.compilerOptions`, non `android.kotlinOptions`. Non disabilitare built-in Kotlin o la nuova DSL come scorciatoia [S15].
- Mantenere le build autonome e le composite build locali già presenti: ciascuna app Gradle consuma le coordinate stabili di shared con sostituzione tramite `includeBuild`; nessuna dipendenza dalla configurazione delle altre UI. Allineare catalogo, risoluzione plugin e convenzioni di output esterno in tutte le build.
- Aggiornare DOM compat, serialization e Compose compiler insieme a Kotlin; non aggiornare automaticamente BOM Compose, Ktor, coroutines o datetime. Rigenerare e revisionare i lockfile durante l'implementazione, mai durante le prove frozen.
- Prima del task 1.2, riallineare le asserzioni di baseline del task 1.1 alle nuove versioni, senza rimuovere controlli di integrità o confini, ed eseguire nuovamente la prova architecture con evidenza Walden. Aggiornare README, CI e probe per rendere diagnosticabili le versioni effettive.
- Provare separatamente build shared Android, app Android e web, poi smoke UI Android/web con output esterni e test realmente eseguiti. Verificare che lockfile e sorgenti non cambino durante le prove. Il successo della configurazione Gradle non dimostra l'avvio delle app.
- Apple: mantenere un gate dedicato differito dopo lo smoke Android/web, con Xcode 26.4 e simulatore iOS 26.4. Conservare framework statico ClimateShared, target device/simulatore ARM64 e deployment iOS 16; verificare compilazione framework, import SwiftUI e avvio dell'app tramite XCUITest con lo stesso valore sentinella. La mancanza di Xcode blocca questo gate, non quelli Android/web.
- Android API 26 assente resta un blocco dello smoke Android; API 26/36 e Chromium/Firefox/WebKit restano obbligatori per chiudere il relativo task. Nessuna installazione o selezione globale di toolchain avviene implicitamente con l'approvazione del Design.

#### Esecuzione incrementale con Apple differito

Su autorizzazione esplicita dell'utente, il recupero toolchain e lo smoke iniziale vengono divisi per piattaforma. Non cambiano i requisiti, la matrice o le prove finali richieste: cambia soltanto la sequenza dei gate iniziali.

- Il task 0.1 riguarda migrazione e prove Android/web: architecture, build standalone, test host/Android/browser, verifica delle versioni effettive, artefatti, lock congelati e output esterni. Può essere completato soltanto dopo tutte le asserzioni del proprio contratto rivisto; le prove parziali già raccolte non ne autorizzano la chiusura automatica.
- Il task 1.2 riguarda schermata Compose e pagina DOM che consumano il caso d'uso fake comune. Richiede test UI Android su API 26/36 e test browser sui tre engine previsti. L'assenza di Xcode non impedisce questo percorso.
- Un task Apple dedicato conserva gli obblighi estratti da 0.1 e 1.2: versioni effettive, lock dei target Native, framework simulatore, import Swift con deployment iOS 16, entry point SwiftUI e XCUITest della sentinella. Resta pending fino alla disponibilità di Xcode/simulatore; non viene dichiarato passed o rimosso dal piano. Prima di dichiarare completa l'integrazione dei tre target, questo task deve passare.
- Il profilo Gradle esplicito `verificationTargets=android-web` può escludere la configurazione dei target Apple per le prove Android/web. Il default `all` mantiene i target Apple; una prova Apple o inter-target non deve usare il profilo parziale. Il runner espone suite distinte: nessuno skip iOS viene convertito in un successo complessivo.
- Questa deroga di sequenza riguarda solo migrazione e smoke iniziali. Non riduce implicitamente le suite Native, bridge o accettazione dei task successivi, che mantengono i propri prerequisiti; un ulteriore rinvio richiederà revisione esplicita.
- Report e README distinguono Android/web verificati da Apple non eseguito. La consegna completa resta bloccata dal task Apple pending; non si applica alcuna deroga di release implicita.

Alternativa considerata: tenere un unico task incompleto finché Xcode non è disponibile. È più semplice formalmente ma blocca la progressione Android/web già autorizzata; si preferiscono gate separati e verificabili, senza eliminare copertura.

Alternative rivalutate: conservare Gradle 8.13 con la vecchia matrice sarebbe una migrazione minore ma contraddice la richiesta; cambiare solo il wrapper manterrebbe Kotlin/AGP fuori dalle gamme documentate. La migrazione coordinata usa plugin ufficiali senza aggiungere moduli o fallback legacy; il costo accettato è l'adeguamento di DSL, test e toolchain Apple.

Browser supportati: Chrome 131+, Firefox 133+, Safari 18.2+, inclusi browser mobili corrispondenti. Prove di rendering e interoperabilità su Chromium, Firefox e WebKit; verifica manuale su Safari reale. Per Android si verificano API 26 e 36; per iOS il deployment minimo e un simulatore iOS 26.4, con verifica su iOS 16 ove disponibile prima di dichiarare supporto testato a quel runtime.

## Options Considered

### A — UI specifiche, API dirette e dominio condiviso — scelta

- Compose Android, SwiftUI iOS, DOM Kotlin/JS web: scelta esplicita dell'utente.
- Nessun backend: coerente con uso personale/non commerciale confermato.
- UI e stato specifici; calendario, validazione, confronto e recupero dati non sono duplicati.
- Tradeoff: tre implementazioni di presentation da verificare sugli stessi scenari.

### B — Compose Multiplatform nei tre moduli — scartata

Alternativa coerente con la separazione dei moduli, ma non scelta dall'utente. Ridurrebbe la varietà dei framework, non autorizzerebbe una presentation dentro `shared`, e richiederebbe una diversa verifica di accessibilità web.

### C — Backend/proxy con cache centralizzata — rinviata

Utile per credenziali commerciali, quote condivise e cache fra utenti, ma introduce hosting, sicurezza e operatività non necessari per l'uso confermato. Un futuro uso commerciale riapre questa decisione; non si distribuiscono eventuali chiavi nei client.

### Dataset: ERA5 esplicito contro Best Match

Si sceglie `models=era5`: copertura dal 1940, disponibilità delle variabili richieste e coerenza del modello nel confronto pluridecennale. Best Match può combinare dataset nel tempo; ERA5-Land è più risoluto ma ha un diverso insieme di variabili. Non si aggiungono fallback di modello che rendano il confronto opaco [S1].

## Simplicity And Elegance Review

- Quattro unità applicative: un modulo condiviso, due moduli Gradle UI, un progetto Xcode; nessun ulteriore modulo domain/data o UI comune.
- Un client HTTP riutilizzabile per istanza applicativa; due repository e pochi casi d'uso.
- Nessun database, servizio DI, framework web, wrapper React, SDK meteo non ufficiale o pipeline di esportazione JS/TypeScript.
- Il web è scritto in Kotlin e consuma direttamente la variante JS di `shared`, senza esportare classi Kotlin a TypeScript.
- Il bridge iOS adatta chiamate e cancellazione, non ospita stato UI o regole meteorologiche.
- Revisione di semplicità: il confronto usa valori giornalieri e navigazione per data; una griglia gigante di 21 colonne o un motore grafico non sono necessari.
- Il solo cache layer è la deduplicazione in memoria della singola interrogazione; la persistenza resta rinviata.

## Components And Interfaces

### Ricerca geografica

`SearchLocations` valida testo non vuoto e invoca `LocationRepository.search(name)`. La risposta mantiene l'ordine del provider e tutti i risultati ricevuti; etichette con nome, regione e paese quando presenti. Nessuna geolocalizzazione automatica.

Contratto di dominio: `suspend fun search(name: String): LocationSearchResult`, con successo, elenco vuoto o errore tipizzato. La UI distingue mancata corrispondenza da rete/servizio. Riferimenti: `R1`.

### Validazione e pianificazione

`ValidateComparisonQuery` produce errori per campo senza avviare HTTP meteo. `BuildComparisonPlan` produce le N+1 serie e le relative posizioni di calendario. L'anno di riferimento non dipende dall'orologio: Clock serve soltanto per vietare date future nel fuso della località.

Calendario supportato: gregoriano, anni 1–9999, estremi inclusi; N intero positivo e non superiore a `startYear - 1`. Il limite del calendario non va confuso con la copertura ERA5. Input enormi o fuori intervallo vengono controllati prima della conversione a intero e prima di allocazioni.

Le serie fuori copertura restano descrittori senza richieste; il piano è lazy/paginato, non una matrice densa di tutti i giorni per N anni. Riferimenti: `R4`, `R5`.

### Recupero del confronto

`WeatherRepository.load(location, window)` restituisce dati giornalieri e metadati oppure un errore tipizzato. `GetWeatherComparison` coordina il piano, pubblica snapshot progressivi immutabili e conserva i risultati validi quando un'altra finestra fallisce.

Contratto applicativo Kotlin: `suspend fun execute(query, onUpdate): ComparisonSnapshot`. `onUpdate` riceve soltanto valori di dominio; nessun riferimento a ViewModel o componente UI. La cancellazione segue la coroutine chiamante; `CancellationException` non è convertita in errore di rete.

Le finestre sovrapposte sono deduplicate per coordinate, fuso, modello e intervallo. Gli intervalli necessari vengono uniti, poi suddivisi in richieste di massimo 366 date; le date sono distribuite alle rispettive serie senza perdere i metadati. Il limite è una scelta locale di contenimento, non un limite dichiarato dell'API. Massimo due richieste in volo e almeno un secondo fra avvii di richieste, con lo stesso scheduler anche per geocoding e retry. Non esiste una garanzia sulle quote condivise per IP o applicazione.

Nessun retry automatico illimitato. Su 429 si sospende la coda, si conserva il parziale e si rispetta `Retry-After`, se presente. Il retry esplicito riutilizza lo snapshot della query inviata e recupera le sole finestre fallite/non ancora caricate; i dati già validi non sono scartati. Riferimenti: `R3`, `R6`, `R7`.

### Presentation e composizione

Ogni piattaforma possiede `DraftQuery`, `submittedQuery`, stato di ricerca geografica e stato del confronto. Un contatore monotono `requestId` separa le interrogazioni. Nuovo invio: cancella il job precedente e accetta aggiornamenti soltanto se l'identificativo coincide. Anche la ricerca geografica applica questa protezione. Modificare il modulo non modifica le etichette dei risultati già ottenuti.

- Android: `ClimateViewModel`, coroutine in `viewModelScope`, stato osservabile da Compose; chiusura del client al termine del relativo scope applicativo.
- iOS: modello Swift `@MainActor ObservableObject`; `ClimateShared` espone da `iosMain` una façade di interoperabilità con callback e handle `cancel()`. Callback consegnate sul main dispatcher, chiusura idempotente e cancellazione del job padre. L'adattatore usa oggetti/enum esportabili e date ISO, evitando Flow, generics complessi e dipendenza dall'export Swift sperimentale. Gli errori attesi sono valori, non eccezioni Kotlin non dichiarate. Il view model Swift resta in `iosApp` [S7].
- Web: controller Kotlin/JS con `CoroutineScope` posseduto dall'applicazione; controlli DOM nativi, dipendenza Gradle da `shared`, nessun `@JsExport` richiesto. Distruggere il controller cancella i job e chiude il client.

La factory bootstrap costruisce repository e casi d'uso con Clock e scheduler iniettabili. Test e UI possono ricevere implementazioni fake dei contratti senza conoscere data.

## Data Models

| Modello | Contenuto |
| --- | --- |
| `Location` | id provider, nome, contesto amministrativo opzionale, paese, coordinate, fuso IANA |
| `ComparisonQuery` | località selezionata, startDate, endDate, precedingYears |
| `SeriesDescriptor` | offset 0..N, estremi nominali, etichetta degli anni, riferimento/storico |
| `CalendarPosition` | offset dell'anno rispetto all'inizio della serie, mese, giorno |
| `DailyWeather` | data locale, min/mean/max °C opzionali, codice WMO opzionale, condizione semantica |
| `DataProvenance` | Open-Meteo, ERA5, natura rianalisi, coordinate richieste e griglia restituita, fuso, istante recupero |
| `CellStatus` | available, missing, notApplicable, outOfCoverage, pendingPublication, failed |
| `RetrievalError` | network, timeout, rateLimited, service, malformedResponse, invalidProviderRequest |
| `ComparisonSnapshot` | query inviata, descrittori N+1, dati parziali, errori per finestra, avanzamento |

Le etichette localizzate delle condizioni appartengono alle presentation; il mapping codice WMO -> condizione semantica è nel domain. Codice sconosciuto è diverso da campo mancante. Min/max/mean provengono dall'API: la media non è `(min+max)/2`.

### Calendario, bisestili e allineamento

1. Offset 0 = riferimento; offset k = entrambe le date spostate di k anni di calendario, preservando mese/giorno nominali.
2. Si enumerano soltanto date realmente esistenti fra i limiti nominali inclusivi. Il 29 febbraio non viene clampato al 28 febbraio o traslato al 1 marzo.
3. Se un estremo non esiste nell'anno di destinazione, la finestra HTTP contiene solo i giorni esistenti interni ai limiti nominali. Un periodo costituito dal solo 29 febbraio non produce HTTP negli anni non bisestili.
4. Le posizioni di confronto sono l'unione ordinata delle posizioni di calendario di tutte le serie, comprese le date bisestili presenti solo nello storico. Chiave `(yearOffset, month, day)`: niente associazione per indice di lista o durata di 365 giorni.
5. Una posizione non esistente è `notApplicable`; una data esistente senza misura è `missing`. Negli intervalli che attraversano più anni, `yearOffset` evita collisioni fra date con uguale mese/giorno.
6. Le serie mantengono gli estremi e gli anni richiesti anche se sono totalmente indisponibili.

Esempi di prova: agosto 2025 con N=20 -> 21 serie 2005–2025; 20/12/2025–10/01/2026 -> storico immediato 20/12/2024–10/01/2025; 28/02/2025–01/03/2025 con storico 2024 -> riga 29 febbraio non applicabile al riferimento; solo 29/02/2024 -> nessun valore sostitutivo nel 2023.

## Open-Meteo Integration

### Geocoding

GET `https://geocoding-api.open-meteo.com/v1/search` con `name`, `count=10`, `language=it`, `format=json`. Parametri codificati dal client HTTP, non concatenati. Tutti i risultati restituiti sono selezionabili; assenza di `results` con risposta valida equivale a nessun risultato [S2].

Si usa il fuso IANA del risultato. Un risultato privo di fuso o con identificativo non supportato non viene sostituito implicitamente dal fuso del dispositivo: si espone un errore esplicito e si impedisce l'interrogazione meteo finché non è selezionata una località con fuso utilizzabile. Non si introduce un servizio esterno di risoluzione del fuso.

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

Si interpretano direttamente le date ISO di `daily.time`, senza convertirle in istanti UTC. Si verifica che il fuso restituito corrisponda alla richiesta; l'offset numerico non sostituisce le regole del fuso. Il codice meteo giornaliero è la **condizione più severa del giorno**, non la condizione prevalente in tutte le ore [S1].

Validazione risposta: array coerenti con `daily.time`, date uniche comprese nella finestra, unità attese e tipi validi. Array opzionale assente o valori nulli -> misure mancanti; lunghezze incoerenti, date duplicate o valori non finiti -> errore `malformedResponse` della finestra, senza compromettere gli altri risultati. `ignoreUnknownKeys=true` per campi aggiuntivi, senza inventare valori predefiniti per campi obbligatori.

### Copertura, pubblicazione e risorse

- ERA5 documentato dal 1 gennaio 1940, aggiornamento giornaliero con circa cinque giorni di ritardo [S1]. Date precedenti non generano richieste e restano fuori copertura.
- Nessun fallback a forecast/Best Match per i giorni recenti. Si richiedono le date non future; eventuali null recenti sono segnalati come non disponibili con possibile ritardo di pubblicazione, non garantiti come pronti a una data precisa.
- Se l'API rifiuta l'estremo recente con un intervallo ammissibile, il client recupera il sottointervallo ammesso e marca la coda non pubblicata. Un 400 non interpretabile resta un errore provider: non si eliminano anni arbitrariamente.
- Per date molto lontane nel passato vengono allocati soltanto descrittori lazy; si recuperano finestre nella copertura effettiva. Navigazione paginata delle date e serie, senza costruire l'intero prodotto cartesiano in memoria.
- Timeout per richiesta: 30 secondi; errori distinti e retry esplicito. Nessuna promessa di latenza del provider.

## Presentation And Accessibility

Una schermata principale contiene ricerca località, selezione del risultato, date complete, N e invio. La sezione risultati mantiene un'intestazione immutabile con località e query inviata, indicatore di riferimento, avanzamento e stato di completezza.

Confronto: selettore della posizione di calendario e tabella/elenco di tutti gli anni per quel giorno, con anno/estremi, minima/media/massima °C e condizione testuale. È possibile scorrere tutte le date e paginare gli anni senza perderne nessuno; nessuna aggregazione sostituisce i valori giornalieri. Gli intervalli multi-anno distinguono l'offset dell'anno. Una riga non disponibile espone il motivo, non soltanto un trattino.

- Web: `form`, `label`, `button`, `table`, intestazioni associate, focus visibile, ordine tastiera naturale; stato con `role=status`/`aria-live`, errori collegati ai campi. Scrittura di testo tramite `textContent`, non HTML interpolato.
- Android: semantica Compose, etichette TalkBack, stato annunciabile e controlli adattabili alle dimensioni del testo.
- iOS: label/value/hint SwiftUI accessibili, aggiornamenti di stato esposti a VoiceOver e supporto Dynamic Type.
- Stato e serie distinti anche con testo/etichette, mai solo colore. Cambiare pagina non sposta il focus in modo imprevedibile.

Riferimenti: `R1`, `R3`, `R4`, `R6`, `R7`, `R8`.

## Error Handling

| Evento | Comportamento |
| --- | --- |
| Campi invalidi | errore locale per campo; nessuna richiesta meteo |
| Geocoding vuoto / errore | stati distinti, selezione manuale correggibile |
| Offline / timeout / 5xx | errore esplicito, conservazione parziale, retry della query inviata |
| 429 | pausa della coda, messaggio limite, rispetto Retry-After |
| Una finestra fallisce | errori sulle relative date, altre finestre disponibili |
| Dato nullo / codice ignoto | mancante / condizione sconosciuta, senza valori inventati |
| Serie fuori copertura | descrittore conservato, nessun HTTP inutile |
| Risposta superata | scartata tramite requestId anche se la cancellazione arriva tardi |
| Uscita dalla schermata | cancellazione del job e rilascio risorse possedute |

Le diagnostiche di sviluppo riportano tipo d'errore, stato HTTP e identificativo locale; niente log persistenti con query/località complete per impostazione predefinita.

## Security And Service Conditions

Uso personale/non commerciale confermato esplicitamente dall'utente. Nessun backend, chiave API o segreto nei client. HTTPS verso due host fissi; credenziali/cookie non inviati dal browser. Le coordinate e la ricerca geografica sono trasmesse a Open-Meteo, da dichiarare nell'informativa dell'app.

I termini del servizio gratuito riportano meno di 10.000 chiamate/giorno, 5.000/ora e 600/minuto; la pagina prezzi riporta anche 300.000/mese. Quote possono essere condivise per IP/applicazione e dipendere dal peso delle richieste; lo scheduler locale non certifica il rispetto globale né garantisce accesso [S3, S4].

Attribuzioni visibili nella sezione risultati/informazioni: Open-Meteo con link, dati ERA5/Copernicus con riferimenti applicabili indicati dalla documentazione, CC BY 4.0 e GeoNames per la ricerca geografica [S1, S2, S5]. Indicare che i dati sono rianalisi su griglia e che la presentazione seleziona/confronta i valori senza modificarli. L'accesso gratuito non è una licenza commerciale del servizio; monetizzazione o chiavi a pagamento richiedono riapertura di questa decisione.

## Failure Modes And Tradeoffs

- Unico modulo comune: i confini domain/data sono protetti da visibilità e test sugli import, non da due compilazioni separate. È il compromesso richiesto.
- ERA5 è coerente nel tempo ma non è una misura puntuale della località e ha ritardo di pubblicazione. Si espongono fonte, griglia e indisponibilità; niente cambio di modello nascosto.
- Nessun backend: deployment statico web e app autonome, ma quote per IP/app e CORS dipendono dal provider. Un blocco CORS è un errore di servizio; non si introduce un proxy non approvato.
- Tre UI: maggior costo di presentation, ridotto mantenendo regole e fixture condivise; i test dei flussi devono essere ripetuti su ciascun target.
- Bridge Apple: callback e cancellazione esplicite evitano dipendenze di export sperimentali, ma richiedono prove di threading, deallocazione e doppio cancel.
- Intervalli e N grandi: piano lazy, unione delle finestre, paginazione e concorrenza limitata; nessun tetto silenzioso di 20 anni e nessuna garanzia di un risultato immediato per richieste enormi.

## Testing Strategy

- Unit test domain in `commonTest`: validazione, Clock/fuso, piano N+1, cross-year, bisestili, copertura e condizioni WMO; stessa logica eseguita su JVM, JS e Native.
- Data contract con Ktor MockEngine: fixture JSON, URL/parametri, null, array errati, errori, timeout, 429/Retry-After, date recenti e coordinate della griglia. Nessuna rete esterna nei test deterministici.
- Test orchestratore con clock/scheduler finti: concorrenza <=2, distanziamento, deduplicazione, cancellazione e successi parziali.
- Test architetturali: import vietati nel domain, `internal` per data, nessun framework UI in shared.
- Android: test ViewModel e Compose UI su emulatore, TalkBack manuale.
- iOS: XCTest per bridge e view model Swift, XCUITest dei flussi, VoiceOver manuale.
- Web: test Kotlin/JS browser più E2E su Chromium/Firefox/WebKit con fixture HTTP; tastiera e screen reader, Safari reale per completare la copertura dichiarata.
- Smoke live opt-in su pochi giorni e geocoding, non prova obbligatoria di ogni test o di ogni anno storico.

## Verification Plan

### Evidenza disponibile in questa fase

Ricerca del 10 dicembre 2026: le pagine Open-Meteo hanno restituito HTTP 403 nell'ambiente; sono stati usati i sorgenti del sito nel repository ufficiale, senza trattare il 403 come indisponibilità dell'API. La versione delle fonti è quella consultata alla data di ricerca, non un contratto immutabile del provider.

- Geocoding `name=Legnano&count=10&language=it&format=json`: HTTP 200, località id 3174921, coordinate 45.59788/8.91506 e fuso Europe/Rome.
- Archivio: coordinate campione 45.60/8.91, 1–2 agosto 2024, fuso Europe/Rome, modello ERA5 e le quattro variabili richieste: HTTP 200, due date con temperature e codici meteo valorizzati.
- Entrambi gli endpoint hanno restituito `Access-Control-Allow-Origin: *` a una richiesta con `Origin: http://localhost:8080`. È evidenza degli header, non un test browser completo né una garanzia futura.
- Compatibilità documentale KMP/Gradle/AGP/Xcode e metadati Ktor/datetime verificati [S6, S10, S11].

Non sono stati creati codice applicativo, wrapper Gradle o progetto Xcode; nessuna build, suite UI o verifica di accessibilità è già stata eseguita. La matrice è documentariamente compatibile; la conferma eseguibile avviene nei task iniziali sui tre target prima di sviluppare i flussi completi.

### Prove da implementare nei task

| Prova | Risultato osservabile |
| --- | --- |
| Integrazione minima Android/web | avvio Android API 26/36 e web JS sui tre engine che invocano lo stesso caso d'uso fake; prove UI del valore sentinella |
| Integrazione minima Apple differita | framework ClimateShared importabile da SwiftUI con deployment iOS 16, avvio sul simulatore iOS 26.4 e XCUITest della stessa sentinella; obbligatoria prima di dichiarare completa l'integrazione dei tre target |
| Query Legnano agosto 2025, N=20 | esattamente 21 descrittori; 30 giorni per serie nella fixture completa |
| Input invalido | messaggio corretto e contatore chiamate meteo pari a zero |
| Calendario/fuso | date identiche cambiando fuso del dispositivo; confronto corretto al cambio anno e su bisestili |
| Recupero parziale | una serie fallisce, le altre restano leggibili; retry conserva la query inviata |
| Gara fra richieste | risposta vecchia completata dopo quella nuova non sostituisce i risultati |
| Provenienza | ERA5/rianalisi e condizione giornaliera più severa dichiarati, attribuzioni visibili |
| Accessibilità | flusso web senza mouse; date/valori/stati leggibili con TalkBack, VoiceOver e screen reader web |
| Risorse | nessun prodotto cartesiano eager; finestre deduplicate, non oltre due richieste simultanee |

I nomi dei test e i comandi riproducibili saranno fissati nei task, non inventati come se esistessero già. Le prove live restano separate dalle fixture. Un fallimento della compatibilità o una limitazione sostanziale delle API impone riesame del Design o dei requisiti, non una riduzione nascosta dei target.

## Requirement Coverage

| Requirement | Covered By |
| --- | --- |
| `R1` | Ricerca geografica; Geocoding; fixture risultati, vuoto, offline e omonimi; UI selezione |
| `R2` | Moduli e dipendenze; stack; bootstrap; test architetturali; build minima dei tre target |
| `R3` | DailyWeather; archivio; mapping WMO e null; date locali; UI con unità e testo |
| `R4` | ValidateComparisonQuery; calendario 1–9999; Clock iniettato; form; prove zero HTTP su errori |
| `R5` | BuildComparisonPlan; N+1; algoritmo bisestili/cross-year; fixture condivise su JVM/JS/Native |
| `R6` | ComparisonSnapshot e DataProvenance; confronto per posizione; intestazione query inviata; attribuzioni |
| `R7` | GetWeatherComparison; scheduler; errori tipizzati; retry; requestId; test parziali e gare |
| `R8` | Presentation And Accessibility; test tastiera, semantica e annunci; verifica assistiva manuale |
| `NFR1` | Domain comune, visibilità, test import, compatibilità e build dei tre target |
| `NFR2` | Calendario esplicito, date ISO, unità, stato dei dati e provenienza; test di integrità |
| `NFR3` | Coda limitata, timeout, snapshot progressivi, retry e cancellazione; prove degradate |
| `NFR4` | Controlli nativi/DOM semantico, etichette e stato accessibile; matrice assistiva |
| `C1` | Confini logici nel singolo shared e presentation specifiche |
| `C2` | Open-Meteo Integration; Security And Service Conditions; fonti e probe API |
| `C3` | Stack e compatibilità; build di integrazione minima obbligatoria nei task |
| `C4` | Errori offline espliciti; nessuna persistenza/offline promessa |
| `C5` | Evidenze limitate esplicitamente; riesame obbligatorio per incompatibilità sostanziali |

## Sources

Fonti ufficiali: ricerca iniziale del 10 dicembre 2026; revisione toolchain dell'11 dicembre 2026 per S6, S12–S15. Le evidenze iniziali su API e vecchia matrice non sono prove della nuova build.

- [S1] API storica, variabili, dataset e attribuzioni: https://github.com/open-meteo/open-meteo-website/blob/main/src/routes/en/docs/historical-weather-api/+page.svelte e schema https://github.com/open-meteo/open-meteo-website/blob/main/static/docs/openapi/historical-weather.yml
- [S2] Geocoding e GeoNames: https://github.com/open-meteo/open-meteo-website/blob/main/src/routes/en/docs/geocoding-api/+page.svelte
- [S3] Termini: https://github.com/open-meteo/open-meteo-website/blob/main/src/routes/en/terms/+page.svelte (pagina pubblica https://open-meteo.com/en/terms).
- [S4] Prezzi e quote: https://github.com/open-meteo/open-meteo-website/blob/main/src/routes/en/pricing/+page.svelte
- [S5] Licenza e attribuzioni: https://github.com/open-meteo/open-meteo-website/blob/main/src/routes/en/licence/+page.svelte
- [S6] Matrice KMP: https://kotlinlang.org/docs/multiplatform/multiplatform-compatibility-guide.html (riconsultata l'11 dicembre 2026 per la revisione Gradle 9.5.1).
- [S7] Interoperabilità Objective-C/Swift: https://kotlinlang.org/docs/native-objc-interop.html
- [S8] DOM Kotlin/JS: https://kotlinlang.org/docs/browser-api-dom.html
- [S9] Engine Ktor: https://ktor.io/docs/client-engines.html
- [S12] Compatibilità Gradle 9.5.1: https://docs.gradle.org/9.5.1/userguide/compatibility.html (consultata l'11 dicembre 2026; gamma AGP testata, distinta dalla matrice KMP).
- [S13] AGP 9.1.0, requisiti Gradle/JDK/SDK: https://developer.android.com/build/releases/agp-9-1-0-release-notes
- [S14] Plugin Android per KMP e migrazione DSL/test: https://developer.android.com/kotlin/multiplatform/plugin
- [S15] Kotlin integrato in AGP 9, allineamento KGP e compilerOptions: https://developer.android.com/build/migrate-to-built-in-kotlin
- [S10] AGP 8.11 (baseline precedente, non normativa per la revisione): https://developer.android.com/build/releases/past-releases/agp-8-11-0-release-notes
- [S11] Metadati delle dipendenze: https://repo.maven.apache.org/maven2/io/ktor/ktor-client-core/3.3.1/ktor-client-core-3.3.1.pom e https://repo.maven.apache.org/maven2/org/jetbrains/kotlinx/kotlinx-datetime/0.7.1/kotlinx-datetime-0.7.1.pom
