# Spesa di casa 2.3 — revisione 2

Versione unica completa: interfaccia e statistiche, lettura scontrini 2.2,
aggiornamenti all'avvio 2.1 e pubblicazione GitHub corretta.
Istruzioni: [GUIDA_2_3](docs/GUIDA_2_3.txt).

Android 8+, JDK 17, Android SDK/Build Tools 35, Gradle 8.10.2 e AGP 8.7.3.
Pacchetto `it.famiglia.spesa`, archivio locale schema 5 compatibile con 1–5.
Foto e dati restano nel telefono; la sincronizzazione opzionale manuale con
Supabase trasferisce soltanto i dati, con whitelist nativa e RLS.

## Compilazione e pubblicazione

Il workflow manuale **Crea ZIP Android** usa gli esistenti Repository secrets
`ANDROID_KEYSTORE_BASE64` e `ANDROID_KEYSTORE_PASSWORD` per la firma originale.
Il repository viene incorporato dal contesto GitHub e il codice versione
è 1000 + GITHUB_RUN_NUMBER. Ogni nuova esecuzione incrementa la build;
Re-run di un'esecuzione mantiene il numero. Conservare lo stesso repository.

La release 2.3 genera tag e file dallo stesso contesto standard GitHub.
Lo script di confezionamento non dipende dalla variabile RELEASE_TAG.
La pubblicazione legge releaseTag da update.json, carica ZIP/APK/manifest in
bozza e pubblica come Latest soltanto dopo. I file di versioni diverse sono
rifiutati per evitare di pubblicare un aggiornamento incoerente.

Senza firma, `./gradlew :app:assembleRelease` produce un APK unsigned.
Per firmare fuori dal workflow: SPESA_KEYSTORE, SPESA_STORE_PASSWORD e
SPESA_KEY_ALIAS=spesafamiglia; SPESA_KEY_PASSWORD opzionale uguale allo store.
Le chiavi vanno conservate fuori dal repository.

## Verifiche

- `cd qa && npm ci && npm test`: DOM, parser, categorie, statistiche e SQL/RLS
  con PostgreSQL in WebAssembly; nessun progetto Supabase reale contattato.
- `python3 qa/update-package-test.py`: confezionamento e pubblicazione simulata,
  compreso RELEASE_TAG mancante o vecchio, integrità e coerenza delle versioni.
- `./gradlew :app:testDebugUnitTest`: archivi, layout e manifest aggiornamenti.

Il controllo update usa il manifest pubblico, HTTPS e verifica versione,
SHA-256, dimensione, nome pacchetto e firma prima di chiedere l'installazione.
Il consenso al download e l'installazione Android sono sempre espliciti.
Le nuove regole OCR non modificano retroattivamente gli articoli archiviati.
Le prove sul runner dell'utente e sul telefono fisico restano al proprietario.

La versione installata è letta da PackageManager tramite il bridge nativo,
mostrata nell’intestazione e in Archivio con il codice build.
