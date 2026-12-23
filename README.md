# ClimateData

Applicazione Kotlin Multiplatform per il confronto meteorologico giornaliero di una località con lo stesso periodo negli N anni precedenti (N+1 serie). API Open-Meteo, uso personale/non commerciale.

## Stato

**Confronto Android — task 5.2:** ricerca direttamente in home, calendario nativo unico di intervallo e risultati con lista per anno e una sola metrica alla volta. I tab sono generati dal catalogo di tutte le variabili giornaliere ricevute; default temperatura media. `Confronta` e retry usano gli snapshot shared, con giorno/anni paginati, stati espliciti e attribuzioni. `python3 -B tools/verify.py android-comparison` passa con 11 test host e 5 flussi UI su ciascuna API 26/36, inclusi testo ingrandito, metriche aggiuntive e selezione accessibile. Nessuna API live usata nelle prove. Accettazione finale e verifica umana TalkBack restano nei task 13.1–13.2: questo non è una certificazione di release o multipiattaforma.

Struttura a quattro moduli completata con entry point Android, Web e SwiftUI e una schermata informativa locale. La vertical slice `AppInfoRepository → GetAppInfo → UI` verifica il collegamento tra layer senza dati meteo fittizi, chiamate esterne, database o autenticazione. Geocoding e archivio ERA5 condivisi hanno contratti e test MockEngine; la policy di recupero è provata con mock; l'orchestrazione del confronto è provata con repository fake; bootstrap e ownership Android sono collegati e provati; la UI di ricerca e validazione query è disponibile; rendering del confronto e retry visibile sono implementati e provati su Android.

**Release corrente: solo Android.** iOS e web sono congelati e differiti: sorgenti, configurazioni e fixture KMP sono preservati, senza promessa di compatibilità runtime con i prossimi sviluppi comuni. Le prove Android/web completate restano storia verificabile, non gate della release Android; iOS non è certificato. Ricerca e confronto UI sono disponibili su Android; resta la chiusura dell'accettazione e dell'accessibilità previste dal piano.

```text
shared/       domain e data comuni, senza presentation
androidApp/   app Jetpack Compose, HomeViewModel e composition root locale
webApp/       app Kotlin/JS DOM, stato e rendering locali
iosApp/       progetto Xcode, app SwiftUI, HomeModel e composition root locale
```

Il progetto Apple si trova in `iosApp/ClimateData.xcodeproj`; non è un modulo Gradle. Domain, data e bootstrap hanno package separati in `shared/src/commonMain/kotlin/com/climatedata/`. Le implementazioni data sono `internal`.

Le presentation dipendono dai contratti/casi d'uso Domain; solo i composition root locali creano `AppGraph`, che seleziona il repository Data. Domain non importa Data, bootstrap o infrastruttura. Shared non contiene UI, ViewModel, DOM o stato di presentation; nessuna app dipende da un'altra. Il confine Domain/Data è logico, non imposto da Gradle: lo proteggono controlli statici e review.

La lettura informativa è locale e sincrona; Android la espone in uno UiState immutabile tramite StateFlow MVI, senza loading o retry artificiali. Per una futura sorgente remota implementare il contratto Domain nel package Data e cambiare il wiring in `AppGraph`; caricamento, errori e retry asincroni rimarranno nelle singole presentation.

## Percorso attivo Android (task 11.1)

Il profilo esplicito `-PverificationTargets=android` configura solo Android in shared e non include webApp nell'aggregatore. Vale dalla root e dalle build standalone shared/androidApp, incluse le sostituzioni composite. `all` (default) conserva Android/JS/iOS e `android-web` conserva Android/JS: non usare questi profili storici come prerequisito della release Android.

```sh
python3 -B tools/verify.py architecture-android
```

Il gate esegue controlli di confine, baseline e fixture negative, più test del runner (suite sconosciuta, test mancanti/falliti, report vuoti, zero test e soli skip). Verifica con Gradle reale la configurazione delle tre vie d'ingresso, target/source set/configurazioni effettivi e propagazione del profilo; non esegue build APK/AAR o prove UI. Output/cache di progetto temporanei esterni, lockfile congelati e nessuna installazione di runtime. Richiede Python 3.11+, JDK 17 e SDK Android già disponibili; non richiede Node, browser, Xcode, Kotlin/Native o emulatori. La configurazione può risolvere plugin/dipendenze Gradle nelle cache utente.

Per comandi Android manuali aggiungere sempre il profilo, ad esempio `./gradlew -PverificationTargets=android :androidApp:assembleDebug` dalla root. Nel profilo Android anche gli aggregati build/check/clean/lockDependencies escludono webApp. Questi comandi manuali non sono le prove read-only: il runner imposta output/cache esterni per ogni invocazione.

CI dedicata manuale: `.github/workflows/architecture-android.yml`, su host self-hosted già predisposto; non ancora eseguita in GitHub da questa sessione. La workflow storica `android-web.yml` resta disponibile solo su richiesta manuale, non come gate automatico Android. I file e le altre suite storiche restano preservati con il loro scope originale.

I task 11.2 e 11.3 aggiungono i gate build/avvio e dominio descritti sotto; il solo gate di configurazione non li certifica. La riattivazione iOS/web richiede nuova pianificazione approvata, recupero toolchain e prove runtime; nessuno skip equivale a PASS.

### Build e avvio Android autonomi (task 11.2)

```sh
python3 -B tools/verify.py toolchain-android
python3 -B tools/verify.py integration-smoke-android
```

- `toolchain-android`: build reali standalone shared/androidApp e dalla root composite; asserzioni di profilo Android effettivo in tutte le build coinvolte, versioni risolte Gradle 9.5.1/JDK 17/Kotlin 2.4.21/AGP 9.1.0, AAR/APK non vuoti. Test mirati `AppInfoTest` (3 casi) e `AndroidKoinGraphTest`/`HomeMviTest` (7 casi), con classi attese e nessuno skip; niente browser/Node/Xcode/Native.
- `integration-smoke-android`: grafo Koin e MVI con test mirati, APK e avvio reale Application/Activity/Compose su **entrambe API 26 e 36**. Verifica sentinella dal caso d'uso shared nella gerarchia UI dell'app. API 37 non sostituisce nessuna delle due; runtime assente, boot incompleto, APK o sentinella assenti fanno fallire. L'app viene installata/aggiornata sui due dispositivi e arrestata dopo la prova; non vengono installati SDK, emulatori o browser.
- Entrambe le suite eseguono test negativi del runner; build/test sempre rieseguiti con output/cache/report esterni nuovi e lock frozen. Il test AppInfo non sostituisce le prove dominio dedicate del task 11.3 né l'accettazione finale. Nessuna chiamata Open-Meteo live.

CI manuale `.github/workflows/integration-android.yml` su host self-hosted già predisposto con `ANDROID_HOME`, JDK/SDK e API 26/36 avviate; non ancora eseguita in GitHub da questa sessione. Probe Walden `android-adb` aggiunto; i probe Node/Xcode/Swift sono solo diagnostica storica, non prerequisiti Android. Le suite storiche `android-koin-mvi` e `integration-smoke-android-web` mantengono il proprio contratto e profilo Android/web; nessun PASS corrente certifica i target congelati.

### Fixture comuni su Android-host/JVM (task 11.3)

```sh
python3 -B tools/verify.py domain-validation-android
python3 -B tools/verify.py domain-calendar-android
python3 -B tools/verify.py domain-weather-android
```

Le tre suite eseguono dalla build shared autonoma le **stesse classi commonTest**, senza copie o riduzioni delle fixture:

