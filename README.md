# ClimateData

Applicazione Kotlin Multiplatform per il confronto meteorologico giornaliero di una località con lo stesso periodo negli N anni precedenti (N+1 serie). API Open-Meteo, uso personale/non commerciale.

## Stato

Implementato lo scaffold del task Walden **1.1**. Le schermate, gli entry point eseguibili e il collegamento del framework Apple saranno introdotti nel task **1.2**: questo scaffold non è ancora un'app avviabile.

```text
shared/       domain e data comuni, senza presentation
androidApp/   modulo Android predisposto per Jetpack Compose
webApp/       modulo Kotlin/JS predisposto per DOM
iosApp/       progetto Xcode per la futura UI SwiftUI
```

Il progetto Apple si trova in `iosApp/ClimateData.xcodeproj`; non è un modulo Gradle. Domain, data e bootstrap hanno package separati in `shared/src/commonMain/kotlin/com/climatedata/`. I file Package.kt documentano i confini, senza anticipare i modelli dei task successivi. Le future implementazioni data devono essere `internal`.

## Toolchain

- JDK 17, Gradle wrapper 8.13 con checksum della distribuzione.
- Kotlin 2.2.21, AGP 8.11.1, Android SDK 36; minSdk 26.
- Xcode 26.0 per build e test Apple, deployment minimo iOS 16.
- Node 22.14.0 gestito dal plugin Kotlin; npm con lockfile versionato.
- Python 3.11+ senza dipendenze aggiuntive per le verifiche di struttura.

Versioni in `gradle/libs.versions.toml`. Lockfile Gradle nei moduli e npm in `kotlin-js-store/package-lock.json`. I lockfile sono stati generati dal tooling, non ricostruiti a mano. La risoluzione dei grafi non dimostra l'avvio dei tre target: il gate eseguibile è il task 1.2.

## Verifica del task 1.1

```sh
python3 -B tools/verify.py architecture
```

La suite esegue test reali sui confini di sorgente/build e sui lockfile, fixture negative e test del runner (zero test, soli skip, errore, successo e suite non implementate). Non richiede emulatori, Xcode o accesso alle API. I controlli di sorgente sono conservativi, non sostituiscono il compilatore Kotlin.

Le suite dei task successivi falliscono come non implementate fino alla loro introduzione. `tools/verify.py` espone helper per output Gradle esterni e lettura dei report JUnit; i report devono provenire da una directory nuova per ogni invocazione. Nessuna prova aggiorna fixture o lockfile.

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
  lockDependencies kotlinNpmInstall kotlinStorePackageLock --write-locks
```

Il task `lockDependencies` risolve i grafi compile/runtime e metadata disponibili, non forza trasformazioni degli artefatti Android. La risoluzione dei target Apple non sostituisce una build con Xcode. Prima di introdurre nuove prove Gradle/npm, mantenere i lockfile congelati e controllare che le prove non modifichino il checkout.

Il tooling JS fissato può emettere warning su dipendenze transitive deprecate; non sono stati applicati aggiornamenti automatici o override fuori dal Design approvato. Non è stato eseguito un audit di sicurezza completo.

## Specifiche

`.walden/specs/climate-history/` contiene requisiti, Design e task approvati. Lo stato di esecuzione e le evidenze sono gestiti dalla CLI Walden.
