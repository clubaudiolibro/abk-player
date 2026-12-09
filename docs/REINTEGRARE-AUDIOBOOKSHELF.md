# Audiobookshelf in ABK Player: com'è staccato e come rimetterlo

Dal 9 dicembre 2026 ABK Player viene compilato **senza** l'integrazione con i server
[Audiobookshelf](https://www.audiobookshelf.org/) (accesso a un server, sincronizzazione dei
progressi e dei segnalibri, download dei libri dal server). L'app così è più leggera: all'avvio non
partono più i servizi di sincronizzazione e di download, e l'APK è più piccolo.

Il codice **non è stato cancellato**: le cartelle restano nel repository, semplicemente non entrano
più nell'app. Così gli aggiornamenti che arrivano da Voice (il progetto originale) si possono
continuare a unire senza conflitti, e rimettere Audiobookshelf richiede pochi minuti.

## Versione di riferimento

L'ultima versione di ABK Player con Audiobookshelf attivo è il commit
`47fe0e6acec90136f16b97faaeaa0ac663262f14` su `main` (merge della PR 16, 9 dicembre 2026).
Si può vedere qui:
https://github.com/clubaudiolibro/abk-player/tree/47fe0e6acec90136f16b97faaeaa0ac663262f14

Se vuoi dargli un nome comodo, crea un tag `audiobookshelf-completo` su quel commit
(GitHub → Releases → "Draft a new release" → "Choose a tag" → scrivi il nome e scegli il commit).

## Cosa è stato cambiato

| File | Cosa |
| --- | --- |
| `settings.gradle.kts` | `:core:audiobookshelf:impl` e `:features:audiobookshelf` commentati; aggiunto `:core:audiobookshelf:noop` |
| `app/build.gradle.kts` | al posto di `core.audiobookshelf.impl` e `features.audiobookshelf` c'è `core.audiobookshelf.noop` |
| `core/audiobookshelf/noop/` | modulo nuovo e minuscolo: risponde sempre "nessun server collegato" e registra due schermate vuote al posto di quelle di accesso e impostazioni del server |
| `core/audiobookshelf/api/.../AudiobookshelfFeature.kt` | interruttore `enabled = false` che nasconde le voci nell'interfaccia |
| `features/settings/.../LibrarySection.kt` | la riga "Audiobookshelf" nelle Impostazioni appare solo se `AudiobookshelfFeature.enabled` |
| `features/folderPicker/.../ContentTypeChoices.kt` | il pulsante per collegare un server appare solo se `AudiobookshelfFeature.enabled` |
| `lint.xml` | le stringhe `audiobookshelf_*` e le icone `ic_download_done`, `ic_logout`, `ic_network_cell` non sono segnalate come inutilizzate |

Tutto il resto del codice (che parla di "server" in libreria, player, segnalibri, ecc.) è rimasto
identico a Voice: usa le interfacce del modulo `:core:audiobookshelf:api`, che resta compilato.

## Come rimettere Audiobookshelf

1. In `settings.gradle.kts` togli il commento alle due righe
   `include(":core:audiobookshelf:impl")` e `include(":features:audiobookshelf")`, e cancella
   `include(":core:audiobookshelf:noop")`.
2. In `app/build.gradle.kts` sostituisci `implementation(projects.core.audiobookshelf.noop)` con:
   ```kotlin
   implementation(projects.core.audiobookshelf.impl)
   implementation(projects.features.audiobookshelf)
   ```
3. In `core/audiobookshelf/api/src/main/kotlin/voice/core/audiobookshelf/AudiobookshelfFeature.kt`
   metti `enabled: Boolean = true`.
4. Cancella la cartella `core/audiobookshelf/noop/`.
5. In `lint.xml` riporta `UnusedResources` a una riga sola:
   `<issue id="UnusedResources" severity="error" />`.
6. Fai una PR: il controllo su GitHub (test, formattazione, lint, build) deve diventare verde.
   Se nel frattempo sono arrivati aggiornamenti da Voice, i moduli tornati in gioco potrebbero
   avere bisogno di piccoli adattamenti: gli errori della build dicono dove.

In alternativa, per vedere tutte le differenze in un colpo solo, confronta questa PR con il commit
di riferimento: `git diff 47fe0e6 <commit di questa PR>` e applica il contrario.

## Cosa succede ai libri del server

Senza Audiobookshelf l'app non scarica e non sincronizza nulla da un server. Al momento del distacco
nella libreria non c'erano libri presi da un server, quindi non si perde niente. Una volta
rimessa l'integrazione basta ricollegarsi al server dalle Impostazioni.
