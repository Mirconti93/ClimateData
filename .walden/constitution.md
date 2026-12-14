# Project Constitution

Contesto stabile di ClimateData, confermato dall'utente nella conversazione di inizializzazione delle specifiche.

## Project Summary

ClimateData permette di selezionare una località, consultare temperatura e condizioni meteorologiche per un intervallo temporale e confrontare lo stesso periodo negli ultimi N anni indicati dall'utente.

Esempio guida: temperatura e condizioni meteorologiche a Legnano dal 1 al 30 agosto, con storico degli ultimi 20 anni. La semantica dell'anno di riferimento, la granularità e la gestione delle disponibilità del provider devono essere precisate nei requisiti.

## Tech Stack

- Kotlin Multiplatform (KMP).
- Target Android, iOS e web.
- Clean Architecture.
- Un modulo comune contenente i layer domain e data.
- Moduli specifici Android, iOS e web responsabili della presentation.
- Android: Jetpack Compose con pattern MVI e dependency injection Koin confinata ad androidApp, su richiesta dell'utente del 14 dicembre 2026. Domain/data condivisi restano indipendenti da Koin e dallo stato di presentation; iOS/web mantengono i rispettivi composition root.
- API pubbliche Open-Meteo per ricerca geografica e dati meteorologici.
- Framework UI, librerie, target web specifico e versioni dei toolchain saranno decisi nella fase Design; non sono ancora vincoli approvati.

## Conventions

- Domain indipendente da presentation, framework UI e implementazioni concrete del layer data.
- Data implementa i contratti definiti dal domain; i moduli di presentation usano i casi d'uso condivisi.
- Logica di business e accesso ai dati condivisi, senza duplicazione nei moduli di presentation.
- Android MVI: flusso Intent → ViewModel → reducer puro → UiState immutabile → UI; side effect separati, lifecycle e cancellazione espliciti. ViewModel con constructor injection, senza service locator; avvio Koin nel composition root Android.
- Specifiche in `.walden/specs/<feature-name>/` con ID stabili e criteri di accettazione EARS.
- Documentazione in italiano; keyword EARS in inglese per la validazione automatica.
- Naming dei moduli, convenzioni di codice e comandi di build saranno definiti nel Design.

## Sanity Checks

Verifica delle specifiche disponibile:

```bash
walden status climate-history
walden validate climate-history --json
```

Il repository non contiene ancora codice applicativo né toolchain configurati. I comandi per build e test dei tre target saranno introdotti con il progetto applicativo; non si presume alcun comando di build già funzionante.

## Key Files

- `README.md`: presentazione del repository.
- `.walden/constitution.md`: vincoli trasversali del progetto.
- `.walden/specs/climate-history/requirements.md`: requisiti della prima feature.
- `.walden/specs/climate-history/design.md`: design, da redigere dopo approvazione dei requisiti.
- `.walden/specs/climate-history/tasks.md`: piano implementativo, da redigere dopo approvazione del design.

## Hard Rules

- Rispettare la separazione Clean Architecture e la ripartizione tra modulo comune e presentation specifiche.
- Non introdurre provider meteorologici alternativi senza revisione dei requisiti.
- Non inventare dati meteorologici mancanti né presentare una serie incompleta come completa.
- Copertura temporale, limiti, condizioni d'uso e attribuzione Open-Meteo devono essere verificati sulla documentazione ufficiale nella fase Design.
- Procedere attraverso Requirements, Design e Tasks con approvazione esplicita per ogni fase.
- L'approvazione delle specifiche non autorizza automaticamente l'implementazione.
