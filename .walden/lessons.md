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