| Suite | Classe mirata | Casi eseguiti |
| --- | --- | --- |
| domain-validation-android | QueryValidationTest | 17: input invalidi/zero richieste meteo, Clock e fuso, anno stabile |
| domain-calendar-android | ComparisonPlanTest | 15: N+1, bisestili/cross-year, anno stabile, paginazione lazy |
| domain-weather-android | WeatherSemanticsTest | 13: WMO, null/zero/ignoto, media e provenienza ERA5 |

Ogni suite esegue anche 7 test del runner e verifica il profilo `verificationTargets=android` effettivo tramite gli stessi assert Gradle del task 11.1. Report in una directory temporanea nuova, test rieseguiti e lock frozen. Il controllo rifiuta report vecchi/esterni, classi assenti o diverse, zero test, skip, fallimenti, casi duplicati, riduzione dei conteggi originari o nomi critici mancanti. Nessuna API live e nessun prerequisito browser, JS, Native, Xcode o emulatore.

Queste prove certificano **solo Android-host/JVM**, non il rendering UI né la compatibilità JS/Native. Le suite storiche `domain-*-android-web` restano invariate; il recupero dei runtime congelati richiede nuova pianificazione. La CI manuale `.github/workflows/domain-android.yml` usa un host già predisposto con Python/JDK 17/SDK Android, senza installazioni automatiche; non è stata eseguita in GitHub da questa sessione.

### Geocoding condiviso Open-Meteo (task 3.1)

```sh
python3 -B tools/verify.py data-geocoding-android
```

`SearchLocations` e `LocationRepository` espongono un risultato tipizzato: successo con tutte le località nell'ordine del provider (anche elenco vuoto), oppure errore. Input blank fermato prima del repository; un secondo controllo impedisce HTTP blank anche nell'implementazione data internal. `OpenMeteoLocationRepository` riceve un client Ktor dall'esterno senza possederlo: GET HTTPS `/v1/search`, `name` codificato, `count=10`, `language=it`, `format=json`. DTO/mapping internal, nessuna dipendenza HTTP nel domain.

`GeocodingContractTest` in commonTest esegue **13 test** con MockEngine: richiesta esatta e caratteri speciali, omonimi/ordine/contesto/coordinate selezionate, nessun taglio locale dei risultati, blank/zero HTTP, assenza di risultati, campi opzionali e sconosciuti, fusi assenti/non utilizzabili, rete, timeout, HTTP, cancellazione e payload malformati. I risultati con fuso non utilizzabile restano conservati; la validazione della query produce l'errore esplicito senza fallback al fuso del dispositivo. Messaggi e interazioni visibili sono provati separatamente dal gate 5.1, non da questi soli test data.

La suite riusa il runner shared Android-host e i suoi 7 test negativi: report nuovi esterni, classe e casi attesi, zero skip, lock congelati e profilo Android effettivo. Nessuna API live. La dipendenza commonTest `coroutines-test` usa la versione già approvata 1.10.2; lock generato per Android-host, nessun aggiornamento toolchain o certificazione JS/Native. Scheduler e pausa condivisa su 429 sono nel gate 3.3 descritto sotto; wiring/ownership del client applicativo sono nel gate 12.1 descritto sotto. Il gate controlla il comportamento data/domain, non il rendering dei messaggi R1.

### Archivio ERA5 e parsing rigoroso (task 3.2)

```sh
python3 -B tools/verify.py data-archive-android
```

`WeatherRepository.load` restituisce `WeatherLoadResult`: giorni e provenienza oppure errore tipizzato. L'adapter internal `OpenMeteoWeatherRepository` riceve client Ktor e Clock dall'esterno; non li crea né chiude. Richiede esplicitamente ERA5, quattro variabili giornaliere, gradi Celsius, date inclusive e fuso della località. Nessuna media derivata da min/max e nessuna conversione attraverso il fuso del dispositivo.

Il parser controlla tipi numerici reali JSON (non stringhe/booleani), valori finiti, coordinate di griglia, date ISO uniche nella finestra, dimensioni degli array, unità e fuso restituito. Campi aggiuntivi ignorati; array di misure assenti/null producono misure mancanti, non zeri. Codice WMO ignoto distinto da codice assente. Array presenti ma incoerenti o metadata obbligatori assenti fanno fallire l'intera finestra. Liste di date vuote o parziali restano tali: non si inventano giorni né si dichiara qui completo il confronto.

Provenienza: Open-Meteo, ERA5, rianalisi, coordinate richieste e di griglia distinte, fuso e istante da Clock iniettato. `ArchiveContractTest` esegue **15 test MockEngine** su Android-host, inclusi richiesta esatta, zero/null/media, array opzionali, codici ignoti, campi aggiuntivi, date e unità errate, fuso diverso dal dispositivo, valori non finiti, errori HTTP/rete/timeout e cancellazione. Il runner riusato esegue anche i 7 test negativi su report, classi/casi attesi e freschezza; output nuovi esterni e lock frozen. Nessuna API live, dipendenza nuova o attestazione JS/Native/UI.

La firma dello spy di validazione è allineata al risultato completo senza rimuovere i suoi assert. Scheduler, copertura e pause Retry-After sono nel gate 3.3 descritto sotto; bootstrap/engine sono nel gate 12.1 descritto sotto. La CI manuale `domain-android.yml` include ora il gate archivio; non è stata eseguita in GitHub da questa sessione.

### Copertura, finestre e scheduler condiviso (task 3.3)

```sh
python3 -B tools/verify.py data-policy-android
```

- `BuildRetrievalWindows` unisce intervalli sovrapposti/adiacenti per coordinate, fuso e modello ERA5 e produce chunk lazy di **massimo 366 date inclusive**; nessuna matrice N×giorni. Non elimina o modifica i descrittori delle serie del confronto. L'orchestrazione 4.1 usa queste finestre per distribuire i risultati alle serie.
- Gli adapter geocoding e archivio richiedono un `RequestScheduler` iniettato: nel grafo applicativo **la stessa istanza** serve entrambi. Test congiunti verificano massimo **2 richieste in volo**, almeno **1 secondo fra avvii**, timeout di **30 secondi dopo l'attesa in coda**, rilascio degli slot e cancellazione del chiamante non convertita in timeout.
- Un 429 restituisce errore tipizzato senza retry automatico e mette in pausa anche l'altra API; `Retry-After` supporta secondi e HTTP-date IMF-fixdate. Header assente/non interpretabile: pausa minima locale di un secondo. Le attese già in corso vengono rivalutate senza bloccare l'applicazione di una nuova pausa.
- ERA5 pre-1940: zero HTTP per finestre totalmente fuori copertura e risultato `Unavailable`, senza inventare metadati di griglia. Finestre miste: richiesta limitata alla parte coperta e segmenti `OUT_OF_COVERAGE` conservati esplicitamente, anche se la parte coperta fallisce.
- Solo un 400 con JSON `error=true` e range ammesso esplicito riconosciuto consente **un unico** recupero del prefisso: la coda resta `PENDING_PUBLICATION`. Un 400 generico resta errore; niente forecast/Best Match o tagli arbitrari. Null/date assenti nella coda recente (indicativamente cinque giorni) sono marcati come possibile ritardo di pubblicazione, senza garanzia di uscita a una data fissa; null storici restano misure mancanti.

`RetrievalPolicyTest`: **18 test** con tempo virtuale e MockEngine sullo stesso dispatcher di test, più i 7 controlli negativi del runner. Coperti contatori HTTP, duplicati, chiavi diverse, grandi intervalli, entrambe le direzioni di pausa, timeout/cancel, serie pre-1940 conservate, copertura parziale, range recenti, 400 non interpretabili e recupero limitato. Regressioni di geocoding/archivio mantengono tutti i casi/assert precedenti, con lo scheduler iniettato. Nessuna API live, runtime JS/Native o nuova dipendenza; report/output esterni e lock frozen. Il completamento non certifica ancora progressi/parziale visibile, retry utente o wiring Koin: sono nei task successivi.

