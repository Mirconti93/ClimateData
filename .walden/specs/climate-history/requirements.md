---
walden_schema_version: v1alpha1
status: approved
approved_at: 2026-12-22T11:47:46Z
last_modified: 2026-12-22T11:47:46Z
approved_fingerprint: sha256:b7ccf2ba1980897264b8ba5af630838850f955747707cb4ad0b7f63a4a8d1952
---

# Requirements Document

## Introduction

ClimateData è un'applicazione Kotlin Multiplatform con **Android come unico target della release corrente**. iOS e web restano nella roadmap, ma i relativi sviluppi, integrazioni e prove sono congelati e rinviati a task futuri esplicitamente approvati. Consente di selezionare una località, consultare temperatura e condizioni meteorologiche in un intervallo temporale e confrontare lo stesso periodo negli ultimi N anni specificati dall'utente, usando le API pubbliche Open-Meteo.

Esempio guida: consultare temperatura e condizioni meteorologiche a Legnano tra il 1 e il 30 agosto, con storico degli ultimi 20 anni.

La granularità giornaliera è stata scelta esplicitamente dall'utente: temperatura minima, media e massima per giorno e condizioni meteorologiche giornaliere. L'utente sceglie un intervallo con anno di riferimento esplicito e N anni precedenti: il risultato comprende N+1 serie, inclusa quella di riferimento. Esempio: 1–30 agosto 2025 con N=20 produce la serie 2025 e le 20 serie dal 2005 al 2024.

Questa revisione è proposta per approvazione del perimetro Android-first. Non autorizza implementazione né certifica piattaforme o prove non eseguite.

### Perimetro della release corrente e roadmap

- Obbligatori ora: entry point Android, domain/data in `shared`, presentation Android con Compose/MVI/Koin, integrazione Open-Meteo, test e accessibilità Android.
- iOS e web: nessun nuovo sviluppo, migrazione, bridge, build, test browser/Native, VoiceOver o verifica Safari richiesto per completare Android. I relativi gate non sono prerequisiti della release Android; questo è un cambio esplicito di scope, non uno skip convertito in PASS.
- Conservare sorgenti, configurazioni, fixture comuni ed evidenze storiche iOS/web senza dichiararli compatibili con le modifiche future a `shared`. Non eliminare i target o riscrivere prove già completate per farle apparire Android-only.
- La logica comune resta portabile e indipendente da Android/presentation; le nuove funzionalità comuni sono provate sul runtime Android-host/JVM e integrate su Android. Non è promessa parità eseguibile JS/Native nella release corrente.
- Prima della riattivazione, task futuri dovranno recuperare toolchain, build, fixture comuni, bridge, UI, accessibilità e regressione inter-target. La matrice minima e le versioni iOS/web saranno rivalidate, non assunte ancora compatibili.
- Il riferimento storico R8.AC1 è conservato nella sola roadmap differita, fuori dal catalogo dei criteri di accettazione attivi. I criteri funzionali della release si applicano ad Android e, ove pertinente, alla logica condivisa.

