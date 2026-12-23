# Walden Lessons

Review this file before non-trivial work when the current request matches past mistakes, rejections, or validation failures.

## Lessons

<!-- Append entries with: walden lesson log --feature <name> --phase <phase> --trigger "..." --lesson "..." --guardrail "..." -->
### 2026-12-10T16:49:57Z | climate-history | design
- Trigger: Le pagine ufficiali Open-Meteo restituiscono HTTP 403 durante la ricerca tecnica
- Lesson: Un blocco della pagina documentale non dimostra l'indisponibilità dell'API né autorizza a trattare conoscenze pregresse come verifica corrente
- Guardrail: Consultare i sorgenti nel repository ufficiale, citare il percorso e distinguere documentazione, prova API e limiti della verifica

### 2026-12-10T17:14:12Z | climate-history | execute
- Trigger: Generazione lockfile bloccata dalla proprietà legacy NodeJsRootExtension.nodeVersion in Kotlin 2.2.21
- Lesson: Una versione documentariamente compatibile non garantisce che una DSL copiata da esempi precedenti sia ancora valida
- Guardrail: Controllare l'API del plugin risolto e configurare NodeJsEnvSpec prima di generare i lockfile

### 2026-12-10T17:21:59Z | climate-history | execute
- Trigger: Bootstrap: risoluzione di artefatti Android ambigua, repository Node richiesto dal plugin e test del path /var divergente da /private/var
- Lesson: Il bootstrap richiede separare risoluzione del grafo da artefatti e confrontare percorsi canonicalizzati; la sola configurazione Gradle non esercita il setup Node
- Guardrail: Generare lock tramite resolutionResult, consentire il repository ufficiale Node del plugin e canonicalizzare anche i percorsi attesi nei test

### 2026-12-11T10:55:33Z | climate-history | execute
- Trigger: Preflight task 1.2: prova 1.1 fallita per wrapper Gradle locale 9.5.1 invece di 8.13 approvato; Xcode/simulatore iOS e immagine Android API 26 non disponibili
- Lesson: Una catena documentale approvata non garantisce che toolchain e modifiche locali rispettino ancora la baseline eseguibile; non adeguare i test per mascherare la divergenza
- Guardrail: Prima di implementare task dipendenti riverificare le prove precedenti e i runtime obbligatori; su drift locale preservare le modifiche e concordare ripristino baseline o revisione Design

### 2026-12-11T11:01:39Z | climate-history | execute
- Trigger: Riverifica richiesta prima del task 1.2: architecture esegue 19 test, 18 passano e wrapper 9.5.1 fallisce contro baseline 8.13; simctl assente e immagine Android API 26 assente
- Lesson: Il gate resta bloccato anche in presenza della vertical slice locale: codice già scritto non costituisce evidenza di compatibilità né autorizza una modifica della baseline approvata
- Guardrail: Concordare ripristino del wrapper oppure revisione Design e rendere disponibili i runtime obbligatori prima di riprendere 1.2; non indebolire le prove e non sovrascrivere modifiche locali

### 2026-12-11T11:07:46Z | climate-history | design
- Trigger: Richiesta di adottare Gradle 9.5.1 al posto di 8.13; matrice KMP corrente limita Kotlin 2.2.21 a Gradle 8.14
- Lesson: Un aggiornamento del wrapper puo richiedere una migrazione coordinata di plugin e toolchain Apple; non trasferire la compatibilita della baseline precedente alla nuova
- Guardrail: Prima di approvare un cambio Gradle confrontare le matrici KMP e Gradle/AGP e concordare esplicitamente le migrazioni collaterali