### Snapshot progressivi e recupero parziale (task 4.1)

```sh
python3 -B tools/verify.py comparison-execution-android
```

`GetWeatherComparison.execute(query, onUpdate)` costruisce il piano N+1, unisce/suddivide le finestre con la policy esistente ed emette `ComparisonSnapshot` progressivi fino al risultato finale. Ogni esecuzione possiede il proprio stato; query e località inviate non dipendono dal draft UI. Due worker per esecuzione, non una coroutine per anno; il limite/spaziatura globali restano nel repository con scheduler applicativo condiviso.

Gli snapshot contengono piano, finestre, risultati/errori, progressi e flag di caricamento. `completedWindows` conta gli esiti conclusi, inclusi errori e indisponibilità: non significa che tutti i dati siano disponibili. Le liste restituite dal repository vengono copiate prima della pubblicazione; nuovi aggiornamenti non mutano gli snapshot precedenti. `day(offset, position)` proietta il risultato sul calendario senza matrice N×giorni, conservando dati, provenienza e motivi di indisponibilità. Stato del giorno `null` significa non ancora caricato (con `isLoading` per il tentativo in corso), distinto da misura mancante o pubblicazione pendente.

`retry(previous, onUpdate)` non accetta un draft: riprende la query originale e solo le finestre fallite/non caricate, conservando i successi e le finestre già classificate come indisponibili. Può riprendere l'ultimo snapshot pubblicato prima di una cancellazione, azzerando i vecchi flag in-flight. Nessun retry automatico. `CancellationException`, timeout del chiamante ed errori del consumer callback si propagano con cancellazione strutturata dei worker; le callback sono serializzate. I timeout/errori restituiti dal repository restano invece esiti tipizzati per finestra.

`ComparisonExecutionTest`: **15 test** con repository fake e scheduler virtuale per progressi, snapshot indipendenti, N+1 anche con errori, parziale, retry originale/selettivo, ripresa dopo cancel, timeout, bisestili/cross-year, deduplicazione, indisponibilità, proprietà delle liste, sessioni isolate, grandi intervalli e callback. Il gate riusa i 7 test negativi del runner; profilo Android-host, output/report esterni nuovi e lock frozen. Regressione calendario verificata senza ridurre assert o fixture. Nessuna API live, engine/bridge JS/Apple o nuova dipendenza. Loading/parziale/retry **visibili** restano da provare nei task UI; wiring e ownership Android sono provati nel gate 12.1 descritto sotto.

### Bootstrap e ownership Android (task 12.1)

```sh
python3 -B tools/verify.py bootstrap-android
```

`AppGraph.create(engine, clock, monotonicMillis)` è il composition root manuale shared: prende in carico engine/client, crea una sola istanza dello scheduler per geocoding e archivio ed espone `SearchLocations`, validazione e `GetWeatherComparison`. Il parametro temporale opzionale serve ai test deterministici; in produzione la spaziatura usa tempo monotono. La costruzione non esegue richieste. Ogni consumer ha un job posseduto dal grafo ma cancellato anche quando il chiamante viene cancellato; fermare un ViewModel non chiude il client e non cancella un altro consumer.

`close()` è idempotente e atomico: cancella i job del grafo e chiude client/engine una volta sola. Dopo la chiusura le richieste sono rifiutate tramite cancellazione, non mascherate da errore di rete. `AppGraph()` senza argomenti conserva il solo caso informativo per i target congelati e non inventa un engine di fallback. `AndroidAppGraph.create()` in androidMain costruisce l'engine **OkHttp reale**; redirect e retry di connessione impliciti sono disabilitati. Manifest con permesso Internet e traffico cleartext disabilitato.

Il modulo Koin Android costruisce il grafo application-scoped con factory sostituibile nei test e `onClose`; i ViewModel ricevono i casi d'uso tramite costruttore. Koin non entra in shared. La schermata informativa e il suo MVI restano invariati: nessuna ricerca HTTP viene avviata all'apertura.

Il gate esegue **6 BootstrapTest shared**, **2 AndroidBootstrapTest host** e **3 casi strumentati per ciascuna API 26/36**: factory OkHttp sul runtime reale senza rete, grafi isolati e cancellazione tramite ViewModelStore sul main thread senza interrompere l'altro consumer. La strumentazione usa `android.app.Instrumentation` del sistema, con casi nominativi e conteggio/esito controllati dal runner: zero casi, duplicati, skip o errore non diventano PASS. Usa MockEngine 3.3.1 anche nei test Android (lock generati esplicitamente, poi frozen), senza nuove versioni o framework di test aggiuntivi. Il runner include 4 test negativi dedicati oltre ai 7 controlli dei report condivisi; APK/report/cache di progetto esterni nuovi. Nessuna API live né bridge Apple/JS.

CI manuale dedicata `bootstrap-android.yml` su host già predisposto con JDK 17/SDK e dispositivi API 26/36 avviati, senza installazioni automatiche di runtime. La prova installa gli APK app/test e arresta le due applicazioni dopo ciascuna esecuzione. CI non eseguita in GitHub da questa sessione. Il gate UI ricerca/query 5.1 è descritto sotto; il confronto resta nel successivo 5.2.

### Ricerca e modulo query Compose/MVI (task 5.1)

```sh
python3 -B tools/verify.py android-query
```

La schermata iniziale mostra direttamente il modulo di ricerca: nessun pulsante intermedio è necessario per accedervi. **Informazioni tecniche** apre la destinazione secondaria con la descrizione storica della vertical slice e la sentinella shared; **Torna alla ricerca** o Back ripristinano la home. Nessun HTTP viene avviato all'apertura.

`ClimateViewModel` riceve `SearchLocations` e `ValidateComparisonQuery` tramite costruttore/Koin. Intent utente e messaggi interni sono distinti; reducer puro, UiState immutabile e StateFlow read-only osservato con `collectAsStateWithLifecycle`. Job di ricerca nel viewModelScope, cancellazione e requestId invalidato anche all'editing: completamenti obsoleti non possono sostituire i risultati attuali. Nessun repository, validatore di dominio o service locator nella presentation; l'adapter del calendario converte soltanto i giorni UTC del picker in date ISO.

Il form espone ricerca e selezione esplicita fra tutti i risultati, etichette con regione/paese disponibili, un unico calendario Android Material 3 `DateRangePicker` per inizio/fine e N etichettato come anni precedenti escluso il riferimento. Il calendario si apre a schermo intero: **Conferma** applica entrambe le date con un unico intent MVI, **Annulla** o Back non modificano il draft. La conferma è abilitata solo per un intervallo completo; il riepilogo usa date localizzate, mentre il dominio continua a ricevere date ISO senza conversioni nel fuso del dispositivo. iOS e Web restano invariati.

Verifica della modifica al calendario: build standalone Android `assembleDebug`, `assembleDebugAndroidTest` e 31 test host passati (inclusi 2 nuovi test per conversione UTC, bisestili/cambio ora e aggiornamento atomico del range). Le fixture di validazione/confronto strumentate ora impostano le date via intent; la suite query verifica selezione dei giorni, conferma e annullamento nel calendario. Nella prima verifica erano disponibili solo compilazione e test host. Dopo il ripristino degli emulatori, `android-query` ha superato i quattro flussi UI su entrambe le API 26/36, inclusi selezione dei giorni, conferma e annullamento. Il driver usa un'attesa di assestamento limitata e polling su condizioni osservabili, non `waitForIdleSync` senza limite; il calendario viene interrogato per data completa localizzata, non per il solo numero del giorno. Questo PASS mirato non completa i task 14.1–14.5 né sostituisce tutte le prove aggiuntive e assistive pianificate.

