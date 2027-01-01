# Spesa di casa 2.4 — Osteria

Versione completa: supermercati manuali rinominabili/unificabili, categorie
personalizzate con rinomina nello storico, prodotti raggruppati per nome breve,
tabella acquisti con descrizione originale e negozio, nuovo tema osteria offline
e layout Android con area di navigazione riservata.

Istruzioni operative: [GUIDA_2_4](docs/GUIDA_2_4.txt).
Prima della sincronizzazione aggiornare Supabase con migrations/002_cataloghi.sql.
I dati esistenti vengono conservati; aggiornare tutti i telefoni della famiglia.

Android 8+, JDK 17, SDK/Build Tools 35, Gradle 8.10.2, AGP 8.7.3.
Pacchetto invariato it.famiglia.spesa. Archivio schema 6, importa schemi 1–6.
Foto locali; sincronizzazione manuale dei dati e dei cataloghi con Supabase/RLS.

## Build

Workflow manuale Crea ZIP Android; secrets ANDROID_KEYSTORE_BASE64 e
ANDROID_KEYSTORE_PASSWORD invariati. Conservare repository e firma.
Versione 2.4.<GITHUB_RUN_NUMBER>, codice 1000 + numero esecuzione.
Lo script package-release.py genera ZIP/APK/update.json coerenti e non richiede
una variabile RELEASE_TAG personalizzata. Pubblicazione prima in bozza, poi Latest.
L'updater verifica hash, dimensione, versione, pacchetto e firma; consenso esplicito.

## Verifiche

- cd qa && npm ci && npm test: parser, DOM, statistiche, cataloghi e SQL/RLS.
- python3 qa/update-package-test.py: confezionamento e versioni release.
- ./gradlew :app:testDebugUnitTest: archivio, cataloghi, cloud, OCR e aggiornamenti.

Nessun servizio aggiuntivo a pagamento introdotto. Nessuna foto inviata a Supabase.
Conservare backup e chiavi fuori dal repository. La grafica è incorporata negli assets.