### 2026-12-11T11:44:02Z | climate-history | execute
- Trigger: Migrazione 0.1 parziale su richiesta: rinvio iOS; nuove build espongono lock del compilatore precedenti e kotlin-test senza binding JUnit con built-in Kotlin
- Lesson: Il caricamento Gradle e la rigenerazione dei soli classpath applicativi non migrano tutti i lock del compilatore o i binding dei test; un profilo parziale non certifica i target esclusi
- Guardrail: Rigenerare in implementazione i lock esercitando anche i test mirati, dichiarare kotlin-test-junit per Android built-in, rieseguire poi frozen con output nuovi e distinguere sempre le evidenze Apple pendenti

### 2026-12-11T12:09:36Z | climate-history | design
- Trigger: Utente autorizza separazione dei gate Apple dopo rinvio iOS: task 0.1 monolitico impediva di avanzare su Android/web gia verificati
- Lesson: Un gate iniziale indivisibile rende inutilizzabile un rinvio per piattaforma se il piano continua a richiedere tutte le piattaforme per chiudere il primo task
- Guardrail: Modellare gate e prove separati per la sequenza autorizzata, mantenendo Apple pending e obbligatorio per integrazione completa e senza waiver impliciti sulle suite successive

### 2026-12-14T11:31:23Z | climate-history | execute
- Trigger: Utente rende disponibile API 26 e rinvia temporaneamente i browser automatizzati mancanti nel task 1.2
- Lesson: Una prova UI parziale Android può produrre risultati utili senza certificare il task Android/web completo
- Guardrail: Tenere separato il runner parziale, dichiarare piattaforme e API realmente provate e lasciare pending il task finché la matrice approvata non è completa

### 2026-12-14T13:09:03Z | climate-history | design
- Trigger: Utente sceglie di anticipare il dominio Android/web con smoke browser e Apple ancora pending
- Lesson: Un rinvio temporaneo dei runtime deve essere modellato come prove parziali nominative e gate di recupero, non come skip nascosti nei task completi
- Guardrail: Limitare l'anticipo ai task di dominio, preservare fixture comuni e suite complete, riordinare esplicitamente il piano e richiedere tutti i gate prima dei task successivi

### 2026-12-14T13:20:32Z | climate-history | tasks
- Trigger: Piano riordinato validato in draft ma rifiutato in review: 2.4 intercalato dopo il gruppo 1 non rispetta la gerarchia Walden
- Lesson: Gli ID dei sottotask richiedono un padre esplicito coerente e gruppi contigui; la validazione draft non dimostra il superamento del gate in-review
- Guardrail: Modellare recuperi intercalati come nuovi gruppi con ID propri e validare anche in-review; se il vincolo cambia il Design approvato, riconciliare e chiedere nuova approvazione

### 2026-12-14T14:06:13Z | climate-history | execute
- Trigger: Task 2.1: lock JsTest ancora Kotlin 2.2.21; poi test JS con fusi IANA falliti; kotlinStorePackageLock rifiuta l'aggiornamento
- Lesson: Una prova temporanea JVM non esercita il compilatore JS né la disponibilità della banca fusi: kotlinx-datetime JS richiede registrazione esplicita di js-joda timezone; store è un controllo frozen, non un generatore di aggiornamenti
- Guardrail: Esercitare entrambi i runtime, consultare le istruzioni della versione datetime, inizializzare i fusi nell'infrastruttura JS e aggiornare i lock con task generatori espliciti prima di rieseguire prove frozen

### 2026-12-14T14:22:43Z | climate-history | design
- Trigger: Utente richiede Koin e MVI su Android e aggiorna i default della skill KMP
- Lesson: Una preferenza architetturale di piattaforma non deve propagare DI o presentation nel dominio condiviso né modificare silenziosamente le altre UI
- Guardrail: Confinare Koin/Intent/reducer/UI state ad androidApp, correggere tutti i documenti della skill, aggiungere gate Android di migrazione e riconciliare il piano prima di modificare codice

### 2026-12-14T14:36:31Z | climate-history | execute
- Trigger: Task 2.2: sostituzione monthNumber deprecato con Month.number fa fallire la compilazione e le riverifiche
- Lesson: Una proprietà citata dalla deprecazione può essere un'estensione che richiede un import esplicito, non un membro del tipo
- Guardrail: Controllare le API della versione risolta e rieseguire compilazione/test mirati dopo ogni correzione delle deprecazioni, prima di riverificare le evidenze precedenti

