# Spesa di casa 2.0 — Supabase e GitHub, passo passo

Questa procedura non richiede che ChatGPT acceda ai tuoi account.
Le operazioni su GitHub sono più comode da PC. Il risultato è sempre uno ZIP
con un APK da estrarre e installare sul telefono.

## 0. Prima di iniziare

1. Nell'app attuale apri **Archivio → Esporta** e conserva il JSON.
2. Estrai lo ZIP completo ricevuto in una cartella sul PC.
3. Per aggiornare subito il telefono, installa **SpesaFamiglia_2_0.apk** sopra
   l'app attuale: conferma **Aggiorna**, senza disinstallare. Firma e pacchetto
   sono gli stessi della versione 1.5. Controlla che gli acquisti siano presenti.
4. Puoi usare già interfaccia, OCR e statistiche senza configurare nessun account.
5. Il pacchetto contiene una cartella **FIRMA_PRIVATA_NON_CARICARE**: conservarla
   privatamente. Non caricare mai lo ZIP completo o questa cartella nel repository.
   La chiave permette di firmare gli aggiornamenti della tua app.

## 1. Crea il progetto Supabase

1. Apri https://supabase.com/dashboard ed entra nel tuo account amministrativo.
2. Seleziona un'organizzazione con piano **Free**. Non attivare Pro o add-on.
3. Premi **New project** e chiamalo **SpesaFamiglia**.
4. Imposta e conserva una password database e scegli una regione europea.
   La password database non va nell'app.
5. Crea il progetto e attendi che sia pronto.
6. Usa un progetto separato da Garçon: non modificare tabelle o impostazioni di Garçon.

Il piano Free consente due progetti attivi. Se Garçon è l'unico progetto Free
attivo, questo può essere il secondo. Se hai già esaurito il limite, fermati
qui senza attivare servizi a pagamento o cancellare altri progetti.

## 2. Crea le tabelle e le regole di accesso

1. Nel nuovo progetto apri **SQL Editor → New query**.
2. Trova **SUPABASE_ESEGUI_QUESTO.sql** nella cartella estratta dal pacchetto completo.
3. Aprilo con Blocco note (è identico a `supabase/migrations/001_spesa_famiglia.sql` nel progetto).
4. Copia tutto il contenuto nel SQL Editor di Supabase e premi **Run**.
5. Al termine deve apparire il messaggio di esecuzione riuscita.
6. Apri **Table Editor**: deve esserci `spesa_receipts`. Per ora è vuota.
   Le colonne sono `owner_id`, `id`, `payload`, `updated_at`.
7. Non creare bucket in **Storage**. Non occorrono Edge Functions o Realtime.

Lo script abilita RLS e la lettura solo del proprio account. Gli inserimenti
passano da `spesa_upsert`, che ricava l'utente dalla sessione e rifiuta foto,
miniature e campi estranei. È ripetibile e non cancella acquisti già presenti.

## 3. Crea l'account dell'app per la famiglia