Il form conserva le seguenti caratteristiche. Stato loading, nessun risultato ed errore rete sono distinti; gli errori condivisi sono associati ai campi, compresi fusi assenti/non supportati. Safe drawing insets e scroll mantengono utilizzabili i controlli su API 26/36; tag semantici stabili non sostituiscono le etichette accessibili.

**Nota storica 5.1:** il precedente pulsante **Verifica parametri** si limitava alla validazione. Dal task 5.2 il pulsante **Confronta** carica e visualizza lo storico, mantenendo la query inviata separata dal draft. Gli input invalidi non avviano HTTP meteo: il test host lo verifica anche con i casi d'uso shared reali e MockEngine. Datetime 0.7.1, già nella baseline, è dichiarato anche nel compile classpath Android per visualizzare le date validate; nessuna versione aggiornata, lock generati in implementazione e poi frozen.

Il gate esegue **10 AndroidQueryFlowTest host**, **4 test del runner** e **4 flussi UI per ciascuna API 26/36**: omonimi/selezione/parametri validi, messaggi blank/vuoto/rete, invalidi e fusi, risposta obsoleta. La UI della suite query è Compose reale montata in MainActivity, alimentata da un grafo Koin fake isolato e controllata tramite azioni accessibility di piattaforma, non sole chiamate agli Intent. Sono verificati inserimento testo, click, messaggi visibili e stato risultante. Nessun hook di test in production né override del Koin globale.

La strumentazione riusa il runner bootstrap registrato, selezionando `-e suite query`; il protocollo bootstrap senza argomenti resta invariato. Il runner controlla anche registrazione del componente, classi/casi/conteggi, entrambe le API, report freschi e APK non vuoti. Output/cache/report nuovi esterni, nessuna API live o certificazione assistiva umana. CI manuale `android-query.yml` su host già predisposto; non ancora eseguita in GitHub da questa sessione.

### Catalogo aperto di metriche giornaliere — dominio (task 14.1)

```bash
python3 -B tools/verify.py domain-metrics-android
```

`DailyMetricDescriptor` identifica una variabile tramite ID stabile, identificativo sorgente, unità opzionale e tipo; l'insieme degli ID è aperto, non un enum delle quattro metriche iniziali. `DailyMetricValue` preserva numeri finiti, testo, codici, date/ore locali e gli stati distinti `Missing`/`Uninterpretable`. `DailyMetrics` copia difensivamente le collezioni, rifiuta ID duplicati e offre uguaglianza per valore.

`DailyWeather` conserva costruttore e campi min/media/max/WMO esistenti, con `additionalMetrics` opzionale. La proprietà `metrics` espone i quattro valori noti derivandoli dai campi canonici più le variabili aggiuntive, senza duplicare l'origine dei valori. Gli ID noti non possono essere ridefiniti negli extra; `copy` mantiene gli extra e aggiorna coerentemente le metriche note. Zero non equivale a dato mancante, WMO ignoto non equivale a WMO assente, nessuna media viene inferita.

Prova Android-host/JVM con output nuovi esterni e lock frozen: **7 DailyMetricModelTest** e **13 WeatherSemanticsTest**, più test del runner contro report mancanti, vecchi, incompleti o saltati. Nessuna dipendenza aggiunta o verifica UI/JS/Native. 14.1 non implementa parser, propagazione negli snapshot o tab: il recupero dei dati è coperto separatamente da 14.2 sotto, mentre i tab restano nei task UI successivi.

### Metriche aggiuntive dall'API agli snapshot (task 14.2)

```bash
python3 -B tools/verify.py data-metrics-android
```

Il parser preserva le serie aggiuntive in `daily` e le unità in `daily_units`, escludendo asse `time` e metadati scalari. La richiesta ERA5 resta invariata: questo non richiede tutte le variabili disponibili nel provider. Array aggiuntivi malformati e numeri non finiti producono `MALFORMED_RESPONSE`; valori non interpretabili conservano invece uno stato esplicito, senza misure inventate. La precedente fixture che ignorava un array giornaliero sconosciuto vuoto ora verifica una serie aggiuntiva valida e il rifiuto della lunghezza errata: il nuovo catalogo non può scartare silenziosamente questi array.

Gli snapshot conservano descrittori e valori fino a `snapshot.day`, anche per metriche comparse tardi, presenti solo in alcuni anni, con soli null o senza giorni ricevuti. Quando non ci sono valori utili, il tipo resta `UNSPECIFIED` anziché essere inventato; metadati mancanti possono essere precisati da un'altra finestra. Unità/tipi noti incompatibili producono un errore della finestra in conflitto, senza sostituire i dati già validi. Retry e copie difensive preservano catalogo e snapshot precedenti; disponibilità e incompletezza considerano anche le metriche aggiuntive.

Verifica Android-host/JVM: **5 DailyMetricArchiveTest + 5 DailyMetricSnapshotTest**, inclusa la catena MockEngine → repository → snapshot/day, e regressione **15 ArchiveContractTest + 15 ComparisonExecutionTest**. Provati anche `domain-metrics-android` e `architecture-android`; output esterni, lock frozen, nessuna nuova dipendenza, API live o certificazione UI/JS/Native. Home, calendario e tab richiedono i task 14.3–14.5 e 5.2.

### Calendario nativo — task 14.3

```bash
python3 -B tools/verify.py android-date-range
```

Il `DateRangePicker` usa esplicitamente gli anni **1–9999**, anziché il range Material predefinito 1900–2100. L'adapter rifiuta anni fuori dal calendario di dominio; chiusura/conferma restituiscono il focus al controllo di apertura senza catturarlo al primo rendering. I componenti e la selezione provvisoria usano stato salvabile durante la ricreazione dell'Activity.

La suite dedicata comprende **6 test host**, **3 test del runner** e **4 casi strumentati per API**: conferma/annullamento/Back/riapertura, singolo giorno bisestile e cambio anno, draft vuoto/rotazione/testo ingrandito, selezione negli anni 0001/2101/9999. Le azioni sul calendario non devono chiamare ricerca o meteo. Le fixture sono isolate e la rotazione usa una vera ricreazione dell'Activity, senza hook nel codice production. I giorni sono individuati tramite data completa localizzata; il driver attende aggiornamenti accessibili e usa un gesto di scroll quando il toolkit non espone un nodo scrollabile.

**Verifica completa:** `android-date-range` passato con 6 test host, 3 test del runner e tutti i quattro casi UI su ciascuna API 26/36 nella stessa invocazione. Verificato il ritorno effettivo del focus (`isFocused`), non solo la focalizzabilità del controllo: il pulsante permette esplicitamente il focus anche in modalità touch. Il driver gestisce la temporanea assenza della root accessibility durante chiusura del dialogo e ricreazione, senza scorrere una finestra inesistente. Nessun timeout globale aumentato e nessuna attestazione umana TalkBack (prevista da 13.2).

### Ricerca direttamente in home e informazioni secondarie (task 14.4)

```bash
python3 -B tools/verify.py android-home
```

`MainActivity` apre `ClimateScreen` come destinazione iniziale. Il flag locale `infoVisible` è salvabile durante la ricreazione; Back è intercettato solo nella pagina informativa e dalla home mantiene il comportamento di sistema. `ClimateViewModel` appartiene all'Activity: aprire/chiudere le informazioni non ricrea lo stato, non cancella la query inviata e non rilancia le richieste. Nessuna nuova libreria di navigazione o persistenza.

La suite verifica la vera `MainActivity`, senza sostituire il suo contenuto o iniettarvi UiState. Solo per questa suite il runner inizializza il grafo Koin con MockEngine al posto del bootstrap production, prima dell'avvio delle Activity e senza sovrascrivere binding già attivi; le altre suite continuano a usare il loro bootstrap originario. Le prove controllano zero HTTP all'avvio, validazione, selezione località, calendario nativo, invio, draft distinto dai risultati, andata/ritorno dalle informazioni, Back e rotazione con ViewModel/stato e contatori preservati.