### 2026-12-14T15:41:00Z | climate-history | execute
- Trigger: Task 10.1: test di isolamento Koin falliti riusando Module tra container; fixture versioni richiede aggiornamento esplicito per Koin approvato
- Lesson: Koin Module contiene factory singleton riutilizzabili: container isolati richiedono definizioni nuove, non soltanto KoinApplication distinte
- Guardrail: Creare i moduli con funzioni factory, testare override e chiusura tra container concorrenti, preservare assert negativi e aggiungere Koin alla baseline delle versioni approvate

### 2026-12-14T16:07:22Z | climate-history | execute
- Trigger: Task 1.2: npm ci --prefix su directory temporanea fallisce malgrado package e lock copiati; esecuzione dalla directory stessa riesce
- Lesson: Lo staging riproducibile delle dipendenze va eseguito con cwd esplicita: npm --prefix può cambiare la risoluzione della root del lock
- Guardrail: Copiare package e lock in output esterni, eseguire npm ci con cwd su quella directory e testare che le prove non installino browser o riscrivano file nel repository

### 2026-12-21T11:43:19Z | climate-history | requirements
- Trigger: Utente restringe la release ad Android e congela iOS/web: i precedenti rinvii restavano gate obbligatori prima di data e UI
- Lesson: Un cambio di perimetro di release non si risolve rinviando ancora un gate multipiattaforma: requisiti e dipendenze devono distinguere target attivi e roadmap
- Guardrail: Riaprire prima i requisiti, conservare codice ed evidenze storiche e approvare poi design e task con gate Android autonomi e recuperi iOS/web futuri

### 2026-12-21T13:38:57Z | climate-history | tasks
- Trigger: Validazione piano Android-first: Walden richiede copertura attiva di R8.AC1 anche se il requisito web è opzionale e differito
- Lesson: Un criterio opzionale resta nel contratto deterministico e non può essere escluso dal piano con una sola dichiarazione narrativa di scope
- Guardrail: Per target congelati conservare criteri e ID nella roadmap, fuori dal catalogo AC attivo, e validare la copertura prima di aprire la review Tasks; non aggiungere prove fittizie

### 2026-12-22T11:58:35Z | climate-history | execute
- Trigger: Preflight 11.1: walden verify aggiorna 5 prove ma fallisce 10.1 e 1.2; nessun Android API 26/36 in esecuzione (found [])
- Lesson: La disponibilità storica degli emulatori non implica che i dispositivi richiesti siano attualmente avviati; un errore di preflight runtime non è una regressione di codice né un PASS del nuovo percorso Android
- Guardrail: Prima delle riverifiche UI controllare i runtime Android API 26/36 attivi; in loro assenza fermarsi e richiedere il ripristino dell'ambiente senza alterare suite, ledger o checkbox per aggirare il blocco

### 2026-12-22T13:30:35Z | climate-history | execute
- Trigger: Avvio emulatori autorizzato: Small_Phone API 36 resta offline dopo il ripristino dello snapshot, poi avvia correttamente con cold boot
- Lesson: Uno snapshot caricato con successo dal processo emulatore non prova che Android sia raggiungibile o abbia completato il boot
- Guardrail: Attendere adb device e sys.boot_completed=1 e verificare API effettiva; su snapshot bloccato provare cold boot senza wipe dei dati prima delle prove UI

### 2026-12-22T14:26:18Z | climate-history | execute
- Trigger: Task 3.1: architecture-android segnala nove violazioni su parametri val di DTO internal con costruttore multilinea
- Lesson: Il solo bilanciamento delle graffe non distingue una dichiarazione top-level da un parametro di costruttore Kotlin
- Guardrail: Nei controlli di visibilità considerare anche parentesi tonde e quadre; aggiungere fixture per DTO internal multilinea accettati e dichiarazioni pubbliche successive rifiutate, senza formattare il codice per eludere il checker

