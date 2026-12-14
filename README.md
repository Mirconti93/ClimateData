# ClimateData

Applicazione Kotlin Multiplatform per il confronto meteorologico giornaliero di una località con lo stesso periodo negli N anni precedenti (N+1 serie). API Open-Meteo, uso personale/non commerciale.

## Stato

Struttura a quattro moduli completata con entry point Android, Web e SwiftUI e una schermata informativa locale. La vertical slice `AppInfoRepository → GetAppInfo → UI` verifica il collegamento tra layer senza dati meteo fittizi, chiamate esterne, database o autenticazione. Ricerca e confronto Open-Meteo restano da implementare.

Android e Web compilati e testati; integrazione iOS predisposta ma **non compilata** su questo host. Le specifiche e lo stato dei task Walden non sono stati modificati: queste verifiche non equivalgono al completamento del gate del task 1.2.

```text
shared/       domain e data comuni, senza presentation
androidApp/   app Jetpack Compose, HomeViewModel e composition root locale
webApp/       app Kotlin/JS DOM, stato e rendering locali
iosApp/       progetto Xcode, app SwiftUI, HomeModel e composition root locale
```

Il progetto Apple si trova in `iosApp/ClimateData.xcodeproj`; non è un modulo Gradle. Domain, data e bootstrap hanno package separati in `shared/src/commonMain/kotlin/com/climatedata/`. Le implementazioni data sono `internal`.

Le presentation dipendono dai contratti/casi d'uso Domain; solo i composition root locali creano `AppGraph`, che seleziona il repository Data. Domain non importa Data, bootstrap o infrastruttura. Shared non contiene UI, ViewModel, DOM o stato di presentation; nessuna app dipende da un'altra. Il confine Domain/Data è logico, non imposto da Gradle: lo proteggono controlli statici e review.

La lettura informativa è locale e sincrona; Android la espone in uno UiState immutabile tramite StateFlow MVI, senza loading o retry artificiali. Per una futura sorgente remota implementare il contratto Domain nel package Data e cambiare il wiring in `AppGraph`; caricamento, errori e retry asincroni rimarranno nelle singole presentation.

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

La CI dedicata `.github/workflows/android-web.yml` configura JDK 17 e gli SDK Android richiesti ed esegue architecture più toolchain-android-web; non dichiara successo sui target Apple e non è stata eseguita da questa sessione locale. Il probe Walden `verification-java` registra il JDK scelto dal runner, mentre `java` conserva la versione della shell per rendere visibili eventuali differenze.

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

`HomeIntent.Initialize` carica GetAppInfo una sola volta. Il ViewModel riceve il caso d'uso tramite costruttore e pubblica StateFlow read-only; HomeMessage.InfoLoaded passa per un reducer puro che produce HomeUiState immutabile. HomeScreen renderizza solo lo stato, raccolto con collectAsStateWithLifecycle. Non sono aggiunti controlli, loading, retry o Effect artificiali alla schermata informativa; i job/client asincroni arriveranno con le feature data/UI. Una rotazione conserva il ViewModel nel ViewModelStoreOwner.

```sh
# Richiede dispositivi API 26 e 36 entrambi avviati e SDK esistente in ANDROID_HOME.
python3 -B tools/verify.py android-koin-mvi
```

Il gate controlla versioni Koin/lifecycle risolte, compila la build Android autonoma e seleziona solo AndroidKoinGraphTest/HomeMviTest. I test verificano grafo, fake/isolamento, binding mancanti, ownership/chiusura, reducer e Intent idempotente; nessun Koin globale sopravvive ai test. Dopo i report JVM, il runner installa/avvia l'APK e verifica la sentinella UI su entrambe le API. Runtime mancanti, soli skip, classi assenti o valori errati falliscono. Output/cache esterni e lock frozen; nessuna certificazione browser/Apple/Native. I lock applicativi sono generati durante la migrazione, non nelle prove.

La workflow manuale `.github/workflows/android-koin-mvi.yml` richiede un runner self-hosted già predisposto con JDK 17, SDK/Gradle/Python e API 26/36 in esecuzione; non installa runtime e non viene eseguita automaticamente nelle PR. La CI standard continua a verificare la baseline Android/web separatamente. Nessuna workflow è stata eseguita da questa sessione.

## Specifiche

`.walden/specs/climate-history/` contiene requisiti, Design e task approvati. Lo stato di esecuzione e le evidenze sono gestiti dalla CLI Walden.