Passano **3 test host HomeMviTest**, **4 test del runner** e **3 casi UI per ciascuna API 26/36**. Lo smoke precedente ora verifica la home, apre esplicitamente le informazioni e controlla la stessa sentinella, senza eliminarne l'asserzione. Workflow manuale `android-home.yml` per host predisposto; non eseguito su GitHub in questa sessione. Lo stato del catalogo/metrica è coperto separatamente da 14.5 sotto; rendering dei tab e relativi assert UI restano nel successivo 5.2.

### Catalogo dinamico e selezione della metrica nello stato MVI (task 14.5)

```bash
python3 -B tools/verify.py android-metric-state
```

`ClimateUiState` conserva `metricCatalog` e `selectedMetricId`; `ClimateIntent.SelectMetric(id)` aggiorna soltanto lo stato tramite un messaggio del reducer. Nessun enum chiuso di quattro metriche: il catalogo unisce gli ID ricevuti da tutta la query e conserva quelli scoperti anche su aggiornamenti parziali, indipendentemente da giorno o pagina visibile. Le metriche richieste ma assenti rimangono nel catalogo. Ordine: media, massima, minima, meteo, poi variabili aggiuntive per ID; descrittori duplicati sono riconciliati senza inventare metadati.

La temperatura media è il default iniziale e dopo una nuova query valida; un invio invalido conserva catalogo, selezione e risultati precedenti. Cambio giorno/pagina, snapshot progressivi e retry preservano la metrica. Il cambio metrica non ricostruisce il piano, non modifica query/posizione/pagina e non chiama repository o HTTP. Gli ID non presenti sono ignorati, le nuove query azzerano il catalogo precedente e le risposte obsolete non possono contaminarlo.

La suite esegue **8 AndroidMetricStateTest**, **11 AndroidComparisonFlowTest** e **10 AndroidQueryFlowTest**, più **3 test del runner**, in build standalone Android con output esterni, lock frozen e report freschi. Nessun emulatore richiesto e nessuna attestazione UI/JS/Native. I test verificano anche metriche di un altro anno con soli null, scoperta tardiva, metadati raffinati, input list copiati e contatori fake invariati al cambio metrica. Il renderer dei tab è descritto nel task 5.2 sotto.

### Confronto in home con tab dinamici e lista annuale (task 5.2)

```bash
python3 -B tools/verify.py android-comparison
```

Sopra la lista annuale si trovano selettore del giorno e tab Material scorrevoli. Ordine: temperatura media (default), massima, minima, meteo, poi tutte le metriche aggiuntive ricevute. Ogni riga mostra anno/riferimento e data a sinistra, il solo dato selezionato con unità o motivo di indisponibilità a fianco. I tab aggiornano la lista localmente senza HTTP; pagina, giorno, selezione e query inviata restano coerenti. I dati sono giornalieri, non aggregati sul periodo.

Il renderer gestisce numeri, testo, codici e date/ore locali; per variabili non note usa l'identificativo sorgente. Unità assente, dato non interpretabile, misura mancante, giorno non applicabile, fuori copertura, pubblicazione pendente ed errore restano espliciti. WMO ignoto è distinto da WMO assente. Provenienza, coordinate e griglia, attribuzioni con link e informativa sono disponibili indipendentemente dal tab, senza sovraccaricare le righe con tutte le misure.

La suite esegue **11 test host**, **3 test del runner**, **5 flussi UI su API 26 e 36**. I flussi avviano la vera MainActivity, senza sostituire setContent, e usano il grafo MockEngine di test inizializzato dal runner. Una risposta estesa include `daily_extra` e `daily_null`: sono provati più di quattro tab, valori solo in alcuni anni, soli null, arrivo dopo caricamento, assenza delle metriche non selezionate nelle righe, contatori HTTP invariati, stato selected accessibile, scala font effettiva 1.6, retry, race e rotazione in-flight, ritorno dalle informazioni e attribuzioni. Il driver aggiorna il nodo accessibility prima di leggere lo stato selected, anche su API 26. Il font scale viene ripristinato dopo la prova.

Workflow manuale `android-comparison.yml` per host predisposto con JDK 17/SDK e API 26/36; non eseguito su GitHub in questa sessione. Le prove automatiche non sostituiscono il verbale umano TalkBack di 13.2 né l'accettazione esaustiva delle 21 serie × 30 date di 13.1.

### Icone launcher Android

Le risorse Android fornite nel pacchetto IconKitchen sono in `androidApp/src/main/res/mipmap-*`: icone raster nelle cinque densità mdpi–xxxhdpi, layer foreground/background e monocromatico. Il manifest usa `@mipmap/ic_launcher` sia per `icon` sia per `roundIcon`. Android API 26+ seleziona l'adaptive icon con due layer; API 33+ include anche il layer monocromatico per le icone a tema dei launcher compatibili. Il simbolo non è ridisegnato e i file iOS/web del pacchetto non sono integrati nella release Android.

Test mirati: `PYTHONPATH=tools python3 -B -m unittest discover -s tools/tests -p test_android_launcher_icons.py -v` verifica riferimenti manifest, densità/dimensioni PNG e separazione delle versioni adaptive. Verificata anche la build `assembleDebug` standalone e il riferimento all'icona nell'APK con aapt2; nessuna verifica visiva del launcher eseguita.

## Build indipendenti (Gradle Composite Build)

`shared/`, `androidApp/` e `webApp/` hanno ciascuno `settings.gradle.kts`, `gradle.properties`, plugin e lockfile propri. La root è soltanto un aggregatore con `includeBuild`, non il progetto padre dei tre moduli.

Android e Web dichiarano `com.climatedata:shared:0.1.0`: `includeBuild("../shared")` sostituisce automaticamente la dipendenza con i sorgenti locali. Non servono `publishToMavenLocal`, repository remoti o build manuali preliminari di shared. La build di un'app compila solo le varianti di shared richieste, non l'altra app. La build standalone di shared non include nessuna app.

**Indipendenza di build nel monorepo, non repository autosufficienti:** il wrapper autentico e il catalogo versioni/policy in `gradle/` rimangono centralizzati; Android e Web richiedono la directory sorella shared. Non basta copiare una singola cartella fuori dal repository. Ogni build importa esplicitamente le policy da `gradle/module-conventions.gradle.kts`; `gradle.properties` è replicato perché Gradle non lo eredita tra build indipendenti.

Impostare `ANDROID_HOME` al proprio SDK: il `local.properties` della root non viene ereditato dalle build autonome. In alternativa configurare un `local.properties` ignorato da Git in ciascuna build che usa Android.

Dalla root, questi comandi eseguono ciascuna build dalla sua directory:

```sh
(cd shared && ../gradlew testAndroidHostTest jsBrowserTest)
(cd androidApp && ../gradlew assembleDebug testDebugUnitTest)
(cd webApp && ../gradlew jsBrowserDistribution jsBrowserTest)
```

Su Windows usare `..\\gradlew.bat` da ciascuna directory. Si può aprire direttamente `androidApp/`, `shared/` o `webApp/` nell'IDE come progetto Gradle autonomo.

Dalla root restano disponibili i percorsi `:androidApp:assembleDebug`, `:webApp:jsBrowserDistribution`, `:shared:testAndroidHostTest`, ecc. `./gradlew build` aggrega APK Debug, distribuzione Web e verifiche definite da `check`; non esegue build iOS. `./gradlew clean` pulisce le tre build. La build generica `build` di shared può coinvolgere target Apple: preferire i task specifici compatibili con l'host.

## Toolchain