1. Apri **Authentication → Users** del progetto SpesaFamiglia.
2. Scegli **Add user → Create new user** (non l'invito via email).
3. Inserisci un'email che controlli e scegli una password per la famiglia.
4. Se compare **Auto Confirm User**, attivalo, poi crea l'utente.
   L'utente deve risultare confermato per accedere subito senza flussi email.
5. Apri **Authentication → Sign In / Providers** e verifica che **Email** sia
   abilitato. In General configuration disabilita **Allow new users to sign up**,
   se disponibile: gli utenti vengono creati soltanto da te nel pannello.
   Mantieni disabilitati gli accessi anonimi.
6. Usa QUESTO stesso utente su tutti i telefoni della famiglia. Creare un altro
   utente separerebbe gli archivi: ogni utente può leggere soltanto i propri dati.

Questo account è distinto da quello amministrativo con cui entri nel sito
Supabase e dalla password del database. L'app non conserva la password:
conserva una sessione cifrata nel dispositivo. Non inserire password in GitHub.
Per cambiare/reimpostare la password, gestisci l'utente dal pannello Supabase,
quindi ripeti l'accesso nell'app sui telefoni interessati.

## 4. Recupera i due valori pubblici di configurazione

1. Nel progetto apri **Connect** e cerca **Project URL** e **Publishable key**.
2. Il Project URL ha forma `https://xxxxxxxx.supabase.co`.
3. La chiave consigliata inizia con `sb_publishable_`.
4. Puoi trovarla anche in **Settings → API Keys**. Se il progetto usa ancora
   le chiavi legacy, è accettata la chiave **anon**.
5. Non usare mai chiavi **secret**, `sb_secret_...` o **service_role** nell'app.

Non devi mandarmi questi dati né metterli nel codice o nei secrets di GitHub.
Li incollerai direttamente sul telefono. La chiave pubblica da sola non
consente la lettura degli acquisti: serve anche la sessione dell'utente.

## 5. Collega il primo telefono e trasferisci i vecchi acquisti

1. Apri la versione 2.0 e verifica che i vecchi acquisti siano presenti.
   Se necessario usa **Archivio → Importa** con il backup JSON.
2. Apri **Archivio → Database della famiglia → Configurazione e accesso**.
3. Compila Project URL, chiave Publishable/anon, email e password famiglia.
4. Premi **Accedi e sincronizza** e conferma l'account.
5. Attendi **Sincronizzazione completata**. Se non riesce, i dati locali
   rimangono disponibili: correggi la configurazione e riprova.
6. Nel **Table Editor → spesa_receipts** vedrai una riga per scontrino;
   `payload` contiene articoli, negozio, data, IVA, quantità, nickname e categoria.
   Non contiene foto. L'importo `price` è già quello pagato per la quantità.

## 6. Collega gli altri telefoni

1. Installa lo stesso APK, aggiornando quello eventualmente già presente.
2. Configura lo stesso Project URL, chiave pubblica, email e password famiglia.
3. Premi **Accedi e sincronizza**. I dati dei telefoni vengono uniti per ID.
4. Gli acquisti arrivati da altri telefoni possono non avere una foto locale:
   è previsto. Le foto già presenti non vengono cancellate dal download.
5. La sincronizzazione è **manuale**. Dopo aver salvato gli articoli premi
   **Archivio → Sincronizza adesso** sul telefono A; poi premi lo stesso pulsante
   sul telefono B per ricevere gli aggiornamenti.
6. Puoi usare l'app senza rete e sincronizzare successivamente. Le proposte OCR
   non confermate non vengono sincronizzate: conta soltanto Salva articolo.
7. L'eliminazione di uno scontrino si propaga alla successiva sincronizzazione.
   I telefoni devono avere data e ora corrette per l'ordine delle modifiche.

Un JSON esportato/importato manualmente continua a includere le foto.
La stessa ricevuta con lo stesso ID non viene duplicata. Fotografare e salvare
da zero lo stesso scontrino su due telefoni crea invece due acquisti distinti:
acquisiscilo su un telefono e usa la sincronizzazione sugli altri.

## 7. Crea il repository GitHub

GitHub serve per conservare il codice e generare futuri aggiornamenti;
non è necessario per usare l'APK già incluso nel pacchetto.

1. Apri https://github.com/new e crea **SpesaFamiglia**, separato da Garçon.
2. Scegli **Public** per usare gratuitamente runner standard di GitHub Actions.
   Il codice e gli ZIP di installazione saranno pubblici; il database resterà
   protetto dall'account famiglia. Il repository fornito non contiene acquisti,
   foto, configurazioni reali Supabase o chiavi di firma.
3. Puoi selezionare **Add a README file** e creare il repository.
4. Sul PC estrai **SpesaFamiglia_2_0_REPOSITORY.zip** in una cartella dedicata.
5. Nel repository scegli **Add file → Upload files**.
6. Trascina SOLO il contenuto della cartella estratta dal repository ZIP:
   `app`, `gradle`, `qa`, `scripts`, `supabase`, `docs`, `.github`, `.gitignore`,
   `gradlew`, `gradlew.bat`, `build.gradle`, `settings.gradle`,
   `gradle.properties`, `README.md`. Devono stare nella radice di GitHub,
   senza una cartella SpesaFamiglia intermedia e senza lo ZIP stesso.
7. Conferma con **Commit changes** sul ramo principale `main`.
8. Verifica che esista `.github/workflows/android-release.yml`.
   Se il browser non ha caricato `.github`, usa **Add file → Create new file**,
   scrivi come nome `.github/workflows/android-release.yml` e incolla il contenuto
   dello stesso file incluso nel repository ZIP; poi salva con Commit changes.

NON trascinare la cartella FIRMA_PRIVATA_NON_CARICARE, l'APK, il backup JSON
o lo ZIP completo. Non occorrono GitHub Pages, un dominio o hosting web.

## 8. Inserisci la firma originale nei GitHub Secrets

Servono per generare APK aggiornabili sopra l'app esistente. NON sono file
da pubblicare nel repository.

1. Nel repository apri **Settings → Secrets and variables → Actions**.
2. Premi **New repository secret**.
3. Come nome usa esattamente **ANDROID_KEYSTORE_BASE64**.
4. Apri privatamente il file omonimo `.txt` nella cartella
   `FIRMA_PRIVATA_NON_CARICARE` del pacchetto completo e incolla TUTTO il contenuto
   nel valore del secret. Premi **Add secret**.
5. Crea un secondo secret chiamato **ANDROID_KEYSTORE_PASSWORD**.
6. Copia il contenuto del secondo `.txt` omonimo nel valore e salva.
7. Non servono token personali GitHub, password Supabase o chiavi service_role.
8. Conserva una copia privata della cartella firma: se la perdi e anche i
   secrets vanno persi, non puoi più aggiornare la vecchia app con la stessa firma.

## 9. Genera e scarica lo ZIP da GitHub

1. Apri la scheda **Actions** del repository.
2. Se richiesto abilita i workflow del repository.
3. Seleziona **Crea ZIP Android** e premi **Run workflow → Run workflow** su `main`.
4. Attendi il segno di spunta verde; la prima compilazione scarica dipendenze
   e può richiedere diversi minuti. Vengono eseguiti anche i test.
5. Torna nella pagina principale del repository e apri **Releases**.
6. Apri l'ultima release **Spesa di casa 2.0** e sotto **Assets** scarica
   **SpesaFamiglia_2_0_installazione.zip**. Non scegliere Source code (zip).
7. Puoi condividere questo ZIP di installazione con i familiari: non contiene
   la firma privata, credenziali o dati degli acquisti.
8. Sul telefono estrai lo ZIP e apri l'APK. Conferma **Aggiorna**, senza
   disinstallare. La configurazione Supabase rimane salvata su ogni telefono.

Ogni esecuzione crea una release con suffisso diverso. Per una futura versione
si aggiorneranno codice, versionCode/versionName e nomi dei file di packaging.
Non occorre configurare un runner a pagamento. Il workflow è soltanto manuale,
non usa cache o artifact Actions persistenti e pubblica il risultato in Releases.

## 10. Cosa trovi nell'app

- **Prezzi**: ricerca per nome breve/descrizione/categoria, minimo osservato con
  data e negozio, ultimo acquisto, tabella storico e grafico opzionale.
- **Scansiona**: foto/galleria, testo riconosciuto, negozio/data e schede articolo.
  Le lettere simili a cifre vengono corrette soltanto nelle colonne numeriche
  quando il formato è riconoscibile e rimangono da verificare. Nome breve e
  categoria sono suggeriti quando possibile. Il totale non serve.
- **Rosso**: campi obbligatori assenti o valori non validi; la correzione rimuove
  l'errore. **Ambra**: valore proposto da controllare; grigio: informazione.
- **Salva articolo**: conferma solo la voce scelta; scompare dalla lista dopo
  il salvataggio locale riuscito. Le altre proposte rimangono da controllare.
- **Statistiche**: periodo, filtri negozio/categoria, spesa totale registrata,
  media, quantità, ripartizioni e variazione tra primo/ultimo prezzo comparabile.
  Sommano gli articoli salvati, non il totale stampato dello scontrino.
- **Acquisti**: storico scontrini, articoli e foto disponibili sul dispositivo.
- **Archivio**: cartella locale, import/export e sincronizzazione Supabase.

## 11. Se qualcosa non funziona

- **Non vedo Crea ZIP Android**: verifica che il file YAML sia sul ramo `main`
  nel percorso `.github/workflows/android-release.yml`, non dentro un'altra cartella.
- **Workflow rosso**: apri l'esecuzione e il primo passaggio rosso; copia il
  messaggio d'errore. Non inviare password o contenuto dei secrets.
- **Errore firma/mancano secrets**: ricontrolla nomi, contenuto completo Base64 e
  password originale. Non generare una nuova firma e non disinstallare l'app.
- **Errore database non pronto/HTTP 404**: esegui lo script SQL nel progetto
  corrispondente al Project URL configurato nell'app.
- **Email/password non valide**: usa l'utente confermato in Authentication → Users,
  non la password del sito Supabase o quella del database.
- **Vedo un archivio vuoto su un telefono**: controlla stesso progetto e stesso
  utente famiglia; sincronizza prima dal telefono che contiene gli acquisti.
- **Progetto in pausa**: apri Supabase e scegli Resume project; poi riprova.
- **Foto assente su un altro telefono**: è normale, viene condiviso solo il database.
- **Lettura OCR incompleta**: foto dritta, luce uniforme, niente riflessi. Correggi
  le proposte o inserisci la voce a mano. Il riconoscimento non è infallibile.
- **Download bloccato nell'app ChatGPT**: apri questa conversazione nel browser,
  scarica lo ZIP e aprilo dall'app File del telefono.

## Costi e limiti

Configurazione prevista senza spese: Supabase Free, repository GitHub pubblico
con runner standard Ubuntu, nessun servizio OCR esterno, hosting o Play Store.
Supabase Free include 500 MB database e fino a due progetti attivi; può mettere
in pausa un progetto dopo una settimana di inattività. Si riattiva dal pannello.
Resta sul piano Free: se incontri limiti, non autorizzare upgrade a pagamento.
Le foto non occupano spazio nel database. Continua a esportare backup locali:
la sincronizzazione non sostituisce una copia storica dei dati.

## Verifiche e limiti della consegna

Sono inclusi test del parser, dell'interfaccia, delle statistiche, degli archivi
Android e del database con un motore PostgreSQL locale di prova. Sono verificati
isolamento account, rifiuto foto, merge e conservazione locale delle immagini.
Non è stato usato un tuo progetto Supabase e non è stata eseguita una prova
su telefono fisico o un'esecuzione GitHub Actions nel tuo account. La verifica
finale della connessione si fa ai punti 5–6; la compilazione GitHub al punto 9.

Fonti ufficiali verificate per la procedura:
- https://supabase.com/docs/guides/getting-started/api-keys
- https://supabase.com/docs/guides/auth/general-configuration
- https://supabase.com/docs/guides/auth/managing-user-data
- https://supabase.com/docs/guides/platform/billing-on-supabase
- https://supabase.com/pricing
- https://docs.github.com/en/actions/how-tos/manage-workflow-runs/manually-run-a-workflow
- https://docs.github.com/en/actions/concepts/security/secrets
- https://docs.github.com/en/billing/concepts/product-billing/github-actions