<!-- assumed: KMP e separazione domain/data-presentation mantenuti, Android unico target attivo; iOS/web differiti senza cancellare il lavoro esistente (source: scelta esplicita dell'utente in questa revisione) -->

## Requirements

### R1 Ricerca e selezione della località

**User Story:** Come utente, voglio cercare una località per nome e distinguerla dalle omonime, per consultare i dati del luogo corretto.

#### Acceptance Criteria

1. `R1.AC1` WHEN the user submits a non-empty place name, the system SHALL display matching locations returned by the Open-Meteo geocoding service.
   - Acceptance check: una ricerca con risposta contenente più risultati rende selezionabili tutti i risultati restituiti.
2. `R1.AC2` The system SHALL label each location result with the geographical context available from the provider.
   - Acceptance check: ogni risultato mostra nome, regione e paese quando presenti nella risposta, senza inventare i campi assenti.
3. `R1.AC3` WHEN the user selects a location result, the system SHALL use that result's coordinates as the location for subsequent weather queries.
   - Acceptance check: due località omonime con coordinate diverse producono interrogazioni riferite alla rispettiva selezione.
4. `R1.AC4` IF the geocoding service returns no matches, THEN the system SHALL display an explicit no-results message.
   - Acceptance check: un elenco vuoto non appare come una ricerca ancora in caricamento.
5. `R1.AC5` IF the geocoding service cannot be reached, THEN the system SHALL display a location-search failure message.
   - Acceptance check: un errore di rete non è presentato come assenza di località corrispondenti.
6. `R1.AC6` IF the user submits a blank place name, THEN the system SHALL display a required-location validation message.
   - Acceptance check: spazi o testo vuoto non avviano una ricerca geografica.

### R2 Confini architetturali e target

**User Story:** Come manutentore, voglio sviluppare Android con domain e data condivisi e presentation separata, per consentire future implementazioni iOS/web senza duplicare la logica di business.

#### Acceptance Criteria

1. `R2.AC1` The system SHALL provide an Android application entry point.
   - Acceptance check: l'app Android si avvia sulle API 26 e 36 definite nel Design; avvio e build iOS/web non sono richiesti per questa release.
2. `R2.AC2` The system SHALL contain its domain and data layers in one common Kotlin Multiplatform module.
   - Acceptance check: modelli di dominio, casi d'uso, contratti dei repository e implementazioni data risiedono nel modulo comune.
3. `R2.AC3` The system SHALL isolate Android presentation in the Android application module.
   - Acceptance check: schermate, stato MVI e wiring Koin Android risiedono in `androidApp`, non nel modulo comune domain/data; i moduli iOS/web esistenti restano separati e congelati.
4. `R2.AC4` The system SHALL keep the domain layer independent of concrete data implementations and platform presentation code.
   - Acceptance check: le dipendenze del domain non includono implementazioni di rete, schermate o framework UI; data implementa contratti del domain.

### R3 Consultazione meteorologica giornaliera

**User Story:** Come utente, voglio consultare temperature e condizioni giorno per giorno, per riconoscere l'andamento meteorologico del periodo selezionato.

#### Acceptance Criteria

1. `R3.AC1` WHEN the weather service returns daily temperature data, the system SHALL display the available minimum, mean and maximum temperature for each day.
   - Acceptance check: le tre misure sono etichettate distintamente e associate alla rispettiva data.
2. `R3.AC2` WHEN the weather service returns a daily weather code, the system SHALL display the corresponding textual weather condition for that day.
   - Acceptance check: la condizione è comprensibile senza dover interpretare il codice numerico o una sola icona.
3. `R3.AC3` The system SHALL display daily temperatures in degrees Celsius.
   - Acceptance check: l'unità °C è esplicitata nella consultazione.
   <!-- assumed: gradi Celsius nella prima versione, coerenti con il contesto italiano dell'esempio -->
4. `R3.AC4` The system SHALL associate each daily record with its calendar date in the selected location's time zone.
   - Acceptance check: cambiare il fuso orario del dispositivo non sposta i dati su un giorno diverso.
5. `R3.AC5` IF a requested daily measurement is missing from the provider response, THEN the system SHALL mark that measurement as unavailable.
   - Acceptance check: un valore nullo non è convertito in zero né sostituito con una misura inventata.
6. `R3.AC6` IF a daily weather code is unrecognized, THEN the system SHALL label that day's weather condition as unknown.
   - Acceptance check: un codice non supportato non produce una condizione meteorologica fuorviante.

### R4 Parametri dell'interrogazione

**User Story:** Come utente, voglio scegliere l'intervallo completo di anno e il numero di anni precedenti, per controllare esplicitamente il confronto.

#### Acceptance Criteria

1. `R4.AC1` The system SHALL provide inputs for a start date, an end date and the number N of preceding years.
   - Acceptance check: le due date includono l'anno; N è etichettato come anni precedenti, escluso il riferimento.
2. `R4.AC2` IF the user submits a query without a selected location, THEN the system SHALL display a location-selection validation error.
   - Acceptance check: una ricerca testuale non equivale alla selezione di un risultato geografico.
3. `R4.AC3` IF the user submits missing or invalid calendar dates, THEN the system SHALL display a date validation error.
   - Acceptance check: una data non esistente, come il 30 febbraio, non avvia interrogazioni meteo.
4. `R4.AC4` IF the user submits an end date earlier than the start date, THEN the system SHALL display an interval-order validation error.
   - Acceptance check: un intervallo di un solo giorno è valido; uno con estremi invertiti non lo è.
5. `R4.AC5` IF the user submits N outside the positive integers that keep all requested years within the supported calendar, THEN the system SHALL display a history-length validation error.
   - Acceptance check: zero, numeri negativi, frazioni e valori che generano anni di calendario non rappresentabili sono rifiutati prima delle richieste meteo.
6. `R4.AC6` IF the user submits an end date after today's date in the selected location, THEN the system SHALL display a future-period validation error.
   - Acceptance check: il confronto riguarda dati storici, non previsioni; i dati recenti non ancora pubblicati seguono R7.
   <!-- assumed: previsioni fuori ambito; la data odierna può essere richiesta ma non implica disponibilità dei dati -->
7. `R4.AC7` IF any query input fails validation, THEN the system SHALL prevent weather requests for that submission.
   - Acceptance check: correggendo l'input diventa possibile inviare una nuova interrogazione valida.

### R5 Costruzione dello storico e calendario

**User Story:** Come utente, voglio confrontare lo stesso periodo nei precedenti N anni, per interpretare correttamente ciascuna serie annuale.

#### Acceptance Criteria

1. `R5.AC1` WHEN the user submits a valid query, the system SHALL construct one reference series plus N preceding-year series.
   - Acceptance check: 1–30 agosto 2025 e N=20 identificano esattamente 21 serie, dal 2005 al 2025 inclusi; eventuali serie indisponibili restano identificate.
2. `R5.AC2` The system SHALL derive each preceding period by shifting both reference dates backwards by the same number of calendar years.
   - Acceptance check: 20 dicembre 2025–10 gennaio 2026 genera, per il primo anno precedente, 20 dicembre 2024–10 gennaio 2025; non viene applicata una sottrazione fissa di 365 giorni.
3. `R5.AC3` The system SHALL include both interval endpoints in each series.
   - Acceptance check: 1–30 agosto comprende 30 date; estremi uguali comprendono una data.
4. `R5.AC4` IF a reference calendar day does not exist in a corresponding historical year, THEN the system SHALL mark that comparison position as not applicable.
   - Acceptance check: il 29 febbraio non diventa il 28 febbraio o il 1 marzo negli anni non bisestili; le altre date restano confrontabili. Se il 29 febbraio è un estremo, si interrogano solo i giorni esistenti del periodo proiettato.
   <!-- assumed: nessuna interpolazione o sostituzione del 29 febbraio -->
5. `R5.AC5` The system SHALL preserve the requested reference year independently of the current year.
   - Acceptance check: la stessa interrogazione agosto 2025 e N=20 identifica le stesse serie anche se eseguita nel 2027.

### R6 Presentazione del confronto e provenienza

**User Story:** Come utente, voglio leggere e confrontare i dati dei diversi anni senza confondere date, unità e provenienza.

#### Acceptance Criteria

1. `R6.AC1` WHEN weather results become available, the system SHALL provide a daily comparison view aligned by calendar position across the requested series.
   - Acceptance check: il 1 agosto di ciascun anno occupa la stessa posizione di confronto; sono consultabili tutte le date richieste e tutte le serie disponibili, non soltanto un riepilogo.
2. `R6.AC2` The system SHALL distinguish the reference series from its historical series with explicit labels.
   - Acceptance check: sono visibili gli anni effettivi; gli intervalli a cavallo d'anno riportano entrambi gli anni.
3. `R6.AC3` The system SHALL display the location and requested interval associated with the visible results.
   - Acceptance check: modificare il modulo senza inviarlo non rietichetta i risultati precedenti come se appartenessero ai nuovi parametri.
4. `R6.AC4` The system SHALL identify Open-Meteo as the source of the displayed weather data.
   - Acceptance check: la consultazione include attribuzione e collegamento alla fonte secondo le condizioni applicabili verificate nel Design.
5. `R6.AC5` The system SHALL disclose the nature of the historical dataset used for the results.
   - Acceptance check: i dati di rianalisi non sono descritti come misurazioni effettuate da una stazione locale; modello o dataset sono indicati ove identificabili.

### R7 Caricamento, indisponibilità e recupero

**User Story:** Come utente, voglio distinguere un caricamento da un errore o da dati mancanti, per capire quanto sia completo il confronto.

#### Acceptance Criteria

1. `R7.AC1` WHILE a weather query is pending, the system SHALL display a loading state.
   - Acceptance check: una richiesta in corso non appare come una tabella definitivamente vuota.
2. `R7.AC2` IF weather requests fail because of connectivity or service errors, THEN the system SHALL display an explicit retrieval-failure state.
   - Acceptance check: timeout, assenza di rete e risposte non interpretabili non sono presentati come assenza di fenomeni meteorologici.
3. `R7.AC3` IF the provider rejects requests because of rate limits, THEN the system SHALL display a rate-limit message.
   - Acceptance check: il messaggio distingue il limite temporaneo da un errore nei parametri dell'utente.
4. `R7.AC4` IF only part of the requested data is available, THEN the system SHALL identify the incomplete series or dates.
   - Acceptance check: un anno mancante non scompare silenziosamente dal totale N+1; una risposta vuota non è indicata come completa.
5. `R7.AC5` IF part of a multi-series retrieval fails, THEN the system SHALL keep successfully retrieved series available for consultation.
   - Acceptance check: un errore su un anno non elimina i risultati validi degli altri anni.
6. `R7.AC6` WHEN the user activates retry after a retrieval failure, the system SHALL repeat retrieval for the same submitted query parameters.
   - Acceptance check: il tentativo usa località, date e N dell'interrogazione fallita, non eventuali modifiche non inviate nel modulo.
7. `R7.AC7` IF a requested period falls outside the provider's documented coverage, THEN the system SHALL mark that period as outside available coverage.
   - Acceptance check: il risultato distingue gli anni fuori copertura da quelli falliti per rete; non promette una copertura universale per qualunque N.
8. `R7.AC8` IF a response belongs to a query superseded by a newer submission, THEN the system SHALL prevent that response from replacing the newer query's results.
   - Acceptance check: due ricerche completate in ordine inverso non mostrano i risultati della vecchia ricerca sotto i parametri della nuova.

### R8 Accessibilità dei flussi principali

**User Story:** Come utente Android che usa tecnologie assistive, voglio poter configurare e leggere il confronto senza dipendere da gesti, colori o grafici.

#### Acceptance Criteria

1. `R8.AC2` The system SHALL expose accessible names and values for Android inputs and daily weather results.
   - Acceptance check: TalkBack identifica date, anno, tipo di temperatura, unità e condizione testuale; VoiceOver e screen reader web sono rinviati.
2. `R8.AC3` WHEN a query's loading or error status changes, the system SHALL expose the new status to assistive technologies.
   - Acceptance check: l'esito è rilevabile senza dover individuare visivamente il cambiamento.
3. `R8.AC4` The system SHALL distinguish reference, historical and unavailable data without relying exclusively on color.
   - Acceptance check: le etichette consentono di interpretare i risultati anche senza percepire i colori.

## Non-Functional Requirements

- `NFR1` Portabilità strutturale e separazione architetturale: domain/data restano in KMP, senza dipendenze del domain da Android, presentation o implementazioni data; verificabile con `R2.AC1`–`R2.AC4`, controlli degli import e casi `R5` sulla logica comune eseguiti su Android-host/JVM. Compatibilità eseguibile JS/Native differita.
- `NFR2` Integrità e riproducibilità: unità, calendario, dati assenti e provenienza non devono essere ambigui; verificabile con `R3.AC3`–`R3.AC6`, `R5.AC1`–`R5.AC5` e `R6.AC5`.
- `NFR3` Resilienza: errori o ritardi del provider non devono far apparire completo un confronto incompleto né contaminare una ricerca successiva; verificabile con `R7.AC1`–`R7.AC8`.
- `NFR4` Accessibilità Android: configurazione e lettura dei risultati devono essere utilizzabili con TalkBack, testo ingrandito ed etichette non basate sul solo colore; verificabile con `R8.AC2`–`R8.AC4`. Tastiera web (riferimento storico R8.AC1 nella roadmap), screen reader web e VoiceOver sono differiti.

Non sono introdotti SLA numerici di risposta dipendenti dal provider. Piattaforme/versioni minime e prove di compatibilità concrete saranno definite nel Design.

## Constraints And Dependencies

- `C1` Kotlin Multiplatform e separazione Clean Architecture secondo `.walden/constitution.md`.
- `C2` Open-Meteo come sorgente geografica e meteorologica; endpoint, variabili giornaliere, copertura, limiti, condizioni d'uso, eventuali vincoli commerciali e attribuzioni da verificare sulle fonti ufficiali nella fase Design prima di definire l'integrazione. Errori e indisponibilità sono coperti da `R1`, `R3` e `R7`.
- `C3` La release corrente mantiene la baseline Android già scelta: Compose, MVI, Koin confinato ad androidApp e API 26/36; versioni dettagliate nel Design. La compatibilità Android e i test della logica condivisa su Android-host/JVM sono obbligatori. Toolchain Apple, browser e prove JS/Native non bloccano Android; prima della riattivazione occorre rivalidarne compatibilità e versioni con una nuova revisione approvata.
- `C4` Disponibilità di rete richiesta per nuove interrogazioni; nessuna garanzia offline nella prima versione. L'indisponibilità di rete segue `R1.AC5` e `R7.AC2`.
- `C5` Nessun endpoint o dataset è già stato verificato durante la stesura dei requisiti. Se la verifica nel Design rivela incompatibilità con variabili o semantica richieste, occorre riaprire i requisiti anziché sostituirle silenziosamente.

## Out Of Scope

- Nuovi sviluppi, migrazioni e certificazione iOS/web nella release Android corrente, compresi engine e bridge specifici, presentation, build/distribuzione, test browser/Native e prove assistive non Android. Il codice esistente resta preservato.
- Parità funzionale o compatibilità runtime iOS/web con le nuove modifiche condivise: sarà verificata nei task futuri, senza bloccare il completamento Android.
- Implementazione del codice durante la fase di inizializzazione delle specifiche.
- Scelta definitiva di framework UI e librerie prima della fase Design.
- Dati meteorologici orari, esclusi dalla prima versione per scelta esplicita dell'utente.

- Previsioni meteorologiche e periodi futuri.
- Account, sincronizzazione remota, geolocalizzazione automatica, preferiti ed esportazione dei dati.
- Garanzie di consultazione offline e persistenza delle ricerche tra avvii.
- Indicatori climatici aggregati, interpolazioni, previsioni statistiche e confronti tra più località nella stessa interrogazione.
- Grafici obbligatori: il confronto giornaliero leggibile è il requisito; eventuali grafici non sostituiscono i valori consultabili e accessibili.

<!-- assumed: prima versione focalizzata su selezione manuale di una località e confronto giornaliero; funzionalità accessorie non richieste restano escluse -->

## Roadmap differita — fuori dal catalogo di accettazione attivo

### Accessibilità web — riferimento storico R8.AC1

Alla futura riattivazione web, prevedere un ordine logico di focus per tutti i controlli di ricerca e confronto. La verifica dovrà coprire selezione della località, date, N, invio e consultazione senza mouse, con focus visibile.

Questo riferimento conserva l'intento del precedente criterio opzionale, ma non è un criterio attivo della release Android, non richiede una prova Android sostitutiva e non dichiara completato il lavoro web. L'ID resta riservato: la riattivazione richiede requisiti, design e task nuovamente approvati, con prove browser e assistive effettive.

## Decisioni confermate

- **Android-first:** solo Android nello scope corrente; iOS e web congelati per task futuri non bloccanti. KMP, Clean Architecture e separazione delle presentation sono mantenuti. Questa scelta sostituisce il precedente obbligo di completare tutti i gate inter-target prima di proseguire con data e UI Android.
- Granularità **giornaliera**: temperature minima, media e massima e condizioni meteorologiche giornaliere. Fonte: scelta esplicita dell'utente, opzione A. Le variabili e la loro disponibilità saranno verificate sulla documentazione ufficiale Open-Meteo nella fase Design.
- **Anno di riferimento esplicito + N anni precedenti**, per N+1 serie complessive. Fonte: scelta esplicita dell'utente, opzione B. Nessuno scorrimento automatico verso gli anni più recenti.

## Assunzioni da verificare in revisione

- Temperature in °C, date inclusive, calendario della località e dati esclusivamente storici.
- Intervalli a cavallo d'anno supportati traslando entrambi gli estremi per anno di calendario.
- Il 29 febbraio assente è non applicabile; dati non pubblicati, mancanti o fuori copertura restano esplicitamente distinti.
- Consultazione giornaliera completa richiesta; grafici, riepiloghi aggregati e persistenza non obbligatori nella prima versione.