- JDK 17, Gradle wrapper 9.5.1 con checksum ufficiale della distribuzione.
- Kotlin 2.4.21, AGP 9.1.0, Android SDK/Build Tools 36/36.0.0; minSdk 26.
- Compose BOM 2025.10.01, Activity 1.11.0, Lifecycle ViewModel 2.9.4 (già presente nel grafo precedente).
- Xcode 26.4 per build e test Apple, deployment minimo iOS 16 (verifiche Apple attualmente rinviate).
- Node 22.14.0 gestito dal plugin Kotlin; npm con lockfile versionato.
- Python 3.11+ senza dipendenze aggiuntive per le verifiche di struttura.

Versioni in `gradle/libs.versions.toml`. Lockfile Gradle nei singoli moduli; lockfile npm separati in `shared/kotlin-js-store/package-lock.json` e `webApp/kotlin-js-store/package-lock.json`. Quelli della precedente build unica in root sono stati sostituiti dai nuovi lockfile generati dal tooling. I lockfile sono stati generati dal tooling, non ricostruiti a mano. La risoluzione dei grafi non dimostra l'avvio dei tre target. Nel locking viene ignorato il solo componente di compatibilità `kotlin-stdlib-common`, la cui presenza differisce tra risoluzione metadata e artefatti Android; la versione segue la stdlib 2.4.21 fissata e bloccata. I lockfile sono stati rigenerati e le build finali sono passate senza `--write-locks`.

## Verifica architetturale

```sh
python3 -B tools/verify.py architecture
```

La suite esegue test reali sui confini di sorgente/build e sui lockfile, fixture negative e test del runner (zero test, soli skip, errore, successo e suite non implementate). Non richiede emulatori, Xcode o accesso alle API. I controlli di sorgente sono conservativi, non sostituiscono il compilatore Kotlin.

Le suite nominali dei task successivi restano non implementate nel runner Walden. I nuovi test di questa vertical slice si eseguono direttamente con Gradle, come sotto indicato. `tools/verify.py` espone helper per output Gradle esterni e lettura dei report JUnit; i report devono provenire da una directory nuova per ogni invocazione. Nessuna prova aggiorna fixture o lockfile.

## Configurazione Gradle con output esterni

Impostare `ANDROID_HOME` al proprio SDK, senza inserire percorsi personali nel repository. Esempio di sola configurazione:

```sh
out="$(mktemp -d)"
./gradlew --project-cache-dir "$out/cache" \
  -PverificationOutputRoot="$out/build" help
```

Il runner usa lo stesso meccanismo e `--rerun-tasks`. Il percorso di output viene canonicalizzato e rifiutato se interno al repository. I download dei tool e la cache globale Gradle rimangono nella home dell'utente.

Rigenerazione **esplicita** dei lockfile (modifica file versionati, non è una prova read-only):

```sh
out="$(mktemp -d)"
./gradlew --project-cache-dir "$out/cache" \
  -PverificationOutputRoot="$out/build" \
  lockDependencies --write-locks
(cd shared && ../gradlew kotlinNpmInstall kotlinStorePackageLock)
(cd webApp && ../gradlew kotlinNpmInstall kotlinStorePackageLock)
```

Il task `lockDependencies` risolve i grafi compile/runtime e metadata disponibili, non forza trasformazioni degli artefatti Android. La risoluzione dei target Apple non sostituisce una build con Xcode. Prima di introdurre nuove prove Gradle/npm, mantenere i lockfile congelati e controllare che le prove non modifichino il checkout.

Il tooling JS fissato può emettere warning su dipendenze transitive deprecate; non sono stati applicati aggiornamenti automatici o override fuori dal Design approvato. Non è stato eseguito un audit di sicurezza completo.

## Build e avvio delle app

Prerequisiti locali: JDK 17 e Android SDK 36; Chrome installato per i test browser (nessun download automatico del browser). I seguenti comandi usano gli output Gradle standard; per output esterni aggiungere le opzioni della sezione precedente.

```sh
./gradlew :androidApp:assembleDebug :androidApp:testDebugUnitTest :shared:testDebugUnitTest
./gradlew :shared:jsBrowserTest :webApp:jsBrowserTest
./gradlew :webApp:jsBrowserDistribution
```

Per Android aprire `androidApp/` in Android Studio ed eseguire l'app, oppure usare `./gradlew :androidApp:installDebug` con un dispositivo/emulatore già avviato (installazione non eseguita qui). Il launcher è `com.climatedata.android.MainActivity`. Il permesso Internet non è necessario per questa schermata e andrà aggiunto quando verrà attivata la rete.

Per Web `jsBrowserDistribution` raccoglie HTML e bundle in `webApp/build/dist/js/productionExecutable/`. Per lo sviluppo usare `./gradlew :webApp:jsBrowserDevelopmentRun` e interrompere il server al termine. Il Web usa direttamente la variante JS di shared, non un bridge npm/TypeScript. Rendering tramite `textContent`, senza interpretare markup esterno.

### iOS — integrazione predisposta, non verificata

Aprire `iosApp/ClimateData.xcodeproj`, scheme condiviso `ClimateData`. Il target include i tre sorgenti Swift e una fase pre-compilazione che entra in `shared/` ed esegue `../gradlew embedAndSignAppleFrameworkForXcode`, senza passare dall'aggregatore o configurare le app Android/Web. Il framework statico `ClimateShared` viene cercato in `shared/build/xcode-frameworks/$(CONFIGURATION)/$(SDK_NAME)`. Script sandboxing disabilitato per l'integrazione diretta; nessun CocoaPods o SPM.

Interop Objective-C tradizionale, sincrona: `AppGraph` espone `GetAppInfo.execute()` e il modello Domain; `HomeModel` Swift converte il risultato in stato immutabile sul main actor. Nessun bridge suspend/Flow né cancellazione implicita. Nomi e mapping Swift devono ancora essere verificati contro l'header effettivo.

Su un host con Xcode completo selezionato e JDK 17 accessibile al processo Xcode:

```sh
xcodebuild -list -project iosApp/ClimateData.xcodeproj
xcodebuild -project iosApp/ClimateData.xcodeproj -scheme ClimateData \
  -configuration Debug -destination 'generic/platform=iOS Simulator' \
  -derivedDataPath build/ios CODE_SIGNING_ALLOWED=NO build
```

Questi comandi iOS **non sono stati eseguiti**: `xcodebuild -version` rileva soltanto i Command Line Tools. Firma e provisioning per dispositivo restano locali. Non è stato aggiunto né verificato un target XCTest.

### Evidenze storiche, precedenti alla migrazione 0.1

I risultati seguenti descrivono la baseline precedente, non certificano la matrice Kotlin 2.4.21/AGP 9.1.0.

- `python3 -B tools/verify.py architecture`: **19 test passati**.
- `:androidApp:assembleDebug`: APK generato; `:androidApp:testDebugUnitTest`: **1 test passato** del ViewModel.
- `:shared:testDebugUnitTest`: **3 test passati** su caso d'uso, repository e wiring.
- `:shared:jsBrowserTest`: gli stessi **3 test passati** in Chrome headless.
- `:webApp:jsBrowserTest`: **2 test passati**, mapping dello stato e rendering DOM sicuro/idempotente.
- `:webApp:jsBrowserProductionWebpack` e `:webApp:jsBrowserDistribution`: bundle e distribuzione HTML prodotti con dipendenza shared risolta.
- `plutil -lint iosApp/ClimateData.xcodeproj/project.pbxproj`: struttura plist valida, non prova di compilazione Swift.

