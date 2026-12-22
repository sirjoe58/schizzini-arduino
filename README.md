# ArduinoBeach-Android

App Android in **Jetpack Compose + Material 3** per il controllo di una centralina di irrigazione/vento (Arduino Beach) via **Wi-Fi** o **Bluetooth**.

## Funzionalità principali
- **AuthScreen**: registrazione e accesso operatore in locale.
- **ControlDashboard**: telemetria live, comandi rapidi (`Avvia`, `Ferma`, `Reset Allarme`, `Sincronizza Ora`), parametri operativi, profili salvati, configurazione Wi-Fi stabilimento ed export report.
- **Menu a tendina (`DropdownMenu`)**: accesso rapido a **Connessione centralina (Wi-Fi / BT)**, **Sincronizza ora**, **Esporta report**, **Avvisi sonori** e **Esci**.
- **ConnectionScreen**: schermata dedicata per la ricerca e il collegamento Wi-Fi o Bluetooth (richiede i permessi `BLUETOOTH_CONNECT` e `BLUETOOTH_SCAN` solo quando necessario su Android 12+).

## Come compilare l'APK con GitHub Actions
1. Carica tutti i file di questo archivio nella root del tuo repository GitHub (inclusa la cartella nascosta `.github/workflows/build-apk.yml`).
2. Vai su **Actions** nel repository GitHub.
3. Il workflow **Build Android APK** partirà automaticamente ad ogni push su `main`/`master` (oppure manualmente tramite **Run workflow**).
4. Al termine della build, scarica l'artifact **`ArduinoBeach-debug-apk`** contenente `app-debug.apk`.
