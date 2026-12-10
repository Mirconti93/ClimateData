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