Le tre build standalone sono state eseguite separatamente dalle rispettive directory, poi ripetute con `--rerun-tasks`, lockfile congelati e output/cache esterni. Verificate anche dalla root sia `./gradlew build` sia l'invocazione di `:androidApp:assembleDebug :webApp:jsBrowserDistribution :shared:testDebugUnitTest`. I report registrano 9 esecuzioni di test Gradle, nessun errore/fallimento/skip. Non eseguiti: avvio su emulatore Android, test UI strumentali Android, build/test iOS, verifiche Safari/Firefox o smoke test dell'intero prodotto. I warning transitori npm e di risoluzione Gradle non sono stati soppressi.

## Migrazione 0.1 — gate Android/web

La migrazione usa `com.android.kotlin.multiplatform.library` in shared con `kotlin { android { ... } }` e test `androidHostTest`; Android usa Kotlin integrato di AGP e `kotlin-test-junit` esplicito. Le build restano autonome. Le librerie applicative non sono state aggiornate.

Su richiesta dell'utente le prove Apple sono rinviate. Il profilo **esplicito** `-PverificationTargets=android-web` configura solo Android e JS in shared, anche quando incluso dalle app; la configurazione predefinita `all` mantiene entrambi i target Apple. Non usare il profilo parziale per dichiarare supporto iOS verificato.

```bash
JAVA_HOME=$(/usr/libexec/java_home -v 17) \
CHROME_BIN='/Applications/Google Chrome.app/Contents/MacOS/Google Chrome' \
python3 -B tools/verify.py toolchain-android-web
```

La suite usa directory temporanee nuove fuori dal repository, riesegue build e test dalle tre directory autonome senza `--write-locks`, verifica i report JUnit e la presenza di AAR, APK e bundle JS. Ogni build esegue `verifyToolchain`, che controlla Gradle 9.5.1, runtime JDK 17, origine del plugin Kotlin 2.4.21 effettivamente caricato e versione AGP 9.1.0 risolta nei moduli Android. Su macOS, se la shell usa un altro JDK, il runner seleziona un JDK 17 già installato tramite `java_home` per i soli processi di verifica, senza installazioni o modifiche globali. Individua anche Chrome locale quando `CHROME_BIN` non è specificato. Sugli altri host impostare JAVA_HOME a JDK 17; nessun fallback a una versione diversa.

Esito sulla nuova matrice: **27 test Python, 3 test shared host, 1 test ViewModel Android e 2 test web Chrome headless superati**, con AAR/APK/distribuzione web prodotti. Questa suite è la prova Android/web del task 0.1 secondo il piano rivisto, non una certificazione Apple. Test UI su emulatori e Firefox/WebKit appartengono a 1.2; compilazione/test Apple appartengono a 1.3. I lock delle configurazioni Native/non esercitate conservano ancora righe della baseline precedente: non sono certificati da 0.1 e vanno riallineati nel relativo gate prima di usarli.

La CI storica e manuale `.github/workflows/android-web.yml` configura JDK 17 e gli SDK Android richiesti ed esegue architecture più toolchain-android-web; non è un gate della release Android corrente, non dichiara successo sui target Apple e non è stata eseguita da questa sessione locale. Il probe Walden `verification-java` registra il JDK scelto dal runner, mentre `java` conserva la versione della shell per rendere visibili eventuali differenze.

## Task 1.2 — evidenza storica dello smoke Android parziale

Prima dell'autorizzazione a installare i runtime browser, le relative prove erano state rinviate, non eliminate dal contratto. Il runner Android seguente rimane una prova parziale autonoma: non sostituisce il gate completo Android/web ora implementato.

```sh
ANDROID_HOME=/percorso/al/sdk python3 -B tools/android_smoke.py \
  --serial emulator-5556 --serial emulator-5558
```

Usare i seriali effettivi mostrati da `adb devices`: il runner richiede dispositivi già avviati con API 26 o 36, rifiuta altre versioni e non scarica runtime. Compila `androidApp` e la variante Android di shared dalla build autonoma, con JDK 17, lockfile congelati e output/cache temporanei esterni. Installa l'APK, riavvia l'Activity e verifica tramite la gerarchia UI Android (`uiautomator`) nome e descrizione prodotti dalla vertical slice condivisa. Le aspettative sono indipendenti dai valori letti dal codice di produzione. Non usa i soli test dello stato come prova dell'avvio; testo assente, app diversa, installazione/avvio falliti fanno fallire la prova. Al termine arresta l'app; l'APK rimane installato sui dispositivi selezionati.

**Verificato localmente:** build e avvio reali, con sentinella UI, su `Phone_26` API 26 e `Small_Phone` API 36. L'AVD API 36 è stato avviato temporaneamente e arrestato dopo il test. Nessuna modifica alla logica applicativa era necessaria: gli entry point esistenti consumano già `GetAppInfo`. I test Python del runner coprono sentinella errata/assente, testo appartenente a un'altra app, XML non valido/pericoloso, SDK mancante e API non ammessa.

Lo smoke del bundle web sui tre engine e il gate complessivo sono descritti sotto. Apple resta nel task 1.3. Nessuna evidenza Walden di completamento 1.2 può essere registrata per il solo comando Android parziale.

## Task 1.2 — integrazione Android/web completa

```sh
# Richiede SDK in ANDROID_HOME, API 26/36 entrambe avviate e browser già installati.
python3 -B tools/verify.py integration-smoke-android-web
```

Il gate riusa la prova Android Koin/MVI (test JVM mirati e avvio Application/Activity con sentinella su API 26/36), poi compila la distribuzione web di produzione dalla build webApp autonoma. Un server HTTP temporaneo su 127.0.0.1 serve soltanto HTML e bundle generati. I test Playwright 1.66.0 in `webApp/e2e/` aprono l'entry point reale su Chromium/Firefox/WebKit, verificano il caricamento di webApp.js e la sentinella del caso d'uso condiviso, poi ripetono dopo reload; non iniettano DOM o valori finti nel codice applicativo. Report mancanti, engine assente, zero test, skip o fallimenti impediscono il PASS. Il server viene arrestato anche in caso di errore.

Dipendenze npm e relativo lockfile sono separati in webApp/e2e. Ogni prova copia configurazione/test/package/lock in un output temporaneo esterno ed esegue npm ci da quella directory; node_modules, report e risultati non vengono scritti nel repository. Build/cache Gradle e bundle sono esterni, lock congelati. La prova non installa browser: i runtime sono stati scaricati nella cache utente dopo autorizzazione esplicita, senza modificare Firefox/Safari/Chrome di sistema. Per predisporli su un altro host usare un'installazione temporanea di @playwright/test 1.66.0 ed eseguire `playwright install chromium firefox webkit` esplicitamente, senza `--with-deps` o installazioni globali.

Il gate certifica soltanto Android/web. Non sostituisce Apple 1.3, Native 9.1, Safari reale/accessibilità o test funzionali Open-Meteo futuri. La workflow manuale `.github/workflows/integration-smoke-android-web.yml` richiede un host self-hosted già predisposto con SDK, JDK 17, Node/Python, API 26/36 avviate e cache browser Playwright; non installa runtime automaticamente e non è stata eseguita in questa sessione.

## Task 2.1 — validazione condivisa Android/web

`shared/domain` contiene `Location`, input grezzi `ComparisonQueryInput`, query validata `ComparisonQuery`, errori tipizzati per campo e `ValidateComparisonQuery`. Il Clock è obbligatoriamente iniettato. La validazione rifiuta date mancanti/inesistenti/invertite o fuori dagli anni 1–9999, N non intero positivo o con storico non rappresentabile, località non selezionata, fuso assente/non supportato e fine periodo futura nella località. Il riferimento non cambia con l'anno corrente. Nessuna richiesta meteo o allocazione di serie viene eseguita dal validatore; il repository meteo è ancora un contratto minimo per gli spy, senza HTTP o risposta meteo implementata.

```sh
python3 -B tools/verify.py domain-validation-android-web
```

