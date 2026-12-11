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

La lettura informativa è locale, sincrona e immutabile: non introduce Flow, loading o retry artificiali. Per una futura sorgente remota implementare il contratto Domain nel package Data e cambiare il wiring in `AppGraph`; caricamento, errori e retry asincroni rimarranno nelle singole presentation.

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

## Specifiche

`.walden/specs/climate-history/` contiene requisiti, Design e task approvati. Lo stato di esecuzione e le evidenze sono gestiti dalla CLI Walden.