### 2026-12-22T14:36:44Z | climate-history | execute
- Trigger: Preflight 3.2: cinque prove storiche Android/web falliscono dopo aggiunta commonTest coroutines-test in 3.1; jsTestNpmAggregated risolve coroutines-test e coroutines-test-js 1.10.2 non presenti nel lock JS
- Lesson: Una nuova dipendenza commonTest modifica anche la risoluzione dei target congelati: generare il solo lock Android lascia non eseguibili i gate storici JS che Walden richiede di riverificare
- Guardrail: Prima di aggiungere dipendenze commonTest valutare tutti i lock coinvolti e concordare l'eventuale riallineamento tecnico dei target differiti; non dichiarare sane le prove storiche né aggirare il blocco con skip o modifiche al ledger

### 2026-12-22T15:02:45Z | climate-history | execute
- Trigger: Riparazione autorizzata del piano: metadata Requirements spezzato e checkbox 11.2/11.3/3.1 deselezionate; riallineato lock JS coroutines-test 1.10.2
- Lesson: Una correzione esatta del corpo può recuperare il fingerprint approvato originale senza riapprovare il contratto; i completamenti vanno ripristinati rieseguendo le prove tramite CLI, non modificando checkbox o ledger
- Guardrail: Dopo modifiche accidentali confrontare il contratto originale, validare freshness dopo la riparazione minima, usare task complete per i completamenti da recuperare e verify per tutte le evidenze dopo cambi ai lock

### 2026-12-22T15:31:19Z | climate-history | execute
- Trigger: Task 3.3: dopo il fix di inferenza nullable in un assert, i timeout virtuali precedono le risposte MockEngine su dispatcher reale e falsano anche il conteggio in-flight
- Lesson: Quando si testa una policy con timeout, scheduler e MockEngine devono condividere lo stesso TestCoroutineScheduler; il solo clock fake non rende deterministico l'HTTP simulato
- Guardrail: Configurare esplicitamente il dispatcher MockEngine con StandardTestDispatcher del runTest, mantenere invariati gli assert e provare entrambe le direzioni di pausa geocoding/archivio; specificare il tipo nullable degli assert sui parametri URL

### 2026-12-22T16:47:38Z | climate-history | execute
- Trigger: Task 5.1: il runner query separato compilava ma non risultava registrato nel manifest test generato da AGP
- Lesson: La presenza della classe e di un manifest sorgente non dimostra che un componente Instrumentation sia registrato nell'APK risultante
- Guardrail: Controllare pm list instrumentation dopo l'installazione e usare il runner già configurato con selettori espliciti di suite; mantenere i casi e il protocollo bootstrap preesistenti

### 2026-12-22T16:47:38Z | climate-history | execute
- Trigger: Task 5.1: test selezione anticipava l'aggiornamento delle semantics Compose; su API 36 il controllo finale era fuori viewport
- Lesson: Idle del main looper non implica semantics già aggiornate o controlli visibili; API recenti edge-to-edge richiedono inset espliciti
- Guardrail: Sincronizzare i test con stato e risultati visibili, verificare la selezione effettiva, usare safeDrawing e fallback scroll anche quando il nodo offscreen esiste; entrambe le API restano obbligatorie senza ridurre assert

### 2026-12-22T18:35:14Z | climate-history | execute
- Trigger: Task 5.2: nove test host e cinque flussi UI API 26 passano, ma API 36 mostra dati accessibility obsoleti e la suite completa supera 600 secondi
- Lesson: Una gerarchia UiAutomation in cache può restituire input e nodi superati anche quando lo snapshot applicativo è corretto; un PASS parziale per caso o API non certifica la matrice completa
- Guardrail: Su API 34+ invalidare la cache quando si rileggono i nodi, verificare gli input effettivi e il testo nella scheda corretta; profilare e isolare i casi lenti con output incrementale e stack dei thread, senza aumentare timeout alla cieca né segnare completato il task