La suite esegue soltanto `QueryValidationTest` nella build shared autonoma su Android host/JVM e Kotlin/JS in Chrome headless, con output nuovi esterni e lock congelati. Controlla report presenti, classe mirata, test eseguiti e assenza di fallimenti/skip. Le fixture includono errori per ogni campo, zero chiamate allo spy per input invalido, singolo giorno e bisestile, estremi di calendario, N enorme, correzione successiva e lo stesso istante in Tokyo/Los Angeles. Le prove complete Native restano nel gate 9.1; questa suite non certifica le presentation né lo smoke Firefox/WebKit.

Per i fusi IANA su JS, `shared/jsMain/bootstrap/TimeZoneDatabase.kt` registra `@js-joda/timezone` 2.3.0 secondo le [istruzioni ufficiali di kotlinx-datetime 0.7.1](https://github.com/Kotlin/kotlinx-datetime/blob/v0.7.1/README.md#note-about-time-zones-in-js). La dipendenza è inclusa anche nel grafo npm di webApp. I lock npm sono stati aggiornati esplicitamente con `kotlinUpgradePackageLock`; i lock del compilatore JsTest sono stati riallineati a Kotlin 2.4.21 durante l'implementazione, non durante le prove frozen. Nessun aggiornamento delle versioni applicative preesistenti.

## Task 2.2 — piano N+1 e calendario lazy

`BuildComparisonPlan` costruisce un `ComparisonPlan` dalla query validata, senza Clock, HTTP o filtro di copertura del provider. `series(offset)` genera il singolo `SeriesDescriptor`: offset 0 è il riferimento, gli altri sottraggono lo stesso numero di anni a entrambi gli estremi. Gli estremi `NominalDate` conservano il 29 febbraio anche quando inesistente; `dates()` enumera soltanto le date reali interne, inclusi gli estremi esistenti. Un intervallo composto dal solo 29 febbraio ha una serie vuota negli anni non bisestili, senza sostituzioni al 28 febbraio o al 1 marzo.

```sh
python3 -B tools/verify.py domain-calendar-android-web
```

Le posizioni `CalendarPosition(yearOffset, month, day)` formano l'unione ordinata dei giorni presenti nelle serie, inclusi i bisestili presenti soltanto nello storico. `dateAt(offset, position)` restituisce la data reale oppure null per il giorno non applicabile. L'offset dell'anno evita collisioni negli intervalli multi-anno. `seriesPage(startOffset, limit)` e `positionPage(after, limit)` materializzano solo la pagina richiesta; le date e posizioni sono Sequence rigiocabili, senza matrice eager. I cursori ripartono direttamente dalla posizione successiva, senza scandire il prefisso; la verifica di un anno bisestile fra serie consecutive si arresta alla prima corrispondenza.

Le fixture mirate coprono Legnano agosto 2025/N=20 (21 serie da 30 giorni), dicembre-gennaio, 29 febbraio come unico giorno o estremo, bisestile solo nello storico, regole gregoriane dei secoli, periodi multi-anno, pagine finali/cursori, anni precedenti alla copertura ERA5, Clock diversi e piani grandi con pagine piccole. Le stesse prove vengono eseguite su Android host/JVM e JS browser con output esterni nuovi e lock frozen; Native resta nel gate 9.1. Nessun filtro elimina i descrittori fuori copertura e nessun dato meteo viene inventato.

## Task 2.3 — semantica meteo e provenienza

`DailyWeather` conserva data locale, minima/media/massima opzionali in Celsius e codice meteo originale. Non calcola la media dagli estremi e non trasforma null in zero; valori non finiti vengono rifiutati. `WeatherCondition.fromWmoCode` distingue codice assente (null), codice riconosciuto e codice ignoto (UNKNOWN), senza etichette UI nel dominio. Il mapping include i 29 codici della [tabella ufficiale Open-Meteo](https://github.com/open-meteo/open-meteo-website/blob/main/src/lib/components/variables/wmo-codes-table.svelte) consultata il 14 dicembre 2026, incluso 97 per temporale intenso. I test hanno una fixture indipendente e non richiedono API live; la disponibilità di un codice nel mapping non implica che ERA5 lo emetta.

`WeatherCell` distingue AVAILABLE, MISSING, NOT_APPLICABLE, OUT_OF_COVERAGE, PENDING_PUBLICATION e FAILED. Il valore è presente solo nello stato AVAILABLE; un errore tipizzato è obbligatorio solo in FAILED. La condizione UNKNOWN resta un valore disponibile, diverso dal codice mancante. `DataProvenance` richiede esplicitamente fonte Open-Meteo, dataset ERA5, natura REANALYSIS, coordinate richieste e coordinate della griglia separate, fuso e istante di recupero: non descrive una misurazione di stazione locale.

```sh
python3 -B tools/verify.py domain-weather-android-web
```

Le fixture `WeatherSemanticsTest` provano tutti i codici documentati, codici non supportati, zero/null, media indipendente da min/max, misure mancanti indipendenti, stato non applicabile integrato col calendario, provenienza ERA5 ed errori/stati coerenti. La suite esegue solo questi test su Android host/JVM e JS browser, con output nuovi esterni e lock frozen. Parsing HTTP, copertura, rendering e traduzioni arrivano nei task data/UI; Native resta nel gate 9.1.

## Task 10.1 — Android Koin/MVI

Android usa Koin 4.1.1 nel solo androidApp: `ClimateApplication` avvia il container dal manifest; `androidModule()` crea definizioni nuove per ogni istanza Koin, espone AppGraph application-scoped e GetAppInfo, e registra HomeViewModel con la DSL ViewModel corrente. La factory del modulo evita condivisione accidentale di singleton tra container di test. MainActivity acquisisce il ViewModel con il delegate Koin lifecycle-aware; AppContainer e ViewModelProvider.Factory manuali sono rimossi. Shared, iOS e web non dipendono da Koin.

`HomeIntent.Initialize` carica GetAppInfo una sola volta. Il ViewModel riceve il caso d'uso tramite costruttore e pubblica StateFlow read-only; HomeMessage.InfoLoaded passa per un reducer puro che produce HomeUiState immutabile. HomeScreen renderizza solo lo stato, raccolto con collectAsStateWithLifecycle. La schermata informativa conserva la sentinella storica, etichettata come tale, e aggiunge solo la navigazione alla ricerca. Loading e job di ricerca appartengono al ClimateViewModel separato; nessun Effect artificiale viene introdotto. Una rotazione conserva il ViewModel nel ViewModelStoreOwner.

```sh
# Richiede dispositivi API 26 e 36 entrambi avviati e SDK esistente in ANDROID_HOME.
python3 -B tools/verify.py android-koin-mvi
```

Il gate controlla versioni Koin/lifecycle risolte, compila la build Android autonoma e seleziona solo AndroidKoinGraphTest/HomeMviTest. I test verificano grafo, fake/isolamento, binding mancanti, ownership/chiusura, reducer e Intent idempotente; nessun Koin globale sopravvive ai test. Dopo i report JVM, il runner installa/avvia l'APK e verifica la sentinella UI su entrambe le API. Runtime mancanti, soli skip, classi assenti o valori errati falliscono. Output/cache esterni e lock frozen; nessuna certificazione browser/Apple/Native. I lock applicativi sono generati durante la migrazione, non nelle prove.

La workflow manuale `.github/workflows/android-koin-mvi.yml` richiede un runner self-hosted già predisposto con JDK 17, SDK/Gradle/Python e API 26/36 in esecuzione; non installa runtime e non viene eseguita automaticamente nelle PR. La CI standard continua a verificare la baseline Android/web separatamente. Nessuna workflow è stata eseguita da questa sessione.

## Specifiche

`.walden/specs/climate-history/` contiene requisiti, Design e task approvati. Lo stato di esecuzione e le evidenze sono gestiti dalla CLI Walden.
