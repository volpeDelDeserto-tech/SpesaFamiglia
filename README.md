# Aggiornamento 2.1

Controllo automatico nuove versioni GitHub all’apertura e in primo piano.
Download e installazione richiedono conferma. Leggere docs/AGGIORNAMENTI_2_1.txt.
Ogni nuova esecuzione del workflow genera un codice versione crescente.

# Spesa di casa 2.0

App Android per la famiglia: scontrini, confronto prezzi e statistiche.
Android 8 o successivo. OCR sul dispositivo; nessuna API di riconoscimento a pagamento.
Il progetto non contiene dati di acquisti, credenziali Supabase o chiavi di firma.

L'app funziona offline. La sincronizzazione opzionale è manuale e trasferisce
solo dati di acquisti su Supabase; le foto rimangono nel JSON locale sul telefono.
Lo stesso utente Supabase Auth viene usato sui telefoni della famiglia.
Il database applica RLS su `auth.uid()`; la chiave pubblica da sola non dà accesso.

## Configurazione

Seguire [la guida](docs/GUIDA_PASSO_PASSO.md). Lo script SQL è
`supabase/migrations/001_spesa_famiglia.sql`. Va eseguito dal proprietario
nel nuovo progetto Supabase. Non occorrono Edge Functions, Storage, hosting
web, server proprio o Supabase secrets nel codice/GitHub.

## Build

JDK 17, Android SDK 35, Gradle 8.10.2, Android Gradle Plugin 8.7.3.

```sh
chmod +x gradlew
./gradlew :app:testDebugUnitTest :app:assembleRelease
```

Senza variabili di firma produce un release unsigned. Per aggiornare
l'app esistente servono la firma ORIGINALE e queste variabili d'ambiente:
`SPESA_KEYSTORE` (percorso assoluto), `SPESA_STORE_PASSWORD`,
`SPESA_KEY_ALIAS=spesafamiglia`, `SPESA_KEY_PASSWORD` (opzionale, default
uguale alla password keystore). La firma resta fuori dal repository.
Il workflow manuale **Crea ZIP Android** usa due Repository secrets
(`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`), esegue i test,
compila e pubblica il solo ZIP di installazione in Releases.
Non utilizza cache/artifact persistenti o runner a pagamento.

## Test

```sh
cd qa
npm ci
npm test
```

Test DOM con jsdom, parser, statistiche e boundary senza foto; test SQL con
PostgreSQL in WebAssembly (PGlite), compresi RLS e autorizzazioni.
JUnit verifica archivi, merge, layout OCR e conservazione locale delle foto.
Nessun test contatta un account Supabase reale.

## Codice

- `MainActivity`: WebView locale, ML Kit incluso, fotocamera e file Android.
- `Archive`: schema locale 5, compatibilità archivi 1–5, salvataggio atomico e merge.
- `CloudData`: whitelist nativa per invii/ricezioni, merge che conserva le foto locali.
- `CloudClient`: HTTPS Supabase Auth/REST; token cifrati con Android Keystore;
  nessuna password persistita. Hash locali evitano reinvii di righe invariate.
- `assets/index.html`: interfaccia autonoma incorporata. WebView senza accesso
  alla rete (CSP connect-src none e intercettazione richieste); soltanto il client
  nativo può comunicare con l'endpoint HTTPS *.supabase.co configurato.
- `src/main/js`: moduli JavaScript replicati nell'HTML per test e manutenzione.
  Dopo una modifica, mantenere allineata la copia inline usata nell'app.
- `supabase`: tabella acquisti senza foto, validazione schema, RPC idempotente,
  eliminazioni prevalenti e merge metadati con timestamp per articolo.

La sincronizzazione lavora quando l'app è aperta e si preme il pulsante.
Nessun servizio in background o sincronizzazione automatica promessa.
Il conflitto sui dati generali di uno stesso scontrino usa `updated` del dispositivo;
i dispositivi devono avere data e ora corrette. Le modifiche indipendenti a
scontrini diversi vengono unite. L'eliminazione di uno scontrino prevale sulle
modifiche successive: per ripristinarlo occorre inserirlo come nuovo scontrino.
La foto non viene condivisa, neppure se il database contiene campi estranei.

Le statistiche sommano gli importi degli articoli confermati (già comprensivi
di quantità), ignorano i totali stampati e le proposte non salvate. I confronti
usano prezzi osservati e unità comparabili, non quotazioni in tempo reale.

La configurazione del progetto, l'accesso a Supabase reale e l'installazione
su telefono fisico richiedono la verifica del proprietario.