### 2026-12-22T18:35:14Z | climate-history | execute
- Trigger: Task 5.2: fake di una vecchia risposta non cancellabile attendeva il completamento della nuova query mentre occupava i due slot condivisi
- Lesson: Un gate di test può creare un deadlock artificiale fra operazioni che condividono uno scheduler limitato
- Guardrail: Usare attese non cancellabili finite negli scenari UI e test a tempo virtuale per l'ordine invertito; non far dipendere il rilascio degli slot dalla conclusione del lavoro in coda

### 2026-12-23T08:16:07Z | climate-history | design
- Trigger: La modifica del selettore date era stata implementata senza allineare il design; richiesta successiva di esplicitare la scelta nativa per tutte le piattaforme
- Lesson: Una modifica del componente UI può introdurre un vincolo progettuale multipiattaforma anche quando la release attiva è solo Android; i controlli nativi non garantiscono le stesse capacità di range su tutti i target
- Guardrail: Allineare il design e riconciliare i task dopo cambi dell'interazione; distinguere implementazione Android da vincoli futuri iOS/web, verificando le API native prima di promettere equivalenza

### 2026-12-23T08:28:57Z | climate-history | design
- Trigger: L'utente chiarisce che i tab devono coprire tutti i dati climatici ritornati dall'API, non soltanto le quattro metriche citate come esempi
- Lesson: Un elenco esemplificativo non autorizza un catalogo chiuso di metriche; rendere dinamici solo i tab non basta se parser e modelli scartano gli altri dati
- Guardrail: Esplicitare insieme delle variabili restituite rispetto a quelle disponibili/richieste; prevedere catalogo aperto e conservazione Data-Domain-UI con fixture di una metrica aggiuntiva

### 2026-12-23T08:54:13Z | climate-history | execute
- Trigger: Dopo cold boot autorizzato di Small_Phone, API 26/36 disponibili ma riverifica 5.1 va in timeout strumentato su API 26 dopo 300 secondi; 10 test host e 3 del runner passano
- Lesson: Il ripristino dei runtime rimuove un prerequisito mancante ma non dimostra che le interazioni UI modificate siano corrette; un timeout non identifica da solo il controllo responsabile
- Guardrail: Isolare il caso UI in stallo e raccogliere evidenze prima di correggere; mantenere task dipendente pending, senza aumentare timeout alla cieca né sostituire la prova UI con test host

### 2026-12-23T09:01:53Z | climate-history | execute
- Trigger: Diagnosi timeout query API 26: stack del thread Instrumentation bloccato in PlatformUi.await → waitForIdleSync durante calendarSelectionAndCancellation; il calendario risponde al tap e aggiorna la data
- Lesson: Una chiamata waitForIdleSync senza limite dentro un polling con deadline può impedire il rispetto della deadline stessa, anche con UI interattiva; il timeout esterno non dimostra un blocco applicativo
- Guardrail: Usare sincronizzazione UI con attese limitate e condizioni osservabili, preservando gli assert di selezione; verificare la gerarchia accessibile del calendario e rieseguire la matrice API 26/36 senza aumentare il timeout globale

### 2026-12-23T09:06:25Z | climate-history | execute
- Trigger: Dopo rimozione dell'attesa UI indefinita, la suite query rileva che i giorni Material sono esposti come date complete localizzate, non come solo numero
- Lesson: Il selettore di un calendario nativo deve usare la semantica accessibile effettiva; il numero del giorno è sia non corrispondente al nodo sia ambiguo fra mesi visibili
- Guardrail: Costruire la data completa nel locale del controllo e timezone UTC, accettare prefissi di stato range, mantenere gli assert delle date confermate e annullate e provare entrambe le API; proteggere il driver contro attese senza limite

### 2026-12-23T10:06:10Z | climate-history | execute
- Trigger: Task 14.3: API 36 non espone un nodo scrollabile discendente dal tag del calendario; selezione cross-year fallisce nel driver. Durante la ricreazione la root accessibility può essere temporaneamente assente. Prove separate API 26/36 passano ma Phone_26 scompare prima del gate completo
- Lesson: La gerarchia e i tempi dei controlli nativi variano fra API; un controllo di polling non deve attivare scroll su root assente o presumere la presenza del nodo scrollabile
- Guardrail: Attendere condizioni osservabili con limite, usare fallback di gesto reale per scroll e sincronizzare la ricreazione della finestra; prima del PASS richiedere protocollo completo e dispositivi API 26/36 presenti nella stessa esecuzione

### 2026-12-23T14:03:51Z | climate-history | execute
- Trigger: Task 14.3: assert di ritorno effettivo del focus falliva benché il controllo fosse focalizzabile; root accessibility temporaneamente assente dopo chiusura del calendario su API 36
- Lesson: Focalizzabilità e focus effettivo non sono equivalenti: in modalità touch un pulsante Compose può rifiutare il focus richiesto; inoltre il driver deve tollerare finestre transitorie senza root
- Guardrail: Dichiarare esplicitamente la politica di focus del controllo di ritorno e verificare isFocused; attendere una root valida prima dei gesti mantenendo deadline e assert invariati, quindi provare entrambe le API

### 2026-12-23T14:33:01Z | climate-history | execute
- Trigger: Task 14.4: spostamento della sentinella nelle informazioni fa fallire la fixture dello smoke che simulava ancora la pagina informativa come home
- Lesson: Un cambio della destinazione iniziale richiede aggiornare sia il driver reale sia la simulazione di navigazione dei test del runner, senza eliminare il controllo della sentinella
- Guardrail: Modellare home e informazioni come due schermate nella fixture, asserire il tap verso le informazioni su entrambe le API e controllare la sentinella solo dopo quel passaggio; provare separatamente MainActivity senza sostituire setContent

### 2026-12-23T16:07:26Z | climate-history | execute
- Trigger: Task 5.2: fixture del confronto leggeva il grafo prima del bootstrap; lo stato selected accessibile era in cache e il test home inviava Back prima di osservare la pagina informativa
- Lesson: Stato MVI, inizializzazione dell'Application, composizione e gerarchia accessibility completano in momenti diversi; un test che controlla solo lo stato può anticipare l'interazione successiva
- Guardrail: Accedere al grafo dopo startActivitySync, aggiornare i nodi prima di leggere selected, attendere la pagina di destinazione prima di Back e verificare sempre il renderer reale con snapshot da MockEngine; non eliminare assert né aumentare timeout

### 2026-12-23T16:16:19Z | climate-history | design
- Trigger: Dopo completamento 5.2 l'utente richiede righe con data e solo valore, heading del dato selezionato e pagine da 10 invece di 5
- Lesson: Una semplificazione delle etichette visive deve preservare il contesto accessibile e l'identificazione della serie di riferimento; cambiare la dimensione di pagina coinvolge sia renderer sia stato e test
- Guardrail: Rivedere il design prima del codice, mantenere metrica/data/riferimento nelle semantics, definire se il riferimento è incluso nelle 10 righe e aggiungere un task incrementale senza alterare i completamenti precedenti

### 2026-12-23T16:25:30Z | climate-history | design
- Trigger: Revisione prima dell'approvazione: pagine da 20 elementi e chevron ai lati di Serie a-b di n al posto dei pulsanti Anni prima/Anni dopo
- Lesson: Il controllo naviga pagine di serie, non cambia l'anno o il giorno selezionato; il conteggio deve includere il riferimento ed essere distinto da N
- Guardrail: Definire capienza, offset, totale N+1, stati ai limiti e nomi accessibili delle icone insieme al layout; sostituire coerentemente gli esempi della proposta precedente prima dell'implementazione

